/*
* HexDroidIRC - An IRC Client for Android
* Copyright (C) 2026 boxlabs
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package com.boxlabs.hexdroid

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * What a history request was for.
 *
 * [OLDER] walks backwards a page at a time and is what moves the paging anchor and decides
 * whether the control retires. [CONTEXT] and [GAP] fetch a specific stretch on their own
 * account, so neither should disturb where paging had got to.
 */
enum class BackfillKind { OLDER, CONTEXT, GAP }

/** Why a backfill stopped. Only [COMPLETE] says anything about how much history remains. */
enum class BackfillOutcome {
    /** The reply batch opened and closed normally. */
    COMPLETE,

    /** Nothing arrived in time, or the request could not be sent. */
    ABANDONED,
}

/** A point in a target's history to page from: a server-time and, where known, its msgid. */
data class HistoryAnchor(val timeMs: Long, val msgId: String?) {
    /** True when this point is further back than [other]. */
    fun isOlderThan(other: HistoryAnchor): Boolean =
        timeMs < other.timeMs || (timeMs == other.timeMs && msgId != null && msgId != other.msgId)

    /** True when this point is further forward than [other]. */
    fun isNewerThan(other: HistoryAnchor): Boolean =
        timeMs > other.timeMs || (timeMs == other.timeMs && msgId != null && msgId != other.msgId)

    /**
     * True when this point is no later than [held]. A held point without a msgid, such as a line
     * read from a log file stamped to the second, is matched within a second.
     */
    fun reaches(held: HistoryAnchor): Boolean =
        !isNewerThan(held) || (held.msgId == null && timeMs < held.timeMs + 1_000L)

    companion object {
        fun of(m: UiMessage) = HistoryAnchor(m.timeMs, m.msgId)
    }
}

/**
 * Messages missing from a buffer between [since], the newest point held from before, and
 * [cursor], the oldest point fetched after it. [failed] stops it filling on its own after a
 * request that went unanswered.
 */
data class HistoryGap(val since: HistoryAnchor, val cursor: HistoryAnchor, val failed: Boolean = false)

/** What a CHATHISTORY rejection answered. */
sealed interface FailedHistoryRequest {
    /** An open backfill, now to be closed. */
    data class Backfill(val bufferKey: String) : FailedHistoryRequest

    /** A catch-up page, now forgotten. */
    data object Catchup : FailedHistoryRequest

    /** Nothing this controller is tracking. */
    data object Unknown : FailedHistoryRequest
}

/** A finished backfill handed back to the caller for merging. */
data class BackfillResult(
    val bufferKey: String,
    val kind: BackfillKind,
    /** The messages to show, in the order the server sent them. */
    val messages: List<UiMessage>,
    /**
     * Page contents recognised on arrival and not to be shown. Reported rather than dropped
     * so their identities are recorded and they count toward the page length.
     */
    val suppressed: List<UiMessage>,
    /** Ids within [messages] that were volunteered as context rather than asked for. */
    val contextIds: Set<Long> = emptySet(),
    val outcome: BackfillOutcome,
    /**
     * True when the server marked the batch draft/chathistory-end, or returned nothing at
     * all. Page length is not a signal: the spec allows a server to return more or fewer
     * messages than the limit asked for.
     */
    val exhausted: Boolean,
    /** Where the request paged back from, or null for a request for the latest page. */
    val requestAnchor: HistoryAnchor? = null,
    /** True when the reply was matched by its label, so it certainly answers this request. */
    val labelled: Boolean = false,
    /** The earliest line the reply carried on the wire, shown or not. */
    val wireOldest: HistoryAnchor? = null,
    /** The gap marker a [BackfillKind.GAP] request was filling. */
    val gapId: Long? = null,
)

/**
 * A finished catch-up page, reported so the caller can decide whether the gap is closed. Catch-up
 * messages arrive one at a time like live traffic; only the reply's shape is reported here.
 */
data class CatchupPage(
    val bufferKey: String,
    /** Messages the request asked for. A reply this long means there is probably more. */
    val requested: Int,
    /** Lines the reply batch carried on the wire. */
    val lines: Int,
    /** True when the server marked the batch as the end of what it holds. */
    val complete: Boolean,
    /** The earliest line the reply carried on the wire, events included. */
    val wireOldest: HistoryAnchor? = null,
)

/**
 * Tracks CHATHISTORY requests in flight and the history divider, one backfill per buffer. A
 * backfill's reply is collected and merged in one state update. Replies are matched by label where
 * available, otherwise by target in the order the requests were sent.
 */
class ChatHistoryController(
    private val scope: CoroutineScope,
    private val onFinished: (BackfillResult) -> Unit,
    private val onCatchupPage: (CatchupPage) -> Unit = {},
) {

    private class Backfill(
        var bufferKey: String,
        val kind: BackfillKind,
        /** Order the request was registered in, which is the order it was sent. */
        val seq: Long,
        val collected: MutableList<UiMessage> = mutableListOf(),
        val suppressed: MutableList<UiMessage> = mutableListOf(),
        /** Messages the batch carried, suppressed ones included. Exhaustion measures this. */
        var received: Int = 0,
        /** Lines the reply batch carried on the wire, of any type. */
        var linesInBatch: Int = 0,
        /** Ids of collected messages tagged draft/chathistory-context. */
        val contextOnly: MutableSet<Long> = mutableSetOf(),
        /** Set by [attach] once the request is on the wire and its label is known. */
        var label: String? = null,
        /** How many messages were asked for, known only after [attach]. */
        var requested: Int = PAGE_SIZE,
        /** False until [attach], during which a reply can only be matched by target. */
        var attached: Boolean = false,
        /** What the reply batch said about completeness, null when it said nothing. */
        var serverSaysComplete: Boolean? = null,
        /** Where the request paged from. */
        val anchor: HistoryAnchor? = null,
        /** The gap marker a [BackfillKind.GAP] request is filling. */
        val gapId: Long? = null,
        /** The earliest line of the reply batch, from [onBatchClose]. */
        var wireOldest: HistoryAnchor? = null,
        var receiving: Boolean = false,
        /** When this request last saw a reply line, for the watchdog. */
        var lastActivityMs: Long = System.currentTimeMillis(),
        var watchdog: Job? = null,
    )

    /** In-flight backfills, keyed by buffer. */
    private val backfills = mutableMapOf<String, Backfill>()

    /** Sequence for requests, registered just before each is sent. */
    private var nextSeq = 0L

    /** Buffers already asked for a catch-up this session, so TARGETS cannot fan out twice. */
    private val catchupRequested = mutableSetOf<String>()


    /**
     * Catch-up replies expected, so their batch does not close a backfill. A catch-up and a
     * backfill can both be open for a buffer and both answered with a batch naming it.
     */
    private val foreignBatches = mutableListOf<ForeignBatch>()

    private data class ForeignBatch(
        val bufferKey: String,
        /** Order the request was registered in, which is the order it was sent. */
        val seq: Long,
        var requested: Int,
        var label: String? = null,
        /** False until [attachCatchup], during which a reply can only be matched by target. */
        var attached: Boolean = false,
        val registeredMs: Long = System.currentTimeMillis(),
        var complete: Boolean = false,
        var receiving: Boolean = false,
    )

    /** What a reply batch turned out to belong to. */
    private sealed interface Match {
        data class Ours(val backfill: Backfill) : Match
        data class Theirs(val batch: ForeignBatch) : Match
        object None : Match
    }

    /**
     * Newest replayed message per buffer, awaiting a live message to divide from. Written
     * only while the divider window is armed, so a late playback burst cannot arm one.
     */
    private val pendingDivider = mutableMapOf<String, Long>()

    /** When each buffer's divider window closes. */
    private val dividerArmedUntil = mutableMapOf<String, Long>()

    // Backfill lifecycle

    /** True when a backfill is open for [bufferKey]. */
    fun isBackfilling(bufferKey: String): Boolean = backfills.containsKey(bufferKey)

    /**
     * Open a backfill for [bufferKey], returning false when one is already running. Call
     * before sending: the send suspends and a fast reply can arrive first. The label and
     * effective limit follow through [attach]. [anchor] is where the request pages from, and
     * [gapId] the gap marker a [BackfillKind.GAP] request fills.
     */
    fun begin(
        bufferKey: String,
        kind: BackfillKind = BackfillKind.OLDER,
        anchor: HistoryAnchor? = null,
        gapId: Long? = null,
    ): Boolean {
        if (backfills.containsKey(bufferKey)) return false
        val bf = Backfill(bufferKey, kind, seq = nextSeq++, anchor = anchor, gapId = gapId)
        backfills[bufferKey] = bf
        armWatchdog(bf)
        return true
    }

    /**
     * Record what the request for [bufferKey] actually asked for.
     *
     * [label] is the labeled-response label it went out under, or null on a server without
     * labeled-response. [requested] is the limit after the server's advertised ceiling was
     * applied, which is what a short reply is later measured against.
     */
    fun attach(bufferKey: String, label: String?, requested: Int) {
        val bf = backfills[bufferKey] ?: return
        bf.label = label
        bf.requested = requested
        bf.attached = true
    }

    /**
     * Offer a replayed message to the backfill receiving for [bufferKey], returning true when
     * taken, in which case the caller must not add it to the buffer. Messages arriving before
     * the reply batch starts belong to something else and are left alone.
     *
     * [knownDuplicate] counts toward the page but is kept apart from what will be shown.
     */
    fun collect(
        bufferKey: String,
        msg: UiMessage,
        knownDuplicate: Boolean = false,
        isContext: Boolean = false,
    ): Boolean {
        val bf = backfills[bufferKey] ?: return false
        if (!bf.receiving) return false
        // Context messages are shown but do not count: the spec says they "MUST NOT be
        // counted towards the message limit", so a page carrying nothing but context is a
        // page with no history in it.
        bf.lastActivityMs = System.currentTimeMillis()
        if (!isContext) bf.received++
        val target = if (knownDuplicate) bf.suppressed else bf.collected
        if (target.size < MAX_COLLECTED) target.add(msg)
        if (isContext) bf.contextOnly.add(msg.id)
        return true
    }

    /**
     * Note that a CHATHISTORY reply batch has opened. Restarts the watchdog, which was armed
     * for the round trip and would otherwise be timing the transfer as well.
     */
    fun onBatchOpen(bufferKey: String?, label: String?, complete: Boolean? = null) {
        when (val match = resolve(bufferKey, label, consume = false)) {
            is Match.Ours -> {
                match.backfill.receiving = true
                if (complete != null) match.backfill.serverSaysComplete = complete
                armWatchdog(match.backfill)
            }
            is Match.Theirs -> {
                match.batch.receiving = true
                if (complete != null) match.batch.complete = complete
            }
            Match.None -> Unit
        }
    }

    /**
     * Note that a CHATHISTORY reply batch has closed, and finish the backfill it belongs to.
     *
     * [lines] is how many lines the batch carried on the wire, which is what decides whether
     * it was empty. Counting only the lines that became visible messages read a batch of
     * nothing but joins and parts as empty, retiring the control on the first request.
     * [oldest] is its earliest line on the wire, whatever its type, which is where the next
     * page back starts.
     */
    fun onBatchClose(
        bufferKey: String?,
        label: String?,
        lines: Int = 0,
        oldest: HistoryAnchor? = null,
    ) {
        when (val match = resolve(bufferKey, label, consume = true)) {
            is Match.Ours -> {
                match.backfill.linesInBatch = lines
                match.backfill.wireOldest = oldest
                finish(match.backfill.bufferKey, BackfillOutcome.COMPLETE)
            }
            is Match.Theirs -> onCatchupPage(
                CatchupPage(
                    bufferKey = match.batch.bufferKey,
                    requested = match.batch.requested,
                    lines = lines,
                    complete = match.batch.complete,
                    wireOldest = oldest,
                )
            )
            Match.None -> Unit
        }
    }

    /**
     * The buffer key of the only backfill open on [netId], or null when there are none or several.
     * Used to close a request when a rejection names no target.
     */
    fun soleOutstanding(netId: String, unlabelledOnly: Boolean = false): String? =
        backfills.entries
            .filter { (key, bf) -> key.startsWith("$netId::") && !(unlabelledOnly && bf.attached && bf.label != null) }
            .map { it.key }
            .singleOrNull()

    /**
     * Identify the request a FAIL answered, matched as a reply batch is: by [label], otherwise
     * the earliest request waiting on [bufferKey]. A catch-up is dropped here, since no batch
     * will follow to close it.
     */
    fun failedRequest(label: String?, bufferKey: String?): FailedHistoryRequest =
        when (val match = resolve(bufferKey, label, consume = false)) {
            is Match.Ours -> FailedHistoryRequest.Backfill(match.backfill.bufferKey)
            is Match.Theirs -> {
                foreignBatches.remove(match.batch)
                FailedHistoryRequest.Catchup
            }
            Match.None -> FailedHistoryRequest.Unknown
        }

    /** Close the backfill for [bufferKey] with [outcome], if one is open. */
    fun finish(bufferKey: String, outcome: BackfillOutcome) {
        val bf = backfills.remove(bufferKey) ?: return
        bf.watchdog?.cancel()
        // Per the chathistory spec, a server "MAY return more or fewer [than limit] due to
        // implementation constraints", so page length says nothing about whether more
        // exists. Only two things do: the draft/chathistory-end tag, and an empty batch.
        val exhausted = outcome == BackfillOutcome.COMPLETE &&
            (bf.serverSaysComplete == true || bf.linesInBatch == 0)
        onFinished(
            BackfillResult(
                bufferKey = bf.bufferKey,
                kind = bf.kind,
                messages = bf.collected.toList(),
                suppressed = bf.suppressed.toList(),
                contextIds = bf.contextOnly.toSet(),
                outcome = outcome,
                exhausted = exhausted,
                requestAnchor = bf.anchor,
                labelled = bf.attached && bf.label != null,
                wireOldest = bf.wireOldest,
                gapId = bf.gapId,
            )
        )
    }

    /**
     * Register a catch-up for [bufferKey] before its request is sent, so [resolve] can tell its
     * reply from a backfill's and report it as a [CatchupPage] when it closes. Returns a ticket
     * for [attachCatchup], or for [dropCatchup] when nothing went out.
     */
    fun expectCatchup(bufferKey: String, requested: Int): Long {
        val now = System.currentTimeMillis()
        // A reply that never came must not sit here waiting to match an unrelated batch.
        foreignBatches.removeAll { now - it.registeredMs > FOREIGN_BATCH_TTL_MS }
        if (foreignBatches.size >= MAX_FOREIGN_BATCHES) foreignBatches.removeAt(0)
        val seq = nextSeq++
        foreignBatches.add(ForeignBatch(bufferKey, seq, requested))
        return seq
    }

    /** Record the [label] and effective limit the catch-up [ticket] went out with. */
    fun attachCatchup(ticket: Long, label: String?, requested: Int) {
        val batch = foreignBatches.firstOrNull { it.seq == ticket } ?: return
        batch.label = label
        batch.requested = requested
        batch.attached = true
    }

    /** Forget the catch-up [ticket], whose request was never sent. */
    fun dropCatchup(ticket: Long) {
        foreignBatches.removeAll { it.seq == ticket && !it.receiving }
    }

    /**
     * Match a reply to the request it answers. A label decides outright. Without one, the
     * earliest request waiting on the target takes it, since a server answers in the order it
     * was asked. Only the close sets [consume], so a batch's open and close agree.
     */
    private fun resolve(bufferKey: String?, label: String?, consume: Boolean): Match {
        if (label != null) {
            foreignBatches.firstOrNull { it.label == label }?.let { batch ->
                if (consume) foreignBatches.remove(batch)
                return Match.Theirs(batch)
            }
            backfills.values.firstOrNull { it.attached && it.label == label }?.let { return Match.Ours(it) }
            // A reply that beat its request's bookkeeping back: only unattached requests remain.
            return earliestWaiting(bufferKey, consume) { attached, _ -> !attached }
        }
        // A request that went out with a label expects a labelled reply.
        return earliestWaiting(bufferKey, consume) { attached, sentLabel -> !attached || sentLabel == null }
    }

    private class Waiting(val seq: Long, val receiving: Boolean, val match: Match)

    /**
     * The earliest request on [bufferKey] that [eligible] accepts, given whether it is attached
     * and the label it went out with. A batch opens on the earliest not yet receiving and
     * closes on the earliest receiving.
     */
    private fun earliestWaiting(
        bufferKey: String?,
        consume: Boolean,
        eligible: (attached: Boolean, label: String?) -> Boolean,
    ): Match {
        val key = bufferKey ?: return Match.None
        val waiting = buildList {
            backfills[key]?.takeIf { eligible(it.attached, it.label) }
                ?.let { add(Waiting(it.seq, it.receiving, Match.Ours(it))) }
            foreignBatches.filter { it.bufferKey == key && eligible(it.attached, it.label) }
                .forEach { add(Waiting(it.seq, it.receiving, Match.Theirs(it))) }
        }
        val pick = waiting.filter { it.receiving == consume }.minByOrNull { it.seq }
            ?: waiting.minByOrNull { it.seq }
            ?: return Match.None
        val match = pick.match
        if (consume && match is Match.Theirs) foreignBatches.remove(match.batch)
        return match
    }

    /**
     * Give up on [bf] once it has been quiet for [BACKFILL_TIMEOUT_MS].
     *
     * Idle time rather than total time: a page still arriving is not a stalled request, and
     * cutting one short delivers half of it and lets the rest scatter into the buffer.
     */
    private fun armWatchdog(bf: Backfill) {
        bf.watchdog?.cancel()
        bf.lastActivityMs = System.currentTimeMillis()
        bf.watchdog = scope.launch {
            while (true) {
                val idleFor = System.currentTimeMillis() - bf.lastActivityMs
                val remaining = BACKFILL_TIMEOUT_MS - idleFor
                if (remaining <= 0) break
                delay(remaining)
            }
            finish(bf.bufferKey, BackfillOutcome.ABANDONED)
        }
    }

    // Catch-up throttling

    /** Allow [bufferKey] another catch-up, for a channel we left and may rejoin. */
    fun releaseCatchup(bufferKey: String) {
        catchupRequested.remove(bufferKey)
        foreignBatches.removeAll { it.bufferKey == bufferKey && !it.receiving }
    }

    /**
     * Claim a catch-up slot for [bufferKey] on [netId]. CHATHISTORY TARGETS can name every
     * buffer a bouncer has ever stored, and each would otherwise become a request.
     */
    fun claimCatchup(netId: String, bufferKey: String, max: Int): Boolean {
        val prefix = "$netId::"
        if (catchupRequested.count { it.startsWith(prefix) } >= max) return false
        return catchupRequested.add(bufferKey)
    }

    // History divider

    /** Open [bufferKey]'s divider window for [forMs] from now. */
    fun armDivider(bufferKey: String, forMs: Long) {
        val now = System.currentTimeMillis()
        dividerArmedUntil[bufferKey] = now + forMs
        if (dividerArmedUntil.size > MAX_TRACKED_DIVIDERS) {
            dividerArmedUntil.entries.removeAll { it.value < now }
        }
    }

    /** Record a replayed message's timestamp, if this buffer's divider window is open. */
    fun noteReplay(bufferKey: String, timeMs: Long) {
        val armedUntil = dividerArmedUntil[bufferKey] ?: return
        if (armedUntil < System.currentTimeMillis()) return
        val prev = pendingDivider[bufferKey] ?: 0L
        if (timeMs > prev) pendingDivider[bufferKey] = timeMs
    }

    /**
     * Claim the divider timestamp for a live message at [liveTimeMs], or null. Claiming
     * closes the window, so one divider per catch-up. The gap requirement stops a boundary
     * being drawn mid-replay, which would leave the rest of it below the line.
     */
    fun claimDivider(bufferKey: String, liveTimeMs: Long): Long? {
        val pending = pendingDivider[bufferKey] ?: return null
        val armedUntil = dividerArmedUntil[bufferKey] ?: 0L
        if (armedUntil < System.currentTimeMillis()) {
            pendingDivider.remove(bufferKey)
            return null
        }
        if (liveTimeMs <= pending + DIVIDER_MIN_GAP_MS) return null
        pendingDivider.remove(bufferKey)
        dividerArmedUntil.remove(bufferKey)
        return pending
    }

    /**
     * Claim the divider timestamp with nothing live to divide from, for when a replay batch
     * closes and no message follows it.
     */
    fun claimTrailingDivider(bufferKey: String): Long? {
        val pending = pendingDivider.remove(bufferKey) ?: return null
        val armedUntil = dividerArmedUntil[bufferKey] ?: 0L
        if (armedUntil < System.currentTimeMillis()) return null
        dividerArmedUntil.remove(bufferKey)
        return pending
    }

    // Teardown

    /** Forget everything tracked for [bufferKey]. */
    fun forget(bufferKey: String) {
        backfills.remove(bufferKey)?.watchdog?.cancel()
        catchupRequested.remove(bufferKey)
        foreignBatches.removeAll { it.bufferKey == bufferKey }
        pendingDivider.remove(bufferKey)
        dividerArmedUntil.remove(bufferKey)
    }

    /** Move everything tracked for [from] onto [to], used when two buffers turn out to be one. */
    fun rename(from: String, to: String) {
        if (from == to) return
        // A request in flight follows the buffer, so it still ends and clears its loading flag.
        backfills.remove(from)?.let { bf ->
            if (backfills.containsKey(to)) {
                bf.watchdog?.cancel()
            } else {
                bf.bufferKey = to
                backfills[to] = bf
            }
        }
        catchupRequested.remove(from)
        foreignBatches.replaceAll { if (it.bufferKey == from) it.copy(bufferKey = to) else it }
        pendingDivider.remove(from)?.let { ts ->
            val prev = pendingDivider[to] ?: 0L
            if (ts > prev) pendingDivider[to] = ts
        }
        dividerArmedUntil.remove(from)?.let { until ->
            val prev = dividerArmedUntil[to] ?: 0L
            if (until > prev) dividerArmedUntil[to] = until
        }
    }

    /**
     * Drop every request and window belonging to [netId]. Called on each registration: a
     * request in flight cannot survive a reconnect.
     */
    fun forgetNetwork(netId: String) {
        val prefix = "$netId::"
        backfills.keys.filter { it.startsWith(prefix) }.forEach { backfills.remove(it)?.watchdog?.cancel() }
        catchupRequested.removeAll { it.startsWith(prefix) }
        foreignBatches.removeAll { it.bufferKey.startsWith(prefix) }
        pendingDivider.keys.filter { it.startsWith(prefix) }.toList().forEach { pendingDivider.remove(it) }
        dividerArmedUntil.keys.filter { it.startsWith(prefix) }.toList().forEach { dividerArmedUntil.remove(it) }
    }

    /** Drop tracking for buffers that no longer exist. */
    fun retainOnly(liveKeys: Set<String>) {
        backfills.keys.filterNot { it in liveKeys }.toList()
            .forEach { backfills.remove(it)?.watchdog?.cancel() }
        catchupRequested.removeAll { it !in liveKeys }
        foreignBatches.removeAll { it.bufferKey !in liveKeys }
        pendingDivider.keys.filterNot { it in liveKeys }.toList().forEach { pendingDivider.remove(it) }
        dividerArmedUntil.keys.filterNot { it in liveKeys }.toList().forEach { dividerArmedUntil.remove(it) }
    }

    companion object {
        /** How many messages to ask for in one backfill page. */
        const val PAGE_SIZE = 50

        /** How many messages to fetch around a reacted-to message that is not loaded. */
        const val REACTION_CONTEXT_SIZE = 5

        /**
         * How long to wait for a reply batch before giving up. Restarted when the batch
         * opens, so the round trip and the transfer are timed separately.
         */
        const val BACKFILL_TIMEOUT_MS = 12_000L


        /** Hard ceiling on one page, in case a server ignores the limit it was given. */
        const val MAX_COLLECTED = 1000

        /** How far past the configured scrollback cap repeated backfills may grow a buffer. */
        const val MAX_BACKFILL_EXTRA = 5000

        /** Ceiling on catch-up requests fired from one CHATHISTORY TARGETS reply. */
        const val MAX_CATCHUP_TARGETS = 40

        /** How long a divider window stays open after a join or a reconnect. */
        const val DIVIDER_WINDOW_MS = 45_000L

        /** Minimum gap between the newest replayed message and a live one to draw a divider. */
        const val DIVIDER_MIN_GAP_MS = 5_000L

        /** Bound on the divider bookkeeping for someone who joins a great many channels. */
        const val MAX_TRACKED_DIVIDERS = 64

        /** Bound on tracked non-backfill replies, for a server that never answers them. */
        const val MAX_FOREIGN_BATCHES = 128

        /** How long an expected non-backfill reply stays claimable. */
        const val FOREIGN_BATCH_TTL_MS = 60_000L

        /**
         * Selector timestamp format for CHATHISTORY anchors. Pinned rather than ISO_INSTANT,
         * which drops the fractional part when it is zero; the spec's grammar keeps it.
         */
        private val ANCHOR_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
                .withZone(java.time.ZoneOffset.UTC)

        /** Format [timeMs] as a CHATHISTORY selector timestamp. */
        fun anchorTimestamp(timeMs: Long): String = ANCHOR_FORMAT.format(Instant.ofEpochMilli(timeMs))
    }
}

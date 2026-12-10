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

import androidx.lifecycle.viewModelScope
import com.boxlabs.hexdroid.IrcViewModel.Companion.MAX_PENDING_REACTIONS
import com.boxlabs.hexdroid.IrcViewModel.PendingReaction
import com.boxlabs.hexdroid.IrcViewModel.ReactionResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

/** Set [key]'s history flags in one update. */
internal fun IrcViewModel.setHistoryFlags(key: String, loading: Boolean, exhausted: Boolean) {
    _state.update { st ->
        val buf = st.buffers[key] ?: return@update st
        if (buf.historyLoading == loading && buf.historyExhausted == exhausted) return@update st
        st.copy(
            buffers = st.buffers + (key to buf.copy(
                historyLoading = loading,
                historyExhausted = exhausted,
            ))
        )
    }
}

/**
 * Merge a completed backfill into its buffer. Ordering and deduplication are the log's
 * job. A page that deduplicates away is not exhaustion: the anchor pointed into a range
 * the disk logs already covered, and the next request anchors above it.
 */
internal fun IrcViewModel.onBackfillFinished(result: BackfillResult) {
    val key = result.bufferKey
    // A stretch fetched from further back than the buffer reaches leaves a hole above what it
    // holds, so paging back starts from the top of what was held.
    if (result.kind == BackfillKind.CONTEXT && !historyAnchors.containsKey(key)) {
        val top = _state.value.buffers[key]?.messages?.firstOrNull { it.from != null }
        val newestFetched = result.messages.maxOfOrNull { it.timeMs }
        if (top != null && newestFetched != null && newestFetched < top.timeMs) {
            historyAnchors[key] = HistoryAnchor.of(top)
        }
    }
    // Older pages continue from the oldest line the server sent, shown or not.
    var stalled = false
    if (result.kind == BackfillKind.OLDER) {
        val pageOldest = result.wireOldest
            ?: (result.messages + result.suppressed)
                .filterNot { it.id in result.contextIds }
                .minByOrNull { it.timeMs }
                ?.let { HistoryAnchor.of(it) }
        if (pageOldest != null) historyAnchors[key] = pageOldest
        // A page that gets no further back ends paging; unlabelled, on the second in a row.
        val from = result.requestAnchor
        val noProgress = result.outcome == BackfillOutcome.COMPLETE && from != null &&
            (pageOldest == null || !pageOldest.isOlderThan(from))
        if (noProgress) {
            val count = (historyStalls[key] ?: 0) + 1
            historyStalls[key] = count
            stalled = result.labelled || count >= 2
        } else if (result.outcome == BackfillOutcome.COMPLETE) {
            historyStalls.remove(key)
        }
    }
    _state.update { st ->
        val buf = st.buffers[key] ?: return@update st
        val baseCap = st.settings.maxScrollbackLines.coerceIn(100, 5000)
        // Recognised on arrival: identity recorded, not shown.
        val base = buf.log.remembering(result.suppressed)
        val merged = base.merge(
            incoming = result.messages,
            baseCap = baseCap,
            maxExtra = ChatHistoryController.MAX_BACKFILL_EXTRA,
            growCapacity = true,
            isOwn = ownLinePredicate(splitKey(key).first),
        )
        // Nothing more to gain once the buffer has grown as far as it may.
        val capped = merged.log.extraCapacity >= ChatHistoryController.MAX_BACKFILL_EXTRA
        st.copy(
            buffers = st.buffers + (key to buf.copy(
                log = merged.log,
                historyLoading = false,
                historyExhausted =
                    if (result.kind == BackfillKind.OLDER) result.exhausted || capped || stalled
                    else buf.historyExhausted,
            ))
        )
    }
    if (result.kind == BackfillKind.GAP) onGapPage(result)
    flushTrailingDivider(key)
    settlePendingReactions(key)
}

/** Record [r] on the message it names in [bufKey], if that message is loaded. */
internal fun IrcViewModel.applyReaction(bufKey: String, r: PendingReaction): ReactionResult {
    val parentId = r.parentId ?: return ReactionResult.MISSING
    var result = ReactionResult.MISSING
    _state.update { st ->
        result = ReactionResult.MISSING
        val buf = st.buffers[bufKey] ?: return@update st
        val idx = buf.messages.indexOfLast { it.msgId == parentId }
        if (idx < 0) return@update st
        val target = buf.messages[idx]
        val who = target.reactions[r.reaction].orEmpty()
        val nextWho = if (r.adding) who + r.fromNick else who - r.fromNick
        val nextReactions =
            if (nextWho.isEmpty()) target.reactions - r.reaction
            else target.reactions + (r.reaction to nextWho)
        if (nextReactions == target.reactions) {
            result = ReactionResult.UNCHANGED
            return@update st
        }
        result = ReactionResult.ATTACHED
        st.copy(buffers = st.buffers + (bufKey to buf.copy(
            log = buf.log.replaceAt(idx, target.copy(reactions = nextReactions))
        )))
    }
    return result
}

/**
 * Hold [r] until its message is fetched, starting the fetch when none is running.
 * Returns false when the message cannot be fetched here.
 */
internal fun IrcViewModel.queueReaction(bufKey: String, r: PendingReaction): Boolean {
    if (r.parentId == null) return false
    if (!supportsChatHistory(bufKey)) return false
    val queue = pendingReactions.getOrPut(bufKey) { ArrayDeque() }
    if (queue.size >= MAX_PENDING_REACTIONS) return false
    queue.addLast(r)
    // A replayed reaction's message may still be on its way in the same replay, so its
    // fetch waits for the replay to end.
    if (!r.isHistory) kickReactionFetch(bufKey)
    return true
}

/**
 * Attach whatever [bufKey]'s pending reactions can now reach, and fetch for the first
 * that is still missing. Waits while the buffer's saved log or held replay is pending,
 * or while a fetch is already running.
 */
internal fun IrcViewModel.kickReactionFetch(bufKey: String) {
    val queue = pendingReactions[bufKey] ?: return
    if (reactionFetchFor.containsKey(bufKey)) return
    if (scrollbackLoads.containsKey(bufKey) || !deferredReplays[bufKey].isNullOrEmpty()) return
    queue.removeAll { applyReaction(bufKey, it) != ReactionResult.MISSING }
    val next = queue.firstOrNull()?.parentId
    if (next == null) {
        pendingReactions.remove(bufKey)
        return
    }
    reactionFetchFor[bufKey] = next
    if (loadMessageContext(bufKey, next, ChatHistoryController.REACTION_CONTEXT_SIZE)) return
    reactionFetchFor.remove(bufKey)
    // Another fetch is running and will kick this one when it ends. With none running,
    // nothing can be fetched, so the reactions are reported as they are.
    val busy = chatHistory.isBackfilling(bufKey) || _state.value.buffers[bufKey]?.historyLoading == true
    if (!busy) failPendingReactions(bufKey)
}

/** Report every reaction waiting on [bufKey] in words. */
internal fun IrcViewModel.failPendingReactions(bufKey: String) {
    val queue = pendingReactions.remove(bufKey) ?: return
    reactionFetchFor.remove(bufKey)
    for (r in queue) reactionFallbackLine(bufKey, r)
}

/**
 * After any fetch into [bufKey]: attach what can be attached, report the reactions whose
 * message the finished fetch was for and did not bring, and fetch for the next one.
 */
internal fun IrcViewModel.settlePendingReactions(bufKey: String) {
    val queue = pendingReactions[bufKey] ?: return
    val fetched = reactionFetchFor.remove(bufKey)
    val left = ArrayDeque<PendingReaction>()
    for (r in queue) {
        when {
            applyReaction(bufKey, r) != ReactionResult.MISSING -> Unit
            fetched != null && r.parentId == fetched -> reactionFallbackLine(bufKey, r)
            else -> left.addLast(r)
        }
    }
    if (left.isEmpty()) {
        pendingReactions.remove(bufKey)
        return
    }
    pendingReactions[bufKey] = left
    kickReactionFetch(bufKey)
}

/** Say [r] in words, for a message that is not available. */
internal fun IrcViewModel.reactionFallbackLine(bufKey: String, r: PendingReaction) {
    // A removal from a message nobody can see tells the reader nothing.
    if (!r.adding) return
    val line = appContext.getString(R.string.reaction_added, r.fromNick, r.reaction)
    append(bufKey, from = null,
        text = "* $line",
        timeMs = r.timeMs, doNotify = false, isLocal = true,
        isHistory = r.isHistory)
}

/** Drop reactions waiting on [bufKey]. */
internal fun IrcViewModel.dropPendingReactions(bufKey: String) {
    pendingReactions.remove(bufKey)
    reactionFetchFor.remove(bufKey)
}

/**
 * Draw the history divider as the last line of a replay that nothing followed, since the
 * usual trigger is the first live message after a catch-up.
 */
internal fun IrcViewModel.flushTrailingDivider(bufferKey: String) {
    val pending = chatHistory.claimTrailingDivider(bufferKey) ?: return
    _state.update { st ->
        val buf = st.buffers[bufferKey] ?: return@update st
        if (buf.messages.isEmpty()) return@update st
        // After the last replayed line: a catch-up reply arrives once the join, topic
        // and member list are already printed.
        val lastReplay = buf.messages.indexOfLast { it.fromHistory }
        if (lastReplay < 0) return@update st
        st.copy(
            buffers = st.buffers + (bufferKey to buf.copy(
                log = buf.log.insertDividerAt(lastReplay + 1, historyDivider(pending))
            ))
        )
    }
}

/** Build the "chat history" separator line for a boundary at [newestReplayMs]. */
internal fun IrcViewModel.historyDivider(newestReplayMs: Long): UiMessage {
    val newestStr = runCatching {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(newestReplayMs))
    }.getOrElse { java.util.Date(newestReplayMs).toString() }
    return UiMessage(
        id = nextUiMsgId.getAndIncrement(),
        timeMs = newestReplayMs + 1L,
        from = null,
        text = appContext.getString(R.string.vm_history_divider, newestStr),
    )
}

/**
 * Fetch the newest page of what [key] missed while away: the page before the first message seen
 * live, or the latest page. A page that doesn't reach back to the newest message held from
 * before this join or connection leaves a gap marker above it. Registered with the controller
 * so its batch can't close a backfill.
 */
internal fun IrcViewModel.requestHistoryCatchup(
    netId: String,
    key: String,
    target: String,
    claimSlot: Boolean = true,
    limit: Int = ChatHistoryController.PAGE_SIZE,
    maxSlots: Int = ChatHistoryController.MAX_CATCHUP_TARGETS,
) {
    val rt = runtimes[netId] ?: return
    if (!rt.client.supportsChatHistory()) return
    if (claimSlot && !chatHistory.claimCatchup(netId, key, maxSlots)) return

    val buf = _state.value.buffers[key]
    val heldBefore = joinStartId[key] ?: historySessionStartId[netId] ?: Long.MAX_VALUE
    // How far back the page has to reach: the newest message held from before, or when we
    // left the channel, whichever is later.
    val held = buf?.messages
        ?.filter { it.from != null && (it.fromLog || it.id < heldBefore) }
        ?.maxByOrNull { it.timeMs }
        ?.let { HistoryAnchor.of(it) }
    val leftAt = leftChannelAtMs.remove(key)
    val since = if (leftAt != null && (held == null || leftAt > held.timeMs)) HistoryAnchor(leftAt, null) else held
    if (since != null) catchupSince[key] = since else catchupSince.remove(key)

    // A server that takes no timestamp selector needs a msgid anchor.
    val needsMsgId = !rt.client.acceptsHistoryTimestamps()
    // The first message seen live, absent until traffic arrives.
    val to = sessionFirstLive[key]
        ?.takeIf { (!needsMsgId || it.msgId != null) && (since == null || it.timeMs > since.timeMs) }
    val toTs = to?.let { runCatching { ChatHistoryController.anchorTimestamp(it.timeMs) }.getOrNull() }

    // Before sending, so replies are matched in the order requests went out.
    val ticket = chatHistory.expectCatchup(key, limit)
    viewModelScope.launch {
        val request = runCatching {
            if (to != null) rt.client.requestChatHistoryBefore(target, toTs, to.msgId, limit)
            else rt.client.requestChatHistoryLatest(target, limit)
        }.getOrNull()
        if (request != null) chatHistory.attachCatchup(ticket, request.label, request.limit)
        else chatHistory.dropCatchup(ticket)
    }
}

/**
 * Mark what a catch-up page left missing. A short page, one marked as the end, or one reaching
 * back to what the buffer held from before missed nothing; otherwise a gap marker goes above it.
 */
internal fun IrcViewModel.onCatchupPage(page: CatchupPage) {
    val since = catchupSince.remove(page.bufferKey) ?: return
    val oldest = page.wireOldest ?: return
    if (page.complete || page.lines < page.requested || oldest.reaches(since)) return
    openHistoryGap(page.bufferKey, since, oldest)
}

/** Fetch [target]'s missed history once [key]'s saved log has been read, so what it holds is known. */
internal fun IrcViewModel.requestCatchupAfterLog(
    netId: String,
    key: String,
    target: String,
    limit: Int,
    maxSlots: Int = Int.MAX_VALUE,
) {
    if (scrollbackLoads.containsKey(key)) {
        if (!chatHistory.claimCatchup(netId, key, maxSlots)) return
        pendingCatchups[key] = limit
        return
    }
    requestHistoryCatchup(netId, key, target, limit = limit, maxSlots = maxSlots)
}

/** Send the catch-up [key] was waiting to send, if any. */
internal fun IrcViewModel.runPendingCatchup(key: String) {
    val limit = pendingCatchups.remove(key) ?: return
    val (netId, target) = splitKey(key)
    requestHistoryCatchup(netId, key, target, claimSlot = false, limit = limit)
}

/**
 * Mark the messages missing from [key] between [since] and [cursor] with a line above the oldest
 * one fetched, and record it in the log so a later session can mark it again. Nothing is marked
 * where the server could not be asked for them.
 */
internal fun IrcViewModel.openHistoryGap(key: String, since: HistoryAnchor, cursor: HistoryAnchor) {
    val rt = runtimes[splitKey(key).first] ?: return
    if (cursor.msgId == null && !rt.client.acceptsHistoryTimestamps()) return
    val markerId = nextUiMsgId.getAndIncrement()
    var opened = false
    _state.update { st ->
        opened = false
        val buf = st.buffers[key] ?: return@update st
        // Above the oldest line fetched, by msgid or else by time. Stamped with the held end, so
        // whatever fills the gap is placed below it.
        val at = cursor.msgId?.let { id -> buf.messages.indexOfFirst { it.msgId == id } }?.takeIf { it >= 0 }
            ?: buf.messages.indexOfFirst { it.timeMs >= cursor.timeMs && it.timeMs > since.timeMs }.takeIf { it >= 0 }
            ?: buf.messages.size
        val marker = UiMessage(
            id = markerId,
            timeMs = since.timeMs,
            from = null,
            text = appContext.getString(R.string.vm_history_gap),
        )
        opened = true
        st.copy(buffers = st.buffers + (key to buf.copy(
            log = buf.log.insertDividerAt(at, marker),
            historyGaps = buf.historyGaps + markerId,
        )))
    }
    if (!opened) return
    historyGaps[markerId] = HistoryGap(since, cursor)
    // Stamped with the held end, which is where it's placed when the log is read back.
    writeLogLine(key, since.timeMs, from = null, text = IrcViewModel.LOG_GAP_LINE, isAction = false)
}

/** Take the gap marker [gapId] out of [key] and forget the gap. */
internal fun IrcViewModel.closeHistoryGap(key: String, gapId: Long) {
    historyGaps.remove(gapId)
    _state.update { st ->
        val buf = st.buffers[key] ?: return@update st
        if (gapId !in buf.historyGaps) return@update st
        val keep = buf.messages.mapNotNullTo(HashSet()) { m -> m.id.takeIf { it != gapId } }
        st.copy(buffers = st.buffers + (key to buf.copy(
            log = buf.log.retaining(keep),
            historyGaps = buf.historyGaps - gapId,
            historyGapLoading = buf.historyGapLoading?.takeIf { it != gapId },
        )))
    }
}

/**
 * Fetch the page of missing messages just older than what the gap [gapId] in [key] has reached.
 * [auto] is a fill started by the marker scrolling into view, which a gap whose last request
 * went unanswered doesn't take.
 */
internal fun IrcViewModel.fillHistoryGap(key: String, gapId: Long, auto: Boolean = false) {
    val gap = historyGaps[gapId] ?: return
    if (auto && gap.failed) return
    val buf = _state.value.buffers[key] ?: return
    if (gapId !in buf.historyGaps || buf.historyGapLoading != null) return
    // A marker trimmed off the top leaves the gap above everything held, where paging back reaches it.
    if (buf.messages.none { it.id == gapId }) {
        closeHistoryGap(key, gapId)
        return
    }
    val (netId, bufferName) = splitKey(key)
    val rt = runtimes[netId] ?: return
    if (!rt.client.supportsChatHistory()) return
    // A gap read back from a log has only times, which some servers can't page from.
    if (gap.cursor.msgId == null && !rt.client.acceptsHistoryTimestamps()) {
        closeHistoryGap(key, gapId)
        return
    }
    val cursorTs = runCatching { ChatHistoryController.anchorTimestamp(gap.cursor.timeMs) }.getOrNull()

    // Before sending: the send suspends and a reply can arrive before it resumes.
    if (!chatHistory.begin(key, BackfillKind.GAP, gap.cursor, gapId)) return
    setGapLoading(key, gapId)
    viewModelScope.launch {
        val request = runCatching {
            rt.client.requestChatHistoryBefore(
                target = bufferName,
                beforeTimestamp = cursorTs,
                beforeMsgId = gap.cursor.msgId,
                limit = ChatHistoryController.PAGE_SIZE,
            )
        }.getOrNull()
        if (request == null) {
            chatHistory.finish(key, BackfillOutcome.ABANDONED)
            return@launch
        }
        chatHistory.attach(key, request.label, request.limit)
    }
}

/**
 * Move the gap a finished [BackfillKind.GAP] page was filling down to where the page reached,
 * or close it once the page reaches what was held, the server has nothing more, or it sends the
 * same page again.
 */
internal fun IrcViewModel.onGapPage(result: BackfillResult) {
    val key = result.bufferKey
    val gapId = result.gapId ?: return
    val gap = historyGaps[gapId]
    if (gap == null) {
        setGapLoading(key, null)
        return
    }
    if (result.outcome != BackfillOutcome.COMPLETE) {
        historyGaps[gapId] = gap.copy(failed = true)
        setGapLoading(key, null)
        return
    }
    val pageOldest = result.wireOldest
        ?: (result.messages + result.suppressed).minByOrNull { it.timeMs }?.let { HistoryAnchor.of(it) }
    if (result.exhausted || pageOldest == null || pageOldest.reaches(gap.since) || !pageOldest.isOlderThan(gap.cursor)) {
        closeHistoryGap(key, gapId)
    } else {
        historyGaps[gapId] = HistoryGap(gap.since, pageOldest)
        setGapLoading(key, null)
    }
}

/** Show [gapId] as the gap [key] is filling, or none. */
private fun IrcViewModel.setGapLoading(key: String, gapId: Long?) {
    _state.update { st ->
        val buf = st.buffers[key] ?: return@update st
        if (buf.historyGapLoading == gapId) st
        else st.copy(buffers = st.buffers + (key to buf.copy(historyGapLoading = gapId)))
    }
}

/**
 * Drop this network's history bookkeeping on registration. "Exhausted" described the
 * previous connection, so buffers get another chance rather than hiding the control.
 */
internal fun IrcViewModel.clearHistoryStateFor(netId: String) {
    // Fetches in flight die with the connection, so what they were for is reported now.
    pendingReactions.keys.filter { it.startsWith("$netId::") }.forEach { failPendingReactions(it) }
    chatHistory.forgetNetwork(netId)
    historySessionStartId[netId] = nextUiMsgId.get()
    val prefix = "$netId::"
    historyAnchors.keys.filter { it.startsWith(prefix) }.toList().forEach { historyAnchors.remove(it) }
    historyStalls.keys.filter { it.startsWith(prefix) }.toList().forEach { historyStalls.remove(it) }
    sessionFirstLive.keys.filter { it.startsWith(prefix) }.toList().forEach { sessionFirstLive.remove(it) }
    catchupSince.keys.filter { it.startsWith(prefix) }.toList().forEach { catchupSince.remove(it) }
    pendingCatchups.keys.filter { it.startsWith(prefix) }.toList().forEach { pendingCatchups.remove(it) }
    _state.update { st ->
        var changed = false
        var bufs = st.buffers
        for ((k, b) in st.buffers) {
            if (!k.startsWith(prefix)) continue
            if (!b.historyLoading && !b.historyExhausted && b.historyGapLoading == null) continue
            bufs = bufs + (k to b.copy(historyLoading = false, historyExhausted = false, historyGapLoading = null))
            changed = true
        }
        if (changed) st.copy(buffers = bufs) else st
    }
}

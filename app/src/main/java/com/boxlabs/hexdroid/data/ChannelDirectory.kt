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

package com.boxlabs.hexdroid.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DirectoryNetwork(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
)

data class DirectoryChannel(
    val networkId: String,
    val name: String,
    val users: Int,
    val topic: String,
) {
    /** Identifies the channel on its network, ignoring case. */
    val key: String get() = "$networkId/${name.lowercase()}"
}

data class DirectoryTopic(
    val id: String,
    /** English label, used when the app has no translation for [id]. */
    val label: String,
    val channels: List<DirectoryChannel>,
)

data class ChannelDirectory(
    val generatedAt: String?,
    val networks: List<DirectoryNetwork>,
    val topics: List<DirectoryTopic>,
) {
    private val byKey: Map<String, DirectoryChannel> by lazy {
        topics.flatMap { it.channels }.associateBy { it.key }
    }

    fun network(id: String): DirectoryNetwork? = networks.firstOrNull { it.id == id }

    fun channel(key: String): DirectoryChannel? = byKey[key]

    /** Topics that have at least one channel. */
    val usableTopics: List<DirectoryTopic> get() = topics.filter { it.channels.isNotEmpty() }

    /** Channels for [topicIds] in directory order, each listed once, under the first topic it appears in. */
    fun channelsFor(topicIds: Collection<String>): List<Pair<DirectoryTopic, List<DirectoryChannel>>> {
        val seen = HashSet<String>()
        return topics.filter { it.id in topicIds }.mapNotNull { t ->
            val list = t.channels.filter { seen.add(it.key) }
            if (list.isEmpty()) null else t to list
        }
    }

    /** The chosen channels among those listed for [topicIds], matched by [DirectoryChannel.key]. */
    fun picksFor(topicIds: Collection<String>, keys: Collection<String>): List<ChannelPick> {
        val wanted = keys.toSet()
        return channelsFor(topicIds).flatMap { it.second }
            .filter { it.key in wanted }
            .mapNotNull { c -> network(c.networkId)?.let { ChannelPick(it, c.name) } }
    }
}

/** A suggested channel the user chose to join. */
data class ChannelPick(val network: DirectoryNetwork, val channel: String)

/** The profile among these for [net]: same host first, then the same name ignoring case and punctuation. */
fun List<NetworkProfile>.profileFor(net: DirectoryNetwork): NetworkProfile? {
    fun norm(s: String) = s.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
    return firstOrNull { it.host.equals(net.host, ignoreCase = true) }
        ?: firstOrNull { norm(it.name) == norm(net.name) }
}

/** One page of results from the channel search on hexdroid.org. */
data class ChannelSearchPage(
    val total: Int,
    /** Offset of the next page, or null on the last one. */
    val next: Int?,
    val networks: List<DirectoryNetwork>,
    val channels: List<DirectoryChannel>,
) {
    fun network(id: String): DirectoryNetwork? = networks.firstOrNull { it.id == id }
}

sealed interface DirectoryState {
    data object Loading : DirectoryState
    data class Ready(val directory: ChannelDirectory) : DirectoryState
    data object Unavailable : DirectoryState
}

/**
 * Channel suggestions published on hexdroid.org from netsplit.de's channel search, and the search
 * over every channel gathered there. Loads the live suggestions file, falling back to the last
 * downloaded copy and then the bundled asset.
 */
object ChannelDirectoryStore {
    const val URL = "https://hexdroid.org/directory.json"
    const val SEARCH_URL = "https://hexdroid.org/channels.json"
    const val NETSPLIT_URL = "https://netsplit.de/"

    private const val ASSET = "directory.json"
    private const val CACHE_FILE = "channel-directory.json"
    private const val MAX_BYTES = 512 * 1024
    private const val MAX_TOPICS = 40
    private const val MAX_CHANNELS_PER_TOPIC = 50
    private const val MAX_SEARCH_RESULTS = 100

    private val ID_RE = Regex("^[a-z0-9_-]{1,32}$")
    private val HOST_RE = Regex("^(?=.{4,253}$)[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$")
    private val CHANNEL_RE = Regex("^[#&][^\\s,\\u0007]{1,63}$")
    private val CONTROL_RE = Regex("[\\u0000-\\u001F\\u007F]")

    private val _state = MutableStateFlow<DirectoryState>(DirectoryState.Loading)
    val state: StateFlow<DirectoryState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var live = false

    private val searchedChannels = ConcurrentHashMap<String, DirectoryChannel>()
    private val searchedNetworks = ConcurrentHashMap<String, DirectoryNetwork>()

    private val client: OkHttpClient by lazy {
        com.boxlabs.hexdroid.MediaCache.http.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /** Start loading unless a load is running or the live file is already loaded. */
    fun request(context: Context) {
        val app = context.applicationContext
        synchronized(this) {
            if (job?.isActive == true) return
            if (live && _state.value is DirectoryState.Ready) return
            job = scope.launch { load(app) }
        }
    }

    private fun load(app: Context) {
        if (_state.value !is DirectoryState.Ready) _state.value = DirectoryState.Loading

        val fetched = fetch()
        val fromNetwork = fetched?.let { parse(it) }
        if (fetched != null && fromNetwork != null) {
            live = true
            _state.value = DirectoryState.Ready(fromNetwork)
            runCatching { cacheFile(app).writeText(fetched) }
            return
        }

        if (_state.value is DirectoryState.Ready) return
        val fallback = runCatching { cacheFile(app).takeIf { it.isFile }?.readText() }.getOrNull()?.let { parse(it) }
            ?: runCatching { app.assets.open(ASSET).bufferedReader().use { it.readText() } }.getOrNull()?.let { parse(it) }
        _state.value = if (fallback != null && fallback.usableTopics.isNotEmpty()) {
            DirectoryState.Ready(fallback)
        } else {
            DirectoryState.Unavailable
        }
    }

    /**
     * Searches every channel gathered on hexdroid.org for [query], keeping channels on networks the
     * app can join. Null when the search fails.
     */
    suspend fun search(query: String, start: Int = 0): ChannelSearchPage? = withContext(Dispatchers.IO) {
        val url = SEARCH_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", query.trim().take(60))
            .addQueryParameter("joinable", "1")
            .apply { if (start > 0) addQueryParameter("start", start.toString()) }
            .build()
            .toString()
        val page = fetch(url)?.let { parseSearch(it) } ?: return@withContext null
        page.networks.forEach { searchedNetworks[it.id] = it }
        page.channels.forEach { searchedChannels[it.key] = it }
        page
    }

    /** The channels for [keys], from the suggestions or earlier searches, in the order given. */
    fun resolvePicks(keys: List<String>): List<ChannelPick> {
        val dir = (_state.value as? DirectoryState.Ready)?.directory
        return keys.distinct().mapNotNull { key ->
            val ch = dir?.channel(key) ?: searchedChannels[key] ?: return@mapNotNull null
            val net = network(ch.networkId) ?: return@mapNotNull null
            ChannelPick(net, ch.name)
        }
    }

    /** A network from the suggestions or an earlier search. */
    fun network(id: String): DirectoryNetwork? =
        (_state.value as? DirectoryState.Ready)?.directory?.network(id) ?: searchedNetworks[id]

    /** True when [channel] is already on the autojoin list of its network among [profiles]. */
    fun isAdded(profiles: List<NetworkProfile>, channel: DirectoryChannel): Boolean {
        val net = network(channel.networkId) ?: return false
        val profile = profiles.profileFor(net) ?: return false
        return profile.autoJoin.any { it.channel.equals(channel.name, ignoreCase = true) }
    }

    private fun cacheFile(context: Context) = File(context.filesDir, CACHE_FILE)

    private fun fetch(url: String = URL): String? = runCatching {
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body
            val len = body.contentLength()
            if (len > MAX_BYTES) return@use null
            val bytes = body.byteStream().use { it.readNBytesCompat(MAX_BYTES + 1) }
            if (bytes.size > MAX_BYTES) null else String(bytes, Charsets.UTF_8)
        }
    }.getOrNull()

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** Parse and validate a directory file. Returns null if it isn't a usable version 1 file. */
    fun parse(json: String): ChannelDirectory? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("version", 0) != 1) return null
        val networks = parseNetworks(root.optJSONArray("networks") ?: return null)
        val netIds = networks.map { it.id }.toSet()

        val topics = buildList<DirectoryTopic> {
            val arr = root.optJSONArray("topics") ?: return null
            for (i in 0 until minOf(arr.length(), MAX_TOPICS)) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (!ID_RE.matches(id) || any { it.id == id }) continue
                val label = clean(o.optString("label"), 40).ifBlank { id }
                val chans = o.optJSONArray("channels")?.let { parseChannels(it, netIds, MAX_CHANNELS_PER_TOPIC) }.orEmpty()
                add(DirectoryTopic(id, label, chans))
            }
        }

        ChannelDirectory(
            generatedAt = root.optString("generated").takeIf { it.isNotBlank() },
            networks = networks,
            topics = topics,
        )
    }.getOrNull()

    /** Parse and validate a page of search results. Returns null if it isn't a version 1 response. */
    fun parseSearch(json: String): ChannelSearchPage? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("version", 0) != 1) return null
        val networks = parseNetworks(root.optJSONArray("networks") ?: return null)
        val channels = parseChannels(root.optJSONArray("channels") ?: return null, networks.map { it.id }.toSet(), MAX_SEARCH_RESULTS)
        ChannelSearchPage(
            total = root.optInt("total", channels.size).coerceAtLeast(channels.size),
            next = root.optInt("next", -1).takeIf { it > 0 },
            networks = networks,
            channels = channels,
        )
    }.getOrNull()

    /** TLS networks with a valid id, name, host and port, each listed once. */
    private fun parseNetworks(arr: JSONArray): List<DirectoryNetwork> = buildList<DirectoryNetwork> {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val name = clean(o.optString("name"), 40)
            val host = o.optString("host")
            val port = o.optInt("port", 6697)
            if (!o.optBoolean("tls", true)) continue
            if (!ID_RE.matches(id) || name.isBlank() || !HOST_RE.matches(host) || port !in 1..65535) continue
            if (none { it.id == id }) add(DirectoryNetwork(id, name, host.lowercase(), port))
        }
    }

    /** Valid channels on [netIds], each listed once, up to [max]. */
    private fun parseChannels(arr: JSONArray, netIds: Set<String>, max: Int): List<DirectoryChannel> = buildList<DirectoryChannel> {
        for (j in 0 until arr.length()) {
            if (size >= max) break
            val c = arr.optJSONObject(j) ?: continue
            val net = c.optString("net")
            val name = c.optString("name")
            if (net !in netIds || !CHANNEL_RE.matches(name)) continue
            val ch = DirectoryChannel(
                networkId = net,
                name = name,
                users = c.optInt("users", 0).coerceAtLeast(0),
                topic = clean(c.optString("topic"), 300),
            )
            if (none { it.key == ch.key }) add(ch)
        }
    }

    private fun clean(s: String, max: Int): String =
        s.replace(CONTROL_RE, " ").replace(Regex("\\s+"), " ").trim().take(max)
}

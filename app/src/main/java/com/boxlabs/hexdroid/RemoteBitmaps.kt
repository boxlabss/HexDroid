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

import android.graphics.Bitmap
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Fetcher for server-supplied images (network icons, metadata avatars). Callers must first check
 * the image-previews opt-in and an unproxied profile, since this bypasses any proxy. https only,
 * public addresses only, redirects followed within https, with byte and pixel caps. Images go
 * through the image disk cache; failures mean no image and are not retried for a while.
 */
object RemoteBitmaps {

    private const val TAG = "RemoteBitmaps"

    private const val MAX_CACHED_BYTES = 8 * 1024 * 1024
    private const val MAX_FAILED = 256

    /** Largest download. Decoding samples it down, so this bounds transfer, not memory. */
    private const val MAX_BYTES = 2 * 1024 * 1024

    /** Longest decoded edge: the largest avatar shown (44dp) at high density. */
    private const val MAX_EDGE_PX = 160

    /** Retry delay after a network error, which may clear on its own. */
    private const val RETRY_AFTER_ERROR_MS = 2 * 60_000L

    /** Retry delay after the server or the image itself was refused. */
    private const val RETRY_AFTER_REJECT_MS = 30 * 60_000L

    /** Decoded images, bounded by bytes. */
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHED_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private val inFlight = HashMap<String, Deferred<Bitmap?>>()

    /** For each URL that failed, when it may be tried again. */
    private val failedUntil = HashMap<String, Long>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: OkHttpClient by lazy {
        val builder = MediaCache.publicHttp.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
        MediaCache.imageDiskCache()?.let { builder.cache(it) }
        builder.build()
    }

    /** Cached bitmap for [url], or null when it has not been fetched yet. */
    fun cached(url: String): Bitmap? = cache.get(url)

    /** Drop every decoded image. Callers fetch again as needed. */
    fun trim() {
        cache.evictAll()
    }

    /** Drop every decoded image and every remembered failure. */
    fun clear() {
        cache.evictAll()
        synchronized(failedUntil) { failedUntil.clear() }
    }

    /**
     * Fetch and decode [url]. Null on any failure, or while a recent failure is still being
     * waited out. A cached result short-circuits and concurrent calls for one URL share a request.
     */
    suspend fun fetch(url: String): Bitmap? {
        cached(url)?.let { return it }
        if (waitingOut(url)) return null
        val request = synchronized(inFlight) {
            inFlight[url] ?: scope.async { download(url) }.also { job ->
                inFlight[url] = job
                job.invokeOnCompletion { synchronized(inFlight) { inFlight.remove(url) } }
            }
        }
        return request.await()
    }

    /** Fetch [url] in the background and pass the image to [onLoaded] when it arrives. */
    fun load(url: String, onLoaded: (Bitmap) -> Unit) {
        if (waitingOut(url)) return
        scope.launch {
            fetch(url)?.let { bmp -> runCatching { onLoaded(bmp) } }
        }
    }

    private fun waitingOut(url: String): Boolean = synchronized(failedUntil) {
        val until = failedUntil[url] ?: return false
        if (System.currentTimeMillis() < until) return true
        failedUntil.remove(url)
        false
    }

    private fun failed(url: String, reason: String, retryAfterMs: Long): Bitmap? {
        Log.d(TAG, "Not loaded ($reason): $url")
        synchronized(failedUntil) {
            if (failedUntil.size >= MAX_FAILED) failedUntil.clear()
            failedUntil[url] = System.currentTimeMillis() + retryAfterMs
        }
        return null
    }

    private fun download(url: String): Bitmap? {
        if (!url.startsWith("https://", ignoreCase = true)) return failed(url, "not https", RETRY_AFTER_REJECT_MS)
        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("User-Agent", "HexDroid IRC")
                .header("Accept", "image/webp,image/png,image/jpeg,image/gif,image/*;q=0.8")
                .build()
        }.getOrElse { return failed(url, "bad URL", RETRY_AFTER_REJECT_MS) }

        val bytes = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return failed(url, "HTTP ${response.code}", RETRY_AFTER_REJECT_MS)
                val body = response.body
                if (body.contentLength() > MAX_BYTES) return failed(url, "larger than $MAX_BYTES bytes", RETRY_AFTER_REJECT_MS)
                body.byteStream().use { readCapped(it) }
                    ?: return failed(url, "larger than $MAX_BYTES bytes", RETRY_AFTER_REJECT_MS)
            }
        } catch (e: Exception) {
            return failed(url, e.javaClass.simpleName, RETRY_AFTER_ERROR_MS)
        }

        val bmp = runCatching { MediaCache.decodeWithin(bytes, MAX_EDGE_PX) }.getOrNull()
            ?: return failed(url, "undecodable image", RETRY_AFTER_REJECT_MS)
        cache.put(url, bmp)
        return bmp
    }

    /** All of [input], or null once it passes [MAX_BYTES]. */
    private fun readCapped(input: InputStream): ByteArray? {
        val buf = ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            buf.write(chunk, 0, n)
            if (buf.size() > MAX_BYTES) return null
        }
        return buf.toByteArray()
    }
}

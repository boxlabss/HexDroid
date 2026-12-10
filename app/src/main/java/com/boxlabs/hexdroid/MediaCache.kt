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

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * The app's media caches and shared HTTP client: decoded preview images, the image disk cache,
 * WebView's caches and staged files, with trims for memory pressure and for Settings.
 */
object MediaCache {

    private const val IMAGE_DISK_CACHE_DIR = "image_preview_cache"
    private const val IMAGE_DISK_CACHE_BYTES = 10L * 1024 * 1024

    /** WebView caches larger than this are dropped at startup. */
    private const val WEBVIEW_CACHE_LIMIT_BYTES = 24L * 1024 * 1024

    /** Where Android System WebView keeps its caches inside cacheDir, across versions. */
    private val WEBVIEW_CACHE_DIRS = listOf("WebView", "org.chromium.android_webview")

    /** Staging folders for DCC sends and script uploads. */
    private val STAGING_DIRS = listOf("dcc_out", "script_upload")
    private const val STALE_STAGING_MS = 24L * 60 * 60 * 1000

    /** Rows kept above what a preview box shows, so a narrower pane still fills it. */
    private const val PREVIEW_CROP_MARGIN = 1.5f

    /** Longest edge for any decoded preview, whatever the box. */
    private const val PREVIEW_MAX_EDGE = 1600

    @Volatile
    private var appContext: Context? = null

    /** Gives the caches the application context. Called once at startup. */
    fun init(ctx: Context) {
        appContext = ctx.applicationContext
    }

    /** True once a WebView exists in this process, after which its cache files are in use. */
    @Volatile
    var webViewCreated = false
        private set

    fun noteWebViewCreated() {
        webViewCreated = true
    }

    /** One connection pool and dispatcher for every OkHttp client. Derive clients with newBuilder(). */
    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 1, TimeUnit.MINUTES))
            .build()
    }

    /** True for an address on the public internet. */
    fun isPublic(a: InetAddress): Boolean {
        if (a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress ||
            a.isSiteLocalAddress || a.isMulticastAddress) return false
        val b = a.address
        return when (a) {
            // 0.0.0.0/8, 100.64.0.0/10 carrier-grade NAT, 198.18.0.0/15 benchmarking, 240.0.0.0/4 reserved.
            is Inet4Address -> {
                val o0 = b[0].toInt() and 0xff
                val o1 = b[1].toInt() and 0xff
                !(o0 == 0 || o0 >= 240 || (o0 == 100 && (o1 and 0xc0) == 64) || (o0 == 198 && (o1 and 0xfe) == 18))
            }
            // fc00::/7, unique local.
            is Inet6Address -> (b[0].toInt() and 0xfe) != 0xfc
            else -> true
        }
    }

    private object PublicDns : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val found = Dns.SYSTEM.lookup(hostname).filter { isPublic(it) }
            if (found.isEmpty()) throw UnknownHostException("$hostname has no public address")
            return found
        }
    }

    /** Refuses a connection to a non-public address, which an IP literal reaches without DNS. */
    private val publicOnly = Interceptor { chain ->
        val addr = chain.connection()?.route()?.socketAddress?.address
        if (addr != null && !isPublic(addr)) throw IOException("Refusing a non-public address")
        chain.proceed(chain.request())
    }

    /**
     * [http] for URLs other people choose: only public addresses, at every redirect, and
     * redirects never leave https.
     */
    val publicHttp: OkHttpClient by lazy {
        http.newBuilder()
            .dns(PublicDns)
            .addNetworkInterceptor(publicOnly)
            .followRedirects(true)
            .followSslRedirects(false)
            .build()
    }

    @Volatile
    private var diskCache: Cache? = null

    /** The disk cache for preview images and their metadata. */
    fun imageDiskCache(ctx: Context): Cache = diskCache ?: synchronized(this) {
        diskCache ?: Cache(File(ctx.applicationContext.cacheDir, IMAGE_DISK_CACHE_DIR), IMAGE_DISK_CACHE_BYTES)
            .also { diskCache = it }
    }

    /** The image disk cache, once [init] has run. */
    fun imageDiskCache(): Cache? = appContext?.let { imageDiskCache(it) }

    /** Decoded preview images by URL and box width, bounded by bytes. */
    private val previews = object : LruCache<String, Bitmap>(previewBudgetBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun previewBudgetBytes(): Int {
        val mb = 1024 * 1024
        return (Runtime.getRuntime().maxMemory() / 16).coerceIn(4L * mb, 16L * mb).toInt()
    }

    fun preview(key: String): Bitmap? = previews.get(key)

    fun putPreview(key: String, bitmap: Bitmap) {
        previews.put(key, bitmap)
    }

    /** Frees memory for an onTrimMemory [level]. */
    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                previews.evictAll()
                RemoteBitmaps.trim()
                Avatars.clear()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> previews.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> previews.trimToSize(previews.maxSize() / 2)
        }
    }

    /** Bytes in the app's cache folder, which Android shows as the app's cache. */
    fun diskBytes(ctx: Context): Long =
        runCatching { ctx.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)

    /**
     * Empties the image cache and WebView's caches and drops decoded images and page titles.
     * Staged files of sends still running are kept.
     */
    suspend fun clear(ctx: Context) {
        val app = ctx.applicationContext
        previews.evictAll()
        RemoteBitmaps.clear()
        com.boxlabs.hexdroid.ui.LinkTitleFetcher.clear()
        withContext(Dispatchers.IO) {
            runCatching { imageDiskCache(app).evictAll() }
            sweepStaging(app)
            if (!webViewCreated) webViewCacheDirs(app).forEach { runCatching { it.deleteRecursively() } }
        }
        if (webViewCreated) {
            withContext(Dispatchers.Main) {
                runCatching { android.webkit.WebView(app).apply { clearCache(true); destroy() } }
            }
        }
    }

    /** Startup housekeeping: stale staged files, and WebView's caches once past their limit. */
    fun sweepOnStart(ctx: Context) {
        val app = ctx.applicationContext
        sweepStaging(app)
        if (webViewCreated) return
        val dirs = webViewCacheDirs(app)
        val bytes = dirs.sumOf { d -> runCatching { d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L) }
        if (bytes > WEBVIEW_CACHE_LIMIT_BYTES && !webViewCreated) dirs.forEach { runCatching { it.deleteRecursively() } }
    }

    private fun webViewCacheDirs(ctx: Context): List<File> =
        WEBVIEW_CACHE_DIRS.map { File(ctx.cacheDir, it) }.filter { it.isDirectory }

    private fun sweepStaging(ctx: Context) {
        val before = System.currentTimeMillis() - STALE_STAGING_MS
        for (name in STAGING_DIRS) {
            File(ctx.cacheDir, name).listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < before) runCatching { f.delete() }
            }
        }
    }

    /**
     * [bytes] decoded no larger than [maxEdge] on its longest side, scaled exactly rather than by
     * a power of two. Null when undecodable.
     */
    fun decodeWithin(bytes: ByteArray, maxEdge: Int): Bitmap? {
        val (w, h) = bounds(bytes) ?: return null
        val scale = minOf(1f, maxEdge.toFloat() / maxOf(w, h))
        val outW = (w * scale).roundToInt().coerceAtLeast(1)
        val outH = (h * scale).roundToInt().coerceAtLeast(1)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions(sampleFor(w, h, outW, outH)))
            ?: return null
        return scaledTo(decoded, outW, outH)
    }

    /**
     * [bytes] decoded for a preview box [boxWidth] wide and at most [boxHeight] tall that crops to
     * fill: no wider than the box, with a tall image cut to the centre band that can show.
     * Software ARGB_8888 with premultiplied alpha, which Compose can draw. Null when undecodable.
     */
    fun decodeForBox(bytes: ByteArray, boxWidth: Int, boxHeight: Int): Bitmap? {
        val (w, h) = bounds(bytes) ?: return null
        val targetW = boxWidth.coerceIn(1, PREVIEW_MAX_EDGE)
        val scale = minOf(1f, targetW.toFloat() / w)
        val bandH = minOf(h.toFloat(), boxHeight * PREVIEW_CROP_MARGIN / scale, PREVIEW_MAX_EDGE / scale)
            .roundToInt().coerceIn(1, h)
        val outW = (w * scale).roundToInt().coerceAtLeast(1)
        val outH = (bandH * scale).roundToInt().coerceAtLeast(1)
        val opts = decodeOptions(sampleFor(w, bandH, outW, outH))

        val band = if (bandH < h) decodeBand(bytes, w, h, bandH, opts) else null
        val decoded = band
            ?: BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.let { full -> cropCentre(full, bandH.toFloat() / h) }
            ?: return null
        return scaledTo(decoded, outW, outH)
    }

    private fun bounds(bytes: ByteArray): Pair<Int, Int>? {
        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, probe)
        return if (probe.outWidth > 0 && probe.outHeight > 0) probe.outWidth to probe.outHeight else null
    }

    private fun decodeOptions(sample: Int) = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inPremultiplied = true
        inMutable = false
    }

    /** The largest power of two that keeps [srcW] x [srcH] at or above [outW] x [outH]. */
    private fun sampleFor(srcW: Int, srcH: Int, outW: Int, outH: Int): Int {
        var sample = 1
        while (srcW / (sample * 2) >= outW && srcH / (sample * 2) >= outH) sample *= 2
        return sample
    }

    /** The centre [bandH] rows of the image, decoded alone. Null where the format can't be read by region. */
    @Suppress("DEPRECATION")
    private fun decodeBand(bytes: ByteArray, w: Int, h: Int, bandH: Int, opts: BitmapFactory.Options): Bitmap? =
        runCatching {
            val decoder = BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false) ?: return null
            try {
                val top = (h - bandH) / 2
                decoder.decodeRegion(Rect(0, top, w, top + bandH), opts)
            } finally {
                decoder.recycle()
            }
        }.getOrNull()

    /** The centre [fraction] of [full]'s rows. */
    private fun cropCentre(full: Bitmap, fraction: Float): Bitmap {
        val keep = (full.height * fraction).roundToInt().coerceIn(1, full.height)
        if (keep >= full.height) return full
        return Bitmap.createBitmap(full, 0, (full.height - keep) / 2, full.width, keep).also {
            if (it !== full) full.recycle()
        }
    }

    /** [src] at [outW] x [outH], or [src] itself when already within a few pixels. */
    private fun scaledTo(src: Bitmap, outW: Int, outH: Int): Bitmap {
        if (src.width <= outW + 2 && src.height <= outH + 2) return src
        return Bitmap.createScaledBitmap(src, outW, outH, true).also {
            if (it !== src) src.recycle()
        }
    }
}

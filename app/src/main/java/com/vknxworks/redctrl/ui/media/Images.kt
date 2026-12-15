package com.vknxworks.redctrl.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.ui.theme.CtrlColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Pictures from Reddit: fetched with the app's User-Agent, kept small in memory (decoded at the size they're
 * shown) and on disk in the app's cache (at most about 120 MB, oldest out first; "Clear the picture cache" in
 * Settings empties it), like RedCtrl for Linux's images.rs.
 */
class Images(context: Context, private val userAgent: () -> String) {
    private val dir = File(context.cacheDir, "images")
    private val memory = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 6).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val fetches = Semaphore(6)
    private var writes = 0

    private fun file(url: String): File {
        val h = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).take(16).joinToString("") { "%02x".format(it) }
        return File(dir, h)
    }

    /** The picture's bytes: from the disk cache, else from the network (at most 30 MB). */
    suspend fun bytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        val f = file(url)
        if (f.exists()) {
            f.setLastModified(System.currentTimeMillis())
            return@withContext runCatching { f.readBytes() }.getOrNull()
        }
        val b = fetches.withPermit { runCatching { fetch(url) }.getOrNull() } ?: return@withContext null
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, f.name + ".tmp")
            tmp.writeBytes(b)
            tmp.renameTo(f)
            if (++writes % 40 == 0) trim()
        }
        b
    }

    private fun fetch(url: String): ByteArray? {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return null
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 12_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", userAgent())
            if (c.responseCode !in 200..299) return null
            val out = ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 30 * 1024 * 1024) return null
                }
            }
            return out.toByteArray()
        } finally {
            c.disconnect()
        }
    }

    /** The picture decoded at about [width] pixels wide (never larger than it is). */
    suspend fun bitmap(url: String, width: Int): Bitmap? {
        if (url.isEmpty()) return null
        val key = "$url#${bucket(width)}"
        memory.get(key)?.let { return it }
        val b = bytes(url) ?: return null
        val bmp = withContext(Dispatchers.Default) { decode(b, bucket(width)) } ?: return null
        memory.put(key, bmp)
        return bmp
    }

    private fun bucket(w: Int) = when {
        w <= 0 -> 1080
        w <= 160 -> 160
        w <= 360 -> 360
        w <= 720 -> 720
        w <= 1080 -> 1080
        else -> 2160
    }

    private fun decode(b: ByteArray, width: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)
        var sample = 1
        while (o.outWidth / (sample * 2) >= width) sample *= 2
        // Very tall pictures: keep them under 8192 px high too (drawing limits).
        while (o.outHeight / sample > 8192) sample *= 2
        BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private fun trim(max: Long = 120L * 1024 * 1024) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        for (f in files) {
            total += f.length()
            if (total > max) f.delete()
        }
    }

    /** Settings → "Clear the picture cache", "Forgot PIN?". */
    fun clear() {
        memory.evictAll()
        dir.listFiles()?.forEach { it.delete() }
    }
}

/**
 * A picture from [url], decoded at the width it's drawn; a plain tile while it loads (or if it can't). [onState]
 * hears whether it loaded.
 */
@Composable
fun RemoteImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    placeholder: Boolean = true,
) {
    val images = LocalContext.current.container.images
    BoxWithConstraints(modifier) {
        val px = with(LocalDensity.current) { maxWidth.toPx() }.toInt().takeIf { it > 0 } ?: 1080
        var bmp by remember(url) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(url, px) {
            if (!url.isNullOrEmpty()) bmp = images.bitmap(url, px)?.asImageBitmap()
        }
        val b = bmp
        if (b != null) {
            Image(b, null, Modifier.fillMaxSize(), contentScale = contentScale, alignment = alignment)
        } else if (placeholder) {
            Box(Modifier.fillMaxSize().background(CtrlColors.Raised))
        }
    }
}

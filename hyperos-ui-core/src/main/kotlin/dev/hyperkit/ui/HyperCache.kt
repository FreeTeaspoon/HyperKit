package dev.hyperkit.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Session-scoped in-memory cache so reopening lists renders settled content on frame 0
 * without reloading flashes or replaying entrance animations.
 */
class HyperMemoryCache {
    private val map = ConcurrentHashMap<String, Any>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(key: String): T? = map[key] as? T

    fun put(key: String, value: Any) {
        map[key] = value
    }

    fun remove(key: String) {
        map.remove(key)
    }

    fun clear() {
        map.clear()
    }
}

/**
 * Downsampled memory + persistent disk cache for remote thumbnails.
 * Uses RGB_565 inSampleSize downsampling and prepareToDraw() off the main thread so
 * scrolling lists keep 120 FPS and never re-download thumbnails across launches.
 */
object HyperImageCache {
    private val cache = LruCache<String, ImageBitmap>(64)

    private fun cacheKey(url: String, targetPx: Int) = "$targetPx|$url"

    private fun diskFile(cacheDir: File, dirName: String, url: String): File {
        val dir = File(cacheDir, dirName).apply { mkdirs() }
        val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, hash)
    }

    fun get(url: String, targetPx: Int): ImageBitmap? = cache.get(cacheKey(url, targetPx))

    fun clearMemory() {
        cache.evictAll()
    }

    suspend fun load(
        context: Context,
        url: String,
        allowedHosts: Set<String>,
        targetPx: Int = 160,
        cacheDirName: String = "hyper_img_cache",
    ): ImageBitmap? {
        val memKey = cacheKey(url, targetPx)
        cache.get(memKey)?.let { return it }
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.scheme != "https" || uri.userInfo != null) return null
        if (allowedHosts.isNotEmpty() && uri.host !in allowedHosts) return null

        val file = diskFile(context.cacheDir, cacheDirName, url)
        val bytes = withContext(Dispatchers.IO) {
            if (file.isFile && file.length() in 1L..(4L * 1024L * 1024L)) {
                runCatching { file.readBytes() }.getOrNull()
            } else {
                val downloaded = runCatching {
                    val conn = uri.toURL().openConnection() as HttpsURLConnection
                    conn.connectTimeout = 8_000
                    conn.readTimeout = 10_000
                    conn.instanceFollowRedirects = false
                    try {
                        if (conn.responseCode in 200..299) conn.inputStream.use { it.readBytes() } else null
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
                if (downloaded != null && downloaded.size in 1..(4 * 1024 * 1024)) {
                    runCatching { file.writeBytes(downloaded) }
                    downloaded
                } else {
                    null
                }
            }
        } ?: return null

        return withContext(Dispatchers.Default) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching null
                var sample = 1
                while (opts.outWidth / (sample * 2) >= targetPx && opts.outHeight / (sample * 2) >= targetPx) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return@runCatching null
                val maxSide = max(decoded.width, decoded.height)
                val finalBmp = if (maxSide > targetPx * 2) {
                    val scale = (targetPx.toFloat() * 1.5f) / maxSide.toFloat()
                    val scaled = Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).roundToInt().coerceAtLeast(1),
                        (decoded.height * scale).roundToInt().coerceAtLeast(1),
                        true,
                    )
                    if (scaled !== decoded) decoded.recycle()
                    scaled
                } else {
                    decoded
                }
                finalBmp.prepareToDraw()
                finalBmp.asImageBitmap()
            }.getOrNull()
        }?.also { cache.put(memKey, it) }
    }
}

@Composable
fun rememberHyperRemoteImage(
    url: String?,
    allowedHosts: Set<String> = emptySet(),
    targetPx: Int = 160,
    cacheDirName: String = "hyper_img_cache",
): ImageBitmap? {
    val context = LocalContext.current
    val clean = url?.trim().orEmpty()
    var bitmap by remember(clean, targetPx) {
        mutableStateOf(if (clean.isNotBlank()) HyperImageCache.get(clean, targetPx) else null)
    }
    LaunchedEffect(clean, targetPx) {
        if (clean.isNotBlank() && bitmap == null) {
            withFrameNanos { }
            bitmap = HyperImageCache.load(context, clean, allowedHosts, targetPx, cacheDirName)
        }
    }
    return bitmap
}

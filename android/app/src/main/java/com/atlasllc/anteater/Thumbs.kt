package com.atlasllc.anteater

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.util.Size
import android.widget.ImageView
import java.util.concurrent.Executors

/**
 * Small pictures for saved files, made on the phone from the file itself (a video frame,
 * or a song's cover art), so they need no internet. Cached in memory; misses are remembered
 * so a file without a picture is only tried once.
 */
object Thumbs {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val missing = HashSet<String>()
    private val pool = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    /** Shows the file's picture in [view], or hides it and calls [onNone]. */
    fun load(view: ImageView, uri: String?, onNone: () -> Unit, onShown: () -> Unit) {
        view.tag = uri
        if (uri == null || uri in missing) { view.setImageDrawable(null); onNone(); return }
        cache.get(uri)?.let { view.setImageBitmap(it); onShown(); return }
        view.setImageDrawable(null); onNone()
        val ctx = view.context.applicationContext
        pool.execute {
            val bmp = runCatching { make(ctx, Uri.parse(uri)) }.getOrNull()
            main.post {
                if (bmp == null) { missing += uri } else cache.put(uri, bmp)
                if (view.tag == uri && bmp != null) { view.setImageBitmap(bmp); onShown() }
            }
        }
    }

    fun forget(uri: String?) { if (uri != null) { cache.remove(uri); missing.remove(uri) } }

    private fun make(ctx: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { return ctx.contentResolver.loadThumbnail(uri, Size(256, 160), null) }
        }
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, uri)
            r.embeddedPicture?.let { pic ->
                val o = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeByteArray(pic, 0, pic.size, o)
            } ?: r.getFrameAtTime(2_000_000)?.let { scale(it) }
        } catch (e: Exception) { null } finally { runCatching { r.release() } }
    }

    private fun scale(b: Bitmap): Bitmap {
        val w = 256
        if (b.width <= w) return b
        val h = (b.height * w / b.width.toFloat()).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(b, w, h, true).also { if (it !== b) b.recycle() }
    }
}

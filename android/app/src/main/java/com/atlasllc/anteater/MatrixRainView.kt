package com.atlasllc.anteater

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/**
 * Falling "matrix" characters in green, with a few purple streams.
 * Draws only when a new row falls (about 16 times a second, 30 while downloading), uses a
 * 16-bit trail picture to halve its memory, and stops while hidden or when animations are off.
 */
class MatrixRainView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val glyphs = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホ0123456789ANTEATR<>#\$@*".toCharArray()
    private val textSize = 15f * resources.displayMetrics.scaledDensity
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textSize = this@MatrixRainView.textSize
    }
    private val fadePaint = Paint().apply { color = Color.argb(38, 5, 5, 5) }
    private val blitPaint = Paint().apply { alpha = 150 }

    private var trail: Bitmap? = null
    private var trailCanvas: Canvas? = null
    private var drops = FloatArray(0)
    private var purple = BooleanArray(0)
    private var lastStep = 0L
    private var fast = false
    private var motion = "full"
    private var visibleNow = true

    fun setFast(value: Boolean) { fast = value }

    /**
     * Colours of the rain. CALM is green with a few purple streams. LINK is what a pasted link
     * turns it into: purple rain with gold sparks, so the screen reacts the moment it smells a link.
     * The old trail fades out by itself, so the change blends over about a second.
     */
    enum class Mood { CALM, LINK }
    private var mood = Mood.CALM
    fun setMood(value: Mood) { if (value != mood) { mood = value; invalidate() } }

    /** "full", "calm" or "off", from Settings. */
    fun setMotion(value: String) {
        motion = value
        visibility = if (value == "off") GONE else VISIBLE
        invalidate()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visibleNow = isVisible
        if (isVisible) invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        trail?.recycle()
        trail = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565).also {
            trailCanvas = Canvas(it).apply { drawColor(Color.rgb(5, 5, 5)) }
        }
        val columns = (w / textSize).toInt() + 1
        val rows = h / textSize
        drops = FloatArray(columns) { -Random.nextFloat() * rows }
        purple = BooleanArray(columns) { Random.nextInt(7) == 0 }
    }

    override fun onDraw(canvas: Canvas) {
        if (trail == null && width > 0 && height > 0) onSizeChanged(width, height, 0, 0)
        val bmp = trail ?: return
        val c = trailCanvas ?: return
        val now = SystemClock.uptimeMillis()
        val stepMs = when { motion == "calm" -> 110L; fast -> 33L; else -> 60L }
        if (now - lastStep >= stepMs) {
            lastStep = now
            c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fadePaint)
            val rows = height / textSize
            for (i in drops.indices) {
                val y = drops[i] * textSize
                if (y > 0) {
                    textPaint.color = if (mood == Mood.LINK) when {
                        Random.nextInt(10) == 0 -> Color.rgb(255, 236, 170)
                        purple[i] -> Color.rgb(243, 215, 127)
                        else -> Color.rgb(160, 80, 255)
                    } else when {
                        Random.nextInt(12) == 0 -> Color.rgb(210, 255, 225)
                        purple[i] -> Color.rgb(138, 43, 226)
                        else -> Color.rgb(43, 255, 106)
                    }
                    c.drawText(glyphs[Random.nextInt(glyphs.size)].toString(), i * textSize, y, textPaint)
                }
                drops[i] += 1f
                if (drops[i] > rows && Random.nextFloat() > 0.975f) {
                    drops[i] = 0f
                    purple[i] = Random.nextInt(7) == 0
                }
            }
        }
        canvas.drawBitmap(bmp, 0f, 0f, blitPaint)
        if (visibleNow && motion != "off") postInvalidateDelayed((stepMs - (SystemClock.uptimeMillis() - lastStep)).coerceIn(8L, stepMs))
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        trail?.recycle(); trail = null; trailCanvas = null
    }
}

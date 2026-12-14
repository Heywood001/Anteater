package com.atlasllc.anteater

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * The anteater's "hole": layered patterned rings that turn in opposite
 * directions. They spin slowly while idle and fast while a video downloads.
 */
class RingsView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val green = Color.rgb(43, 255, 106)
    private val greenDim = Color.rgb(19, 138, 58)
    private val purple = Color.rgb(138, 43, 226)
    private val deepPurple = Color.rgb(59, 15, 92)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = green }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pitPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pennant = Path()
    private val notch = Path()

    private var outerAngle = 0f
    private var middleAngle = 0f
    private var innerAngle = 0f
    private var speed = 1f
    private var targetSpeed = 1f
    private var lastFrame = 0L

    fun setFast(fast: Boolean) {
        targetSpeed = if (fast) 7f else 1f
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val cx = w / 2f; val cy = h / 2f; val r = min(w, h) / 2f
        bandPaint.strokeWidth = r * 0.13f
        bandPaint.shader = SweepGradient(cx, cy,
            intArrayOf(purple, deepPurple, purple, deepPurple, purple), null)
        dashPaint.strokeWidth = r * 0.025f
        dashPaint.pathEffect = DashPathEffect(floatArrayOf(r * 0.06f, r * 0.04f), 0f)
        pitPaint.shader = RadialGradient(cx, cy, r * 0.56f,
            intArrayOf(Color.BLACK, Color.rgb(26, 6, 48), deepPurple), floatArrayOf(0f, 0.75f, 1f),
            Shader.TileMode.CLAMP)

        // One outward-pointing flag on the outer ring.
        val half = r * 0.055f
        pennant.reset()
        pennant.moveTo(cx - half, cy - r * 0.86f)
        pennant.lineTo(cx + half, cy - r * 0.86f)
        pennant.lineTo(cx, cy - r * 0.99f)
        pennant.close()

        // One inward-pointing notch on the middle band.
        val n = r * 0.035f
        notch.reset()
        notch.moveTo(cx - n, cy - r * 0.745f)
        notch.lineTo(cx + n, cy - r * 0.745f)
        notch.lineTo(cx, cy - r * 0.675f)
        notch.close()
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1000f).coerceAtMost(0.05f)
        lastFrame = now
        speed += (targetSpeed - speed) * min(1f, dt * 2.5f)
        outerAngle = (outerAngle + 14f * speed * dt) % 360f
        middleAngle = (middleAngle - 20f * speed * dt) % 360f
        innerAngle = (innerAngle + 32f * speed * dt) % 360f

        val cx = width / 2f; val cy = height / 2f; val r = min(width, height) / 2f

        // Outer ring of flags, turning clockwise.
        canvas.save()
        canvas.rotate(outerAngle, cx, cy)
        val flags = 40
        for (i in 0 until flags) {
            fill.color = when (i % 3) { 0 -> green; 1 -> purple; else -> greenDim }
            canvas.drawPath(pennant, fill)
            if (i % 2 == 0) {
                fill.color = purple
                canvas.drawCircle(cx, cy - r * 0.81f, r * 0.012f, fill)
            }
            canvas.rotate(360f / flags, cx, cy)
        }
        canvas.restore()

        // Thin rim between the rings.
        linePaint.strokeWidth = r * 0.012f
        linePaint.color = greenDim
        canvas.drawCircle(cx, cy, r * 0.785f, linePaint)

        // Purple band with notches, turning the other way.
        canvas.save()
        canvas.rotate(middleAngle, cx, cy)
        canvas.drawCircle(cx, cy, r * 0.71f, bandPaint)
        val notches = 26
        fill.color = Color.argb(230, 210, 255, 225)
        for (i in 0 until notches) {
            canvas.drawPath(notch, fill)
            canvas.rotate(360f / notches, cx, cy)
        }
        canvas.restore()

        // The pit itself.
        canvas.drawCircle(cx, cy, r * 0.62f, pitPaint)

        // Dashed green ring inside, turning fastest.
        canvas.save()
        canvas.rotate(innerAngle, cx, cy)
        canvas.drawCircle(cx, cy, r * 0.6f, dashPaint)
        canvas.restore()

        linePaint.strokeWidth = r * 0.008f
        linePaint.color = purple
        canvas.drawCircle(cx, cy, r * 0.565f, linePaint)

        postInvalidateOnAnimation()
    }
}

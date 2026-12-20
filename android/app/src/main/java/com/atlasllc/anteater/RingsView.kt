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
 * The anteater's "hole": layered patterned rings that turn in opposite directions.
 * Idle: slow. A link pasted: a soft green pulse. Downloading: fast, with a progress arc.
 * Redraws at most 30 times a second (60 while downloading), never while hidden,
 * and not at all when animations are off in Settings.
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

    enum class Mode { IDLE, DETECTED, DOWNLOADING }

    private var mode = Mode.IDLE
    private var motion = "full"
    private var progress = -1f
    private var pulse = 0f
    private var visibleNow = true
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = green }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun setMode(m: Mode, progressPercent: Float = -1f) {
        mode = m
        progress = progressPercent
        targetSpeed = when (m) { Mode.IDLE -> 1f; Mode.DETECTED -> 2.2f; Mode.DOWNLOADING -> 7f }
        if (motion == "off") invalidate()
    }

    /** "full", "calm" or "off", from Settings. */
    fun setMotion(value: String) {
        motion = value
        invalidate()
    }

    fun setFast(fast: Boolean) = setMode(if (fast) Mode.DOWNLOADING else Mode.IDLE)

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visibleNow = isVisible
        if (isVisible) { lastFrame = 0L; invalidate() }
    }

    private fun scheduleNext() {
        if (!visibleNow || motion == "off") return
        when {
            motion == "calm" -> postInvalidateDelayed(66)
            mode == Mode.DOWNLOADING -> postInvalidateOnAnimation()
            else -> postInvalidateDelayed(33)
        }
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
        val dt = if (lastFrame == 0L || motion == "off") 0f else ((now - lastFrame) / 1000f).coerceAtMost(0.08f)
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

        // A link was spotted: a soft green breath around the pit.
        if (mode == Mode.DETECTED && motion != "off") {
            pulse = (pulse + dt * 1.6f) % 1f
            val a = (1f - pulse)
            glowPaint.strokeWidth = r * 0.03f
            glowPaint.color = Color.argb((120 * a).toInt(), 43, 255, 106)
            canvas.drawCircle(cx, cy, r * (0.6f + 0.25f * pulse), glowPaint)
        }

        // Downloading: a bright arc shows how far along it is.
        if (mode == Mode.DOWNLOADING && progress >= 0f) {
            arcPaint.strokeWidth = r * 0.035f
            val rr = r * 0.5f
            canvas.drawArc(cx - rr, cy - rr, cx + rr, cy + rr, -90f, 3.6f * progress.coerceIn(0f, 100f), false, arcPaint)
        }

        scheduleNext()
    }
}

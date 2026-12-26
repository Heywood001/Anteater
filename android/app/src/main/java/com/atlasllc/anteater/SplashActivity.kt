package com.atlasllc.anteater

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.SweepGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Opening: a black hole opens in the middle of the screen and pulls everything on it in,
 * spinning, until the screen is gone. The hole collapses in a flash, and ATLAS CAPITAL LLC
 * appears with "Welcome to the Future". The full opening plays once a day; later opens the
 * same day are about three times faster. Tap anywhere to skip.
 */
class SplashActivity : AppCompatActivity() {

    private var done = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("anteater", MODE_PRIVATE)
        val today = System.currentTimeMillis() / (24L * 60 * 60 * 1000)
        val quick = prefs.getLong("splash_day", -1L) == today
        prefs.edit().putLong("splash_day", today).apply()
        val view = SplashView(this, if (quick) 3f else 1f) { openApp() }
        view.setOnClickListener { openApp() }
        setContentView(view)
    }

    private fun openApp() {
        if (done) return
        done = true
        startActivity(Intent(this, MainActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}

class SplashView(context: Context, speed: Float, private val onFinished: () -> Unit) : View(context) {

    companion object {
        const val TOTAL = 3600f
        // Timeline, in milliseconds at full speed.
        const val HOLE_IN = 250f      // the hole starts to open
        const val PULL = 450f         // the screen starts to fall in
        const val PULL_LEN = 1500f
        const val COLLAPSE = 2050f    // the hole closes in a flash
        const val WORDS = 2350f       // ATLAS CAPITAL LLC
        const val WELCOME = 2850f     // Welcome to the Future
    }

    private var t = 0f
    private val green = 0xFF2BFF6A.toInt()
    private val purple = 0xFF8A2BE2.toInt()
    private val gold = 0xFFF3D77F.toInt()
    private val glyphs = "アイウエオカキクケコサシスセソ0123456789ANTEATR<>#*".toCharArray()

    /** Bits of "the screen": glyphs laid out in rows, like the app's rain. */
    private class Bit(val x: Float, val y: Float, val ch: Char, val color: Int, val size: Float)
    private var bits: List<Bit> = emptyList()
    private var cx = 0f; private var cy = 0f; private var u = 1f; private var maxR = 1f

    private val bitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val disk = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val flash = Paint(Paint.ANTI_ALIAS_FLAG)
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = green
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.12f
    }
    private val welcome = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.08f
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF138A3A.toInt()
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.15f
    }
    private val welcomeText = "Welcome to the Future"

    private val anim = ValueAnimator.ofFloat(0f, TOTAL).apply {
        duration = (TOTAL / speed).toLong()
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) { onFinished() }
        })
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        cx = w / 2f; cy = h / 2f
        u = min(w, h) / 100f
        maxR = hypot(cx, cy)
        val step = 6.5f * u
        val rnd = Random(7)
        val list = ArrayList<Bit>()
        var y = step
        while (y < h) {
            var x = step / 2
            while (x < w) {
                if (rnd.nextFloat() < 0.55f) {
                    val c = when (rnd.nextInt(9)) { 0 -> purple; 1 -> gold; else -> green }
                    list += Bit(x, y, glyphs[rnd.nextInt(glyphs.size)], c, (3.2f + rnd.nextFloat() * 1.6f) * u)
                }
                x += step
            }
            y += step
        }
        bits = list
    }

    private fun stage(start: Float, len: Float) = ((t - start) / len).coerceIn(0f, 1f)
    private fun easeOut(x: Float) = 1f - (1f - x).pow(3)
    private fun easeIn(x: Float) = x * x * x

    /** Size of the event horizon: opens, holds while it feeds, then collapses to nothing. */
    private fun holeRadius(): Float {
        val open = easeOut(stage(HOLE_IN, 700f))
        val close = easeIn(stage(COLLAPSE, 280f))
        return 13f * u * open * (1f - close)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF050505.toInt())
        val rh = holeRadius()
        drawScreenFallingIn(canvas, rh)
        if (t < COLLAPSE + 300f) drawHole(canvas, rh)
        drawFlash(canvas)
        drawWords(canvas)
    }

    /** Every glyph spirals into the hole; the ones nearest the middle go first. */
    private fun drawScreenFallingIn(canvas: Canvas, rh: Float) {
        if (t > COLLAPSE + 100f) return
        // The screen's edge shrinks and twists in with everything else.
        val edge = easeIn(stage(PULL, PULL_LEN))
        if (edge < 1f) {
            canvas.save()
            canvas.rotate(edge * 160f, cx, cy)
            val sc = 1f - edge
            canvas.scale(sc, sc, cx, cy)
            framePaint.strokeWidth = 0.6f * u
            framePaint.color = green
            framePaint.alpha = (110 * (1f - edge)).toInt()
            canvas.drawRoundRect(2 * u, 2 * u, width - 2 * u, height - 2 * u, 5 * u, 5 * u, framePaint)
            canvas.restore()
        }
        for (b in bits) {
            val dx = b.x - cx; val dy = b.y - cy
            val r0 = hypot(dx, dy)
            val a0 = atan2(dy, dx)
            val delay = (r0 / maxR) * 650f
            val p = easeIn(((t - PULL - delay) / (PULL_LEN - 400f)).coerceIn(0f, 1f))
            val r = rh * 0.9f + (r0 - rh * 0.9f).coerceAtLeast(0f) * (1f - p)
            if (p >= 1f || r <= rh * 0.95f && p > 0.6f) continue
            // Spin faster the closer it gets, like water down a drain.
            val a = a0 + p * p * (2.6f + 140f * u / (r + 12f * u))
            val x = cx + r * cos(a)
            val y = cy + r * sin(a)
            bitPaint.color = b.color
            bitPaint.alpha = (230 * (1f - p * p)).toInt().coerceIn(0, 255)
            bitPaint.textSize = b.size * (1f - 0.6f * p)
            canvas.drawText(b.ch.toString(), x, y, bitPaint)
        }
    }

    /** Glowing, turning disk around a perfectly black middle. */
    private fun drawHole(canvas: Canvas, rh: Float) {
        if (rh <= 0.2f * u && t > COLLAPSE) return
        val open = easeOut(stage(HOLE_IN, 700f))
        if (open <= 0f) return
        val spin = t * 0.25f
        // halo
        val haloR = rh * 3.2f + 2 * u
        glow.shader = RadialGradient(cx, cy, haloR,
            intArrayOf(Color.argb((150 * open).toInt(), 138, 43, 226), Color.argb((60 * open).toInt(), 43, 255, 106), Color.TRANSPARENT),
            floatArrayOf(0.25f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, haloR, glow)
        // accretion disk: flattened rings that turn
        canvas.save()
        canvas.rotate(-18f, cx, cy)
        canvas.scale(1f, 0.38f, cx, cy)
        for (i in 0 until 4) {
            val rad = rh * (1.35f + i * 0.42f)
            disk.strokeWidth = (2.2f - i * 0.35f) * u
            disk.shader = SweepGradient(cx, cy, intArrayOf(green, purple, gold, green), null)
            disk.alpha = (220 * open * (1f - i * 0.18f)).toInt()
            val dir = if (i % 2 == 0) 1f else -1.4f
            canvas.save()
            canvas.rotate(spin * dir * (1f + i * 0.3f), cx, cy)
            canvas.drawArc(cx - rad, cy - rad, cx + rad, cy + rad, 0f, 300f, false, disk)
            canvas.restore()
        }
        canvas.restore()
        // photon ring and the hole itself
        disk.shader = null
        disk.color = gold
        disk.alpha = (200 * open).toInt()
        disk.strokeWidth = 0.7f * u
        canvas.drawCircle(cx, cy, rh * 1.08f, disk)
        canvas.drawCircle(cx, cy, rh, hole)
    }

    /** The hole closes with a white flash and a ring that runs out to the edges. */
    private fun drawFlash(canvas: Canvas) {
        val f = stage(COLLAPSE + 200f, 600f)
        if (f <= 0f || f >= 1f) return
        val r = easeOut(f) * maxR * 1.1f
        flash.shader = RadialGradient(cx, cy, max(r, 1f),
            intArrayOf(Color.argb((255 * (1f - f)).toInt(), 255, 255, 255), Color.argb((120 * (1f - f)).toInt(), 43, 255, 106), Color.TRANSPARENT),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, max(r, 1f), flash)
        framePaint.color = gold
        framePaint.alpha = (200 * (1f - f)).toInt()
        framePaint.strokeWidth = 0.8f * u
        canvas.drawCircle(cx, cy, r * 0.8f, framePaint)
    }

    private fun drawWords(canvas: Canvas) {
        val a = easeOut(stage(WORDS, 600f))
        if (a > 0f) {
            title.textSize = 7.4f * u * (0.85f + 0.15f * a)
            title.alpha = (255 * a).toInt()
            title.setShadowLayer(3f * u * a, 0f, 0f, green)
            canvas.drawText("ATLAS CAPITAL LLC", cx, cy - 2 * u, title)
        }
        val l = stage(WELCOME, 650f)
        if (l > 0f) {
            welcome.textSize = 4.6f * u
            val chars = (welcomeText.length * l).toInt().coerceAtMost(welcomeText.length)
            val cursor = if (chars < welcomeText.length && sin(t / 70f) > 0) "_" else ""
            canvas.drawText(welcomeText.take(chars) + cursor, cx, cy + 9 * u, welcome)
        }
        val f = easeOut(stage(WELCOME + 200f, 500f))
        if (f > 0f) {
            small.textSize = 2.8f * u
            small.alpha = (200 * f).toInt()
            canvas.drawText("Anteater is a product of ATLAS CAPITAL LLC", cx, height - 8 * u, small)
        }
    }
}

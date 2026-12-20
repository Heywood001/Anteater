package com.atlasllc.anteater

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.min
import kotlin.math.sin

/**
 * Opening, in the same spirit as Tulia's: ATLAS, then ANTEATER glowing out of the dark,
 * then the tagline. The full opening plays once a day; later opens the same day are
 * about three times faster. Tap anywhere to skip.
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

    companion object { const val TOTAL = 2600f }

    private var t = 0f
    private val green = 0xFF2BFF6A.toInt()
    private val purple = 0xFF8A2BE2.toInt()
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val atlas = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF138A3A.toInt()
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.6f
    }
    private val name = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = green
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.08f
    }
    private val tag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = purple
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val line = Quips.jokes.random()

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

    private fun stage(start: Float, len: Float) = ((t - start) / len).coerceIn(0f, 1f)
    private fun ease(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2; val cy = h / 2
        val u = min(w, h) / 100f
        canvas.drawColor(0xFF050505.toInt())

        // purple glow that swells behind the name
        val g = ease(stage(300f, 1200f))
        if (g > 0f) {
            glow.shader = RadialGradient(cx, cy, 60 * u * (0.6f + 0.4f * g),
                intArrayOf((0x66 * g).toInt() shl 24 or 0x8A2BE2, 0x00000000), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, 60 * u, glow)
        }

        // three rings turning in opposite directions, like the feeding bar
        val r = ease(stage(500f, 900f))
        if (r > 0f) {
            for (i in 0 until 3) {
                ring.strokeWidth = (1.2f + i * 0.4f) * u
                ring.color = if (i == 1) purple else green
                ring.alpha = (140 * r).toInt()
                val rad = (26 + i * 7) * u
                val dir = if (i % 2 == 0) 1 else -1
                val start = dir * t * (0.12f + i * 0.05f)
                canvas.drawArc(cx - rad, cy - rad, cx + rad, cy + rad, start, 250f * r, false, ring)
            }
        }

        // ATLAS
        val a = ease(stage(0f, 600f))
        atlas.textSize = 4.2f * u
        atlas.alpha = (255 * a).toInt()
        canvas.drawText("ATLAS", cx, cy - 40 * u + (1 - a) * 4 * u, atlas)

        // ANTEATER
        val n = ease(stage(450f, 700f))
        name.textSize = 11f * u
        name.alpha = (255 * n).toInt()
        name.setShadowLayer(3f * u * n, 0f, 0f, green)
        canvas.drawText("ANTEATER", cx, cy + 4 * u + (1 - n) * 6 * u, name)

        // Disclaimer at the bottom.
        atlas.textSize = 2.8f * u
        val f = ease(stage(800f, 600f))
        atlas.alpha = (200 * f).toInt()
        val ls = atlas.letterSpacing
        atlas.letterSpacing = 0.15f
        canvas.drawText("Anteater is a product of ATLAS CAPITAL LLC", cx, h - 8 * u, atlas)
        atlas.letterSpacing = ls

        // tagline, with a little flicker like a terminal
        val l = stage(1200f, 500f)
        if (l > 0f) {
            tag.textSize = 4.4f * u
            val chars = (line.length * l).toInt().coerceAtMost(line.length)
            val cursor = if (sin(t / 90f) > 0) "_" else " "
            canvas.drawText(line.take(chars) + if (chars < line.length) cursor else "", cx, cy + 46 * u, tag)
        }
    }
}

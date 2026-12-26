package com.atlasllc.anteater

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * Terms and conditions, opened from the line above the dock. Written for people, not lawyers:
 * what Anteater is, why copyright matters, and what you agree to by using it. Works offline.
 */
class TermsActivity : AppCompatActivity() {

    /** Each section: a heading and its paragraphs. Kept in code so the page works with no internet. */
    private val sections = listOf(
        "What you agree to" to listOf(
            "Anteater is a tool by ATLAS CAPITAL LLC that saves videos and music from links you give it. By using the app, you agree to these terms.",
        ),
        "Copyright, in plain words" to listOf(
            "Films, songs, shows and clips belong to the people who made them. In Kenya, the Copyright Act protects their work, and most countries have similar laws.",
            "Saving a copy of someone's work without their permission can break copyright law, even if the video is free to watch online.",
        ),
        "What you may download" to listOf(
            "• Your own videos and music.",
            "• Work whose owner has said you may save it.",
            "• Work that is free to share, such as Creative Commons and public domain films and songs.",
            "Don't use Anteater to copy, sell or share work you have no right to. That responsibility is yours.",
        ),
        "What Anteater does and doesn't do" to listOf(
            "• Anteater only works on links you paste or share. It doesn't search for, list or suggest videos.",
            "• Files go straight from the website to your phone. Anteater doesn't store, host or upload them.",
            "• Anteater doesn't get around DRM or other copy protection, and never will.",
            "• Some websites don't allow downloads in their own rules. Following those rules is up to you.",
        ),
        "Support Heywood" to listOf(
            "Anteater is free, with no ads. Buying Heywood a soda is a voluntary gift that helps keep it going. It doesn't buy any content or extra rights.",
        ),
        "Takedowns and contact" to listOf(
            "We respect creators. If you think Anteater is being used against your rights, or you have a question, email stevenheywood44@gmail.com. We reply to notices within 48 hours.",
        ),
        "No guarantees" to listOf(
            "Anteater is provided as it is. Sites change, links break and downloads sometimes fail. These terms are governed by the laws of Kenya, and we may update them; the newest version is always in the app.",
        ),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        val green = ContextCompat.getColor(this, R.color.matrix_green)
        val soft = ContextCompat.getColor(this, R.color.text_soft)
        val muted = ContextCompat.getColor(this, R.color.text_muted)
        val gold = ContextCompat.getColor(this, R.color.gold)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(22), px(18), px(22), px(28))
        }
        col.addView(TextView(this).apply {
            text = "← Back"
            textSize = 15f; setTextColor(green); typeface = Typeface.DEFAULT_BOLD
            setPadding(0, px(8), px(16), px(8))
            minHeight = px(44); gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { finish() }
        })
        col.addView(TextView(this).apply {
            text = "Terms and conditions"
            textSize = 24f; setTextColor(green); typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(12f, 0f, 0f, green)
            setPadding(0, px(10), 0, px(4))
        })
        col.addView(TextView(this).apply {
            text = "Last updated 27 December 2026"
            textSize = 12f; setTextColor(muted)
        })
        sections.forEach { (heading, paras) ->
            col.addView(TextView(this).apply {
                text = heading
                textSize = 17f; setTextColor(gold); typeface = Typeface.DEFAULT_BOLD
                setPadding(0, px(22), 0, px(6))
            })
            paras.forEach { p ->
                col.addView(TextView(this).apply {
                    text = p
                    textSize = 15f; setTextColor(soft); setLineSpacing(px(3).toFloat(), 1f)
                    setPadding(0, px(4), 0, px(4))
                    setTextIsSelectable(true)
                })
            }
        }
        col.addView(View(this).apply {
            setBackgroundColor(0x332BFF6A)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(1)).apply { topMargin = px(28) }
        })
        col.addView(TextView(this).apply {
            text = getString(R.string.terms_signoff)
            textSize = 13f; setTextColor(green); typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding(0, px(16), 0, 0)
        })
        setContentView(ScrollView(this).apply {
            setBackgroundColor(ContextCompat.getColor(this@TermsActivity, R.color.void_black))
            isFillViewport = true
            addView(col)
        })
    }
}

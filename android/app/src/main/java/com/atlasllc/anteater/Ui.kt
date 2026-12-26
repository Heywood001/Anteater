package com.atlasllc.anteater

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

/** Small press bounce, the same feel as Tulia's buttons. */
fun View.bounce() {
    animate().scaleX(0.93f).scaleY(0.93f).setDuration(80).withEndAction {
        animate().scaleX(1f).scaleY(1f).setDuration(120).start()
    }.start()
}

/** Sets a click that bounces first. */
fun View.onTap(action: () -> Unit) = setOnClickListener { bounce(); action() }

/** Lays children out left to right and wraps them onto the next line (chips). From Tulia. */
class FlowLayout @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : ViewGroup(ctx, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            measureChild(c, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), heightMeasureSpec)
            val lp = c.layoutParams as? MarginLayoutParams
            val cw = c.measuredWidth + (lp?.marginEnd ?: 0)
            val ch = c.measuredHeight + (lp?.bottomMargin ?: 0)
            if (x > 0 && x + cw > maxW) { x = 0; y += rowH; rowH = 0 }
            x += cw
            rowH = maxOf(rowH, ch)
        }
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), y + rowH + paddingTop + paddingBottom)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l - paddingLeft - paddingRight
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            val lp = c.layoutParams as? MarginLayoutParams
            val cw = c.measuredWidth + (lp?.marginEnd ?: 0)
            val ch = c.measuredHeight + (lp?.bottomMargin ?: 0)
            if (x > 0 && x + cw > maxW) { x = 0; y += rowH; rowH = 0 }
            c.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + c.measuredWidth, paddingTop + y + c.measuredHeight)
            x += cw
            rowH = maxOf(rowH, ch)
        }
    }

    override fun generateLayoutParams(attrs: AttributeSet?) = MarginLayoutParams(context, attrs)
    override fun generateDefaultLayoutParams() = MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
    override fun generateLayoutParams(p: LayoutParams?) = MarginLayoutParams(p)
    override fun checkLayoutParams(p: LayoutParams?) = p is MarginLayoutParams
}

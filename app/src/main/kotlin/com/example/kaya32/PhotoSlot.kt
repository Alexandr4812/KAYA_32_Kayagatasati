package com.example.kaya32

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View

/**
 * Слот под фото части тела: только две буквы пали на мягком свечении.
 * Полосу, идущую сверху вниз, рисует SweepOverlay поверх этого слота.
 */
class PhotoSlotView(ctx: Context, part: BodyPart, private val accent: Int) : View(ctx) {

    private val code = part.code
    private val halo = Paint()
    private val ghost = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = ctx.sp(118f)
        textAlign = Paint.Align.CENTER
        color = alpha(accent, 0.22f)
        setShadowLayer(ctx.dp(20f), 0f, 0f, alpha(accent, 0.35f))
    }

    init {
        contentDescription = part.pali
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = context.dp(160f).toInt()
        setMeasuredDimension(resolveSize(s, widthMeasureSpec), resolveSize(s, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        halo.shader = RadialGradient(
            w / 2f, h / 2f, minOf(w, h) * 0.62f,
            intArrayOf(alpha(accent, 0.10f), alpha(accent, 0.03f), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas) {
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), halo)
        val fm = ghost.fontMetrics
        c.drawText(code, width / 2f, height / 2f - (fm.ascent + fm.descent) / 2f, ghost)
    }
}
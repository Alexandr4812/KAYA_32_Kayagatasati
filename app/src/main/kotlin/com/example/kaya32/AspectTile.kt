package com.example.kaya32

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** Плашка дополнительного аспекта: код стихии и её алхимический глиф вместо номера. */
class AspectTileView(
    ctx: Context,
    val aspect: Kaya32Data.ElementAspect,
    private val accent: Int,
    title: String
) : Pressable(ctx) {

    private val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = ctx.sp(15f)
        textAlign = Paint.Align.CENTER
        color = accent
    }
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val tri = Path()

    init { contentDescription = "${aspect.pali}, $title" }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        path.set(chamfer(w.toFloat(), h.toFloat(), context.dp(6f)))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = context.dp(48f).toInt()
        setMeasuredDimension(resolveSize(s, widthMeasureSpec), resolveSize(s, heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        scaleCanvas(c)
        platePaint.style = Paint.Style.FILL
        platePaint.color = alpha(accent, 0.10f)
        c.drawPath(path, platePaint)
        platePaint.style = Paint.Style.STROKE
        platePaint.strokeWidth = context.dp(5f)
        platePaint.color = alpha(accent, if (down) 0.34f else 0.12f)
        c.drawPath(path, platePaint)
        platePaint.strokeWidth = context.dp(1f)
        platePaint.color = alpha(accent, if (down) 1f else 0.62f)
        c.drawPath(path, platePaint)

        val fm = codePaint.fontMetrics
        c.drawText(aspect.code, width / 2f, height / 2f - (fm.ascent + fm.descent) / 2f, codePaint)

        val s = context.dp(11f)
        val cx = width - context.dp(9f)
        val cy = context.dp(9f)
        tri.reset()
        tri.moveTo(cx, cy - s * 0.42f)
        tri.lineTo(cx - s * 0.46f, cy + s * 0.34f)
        tri.lineTo(cx + s * 0.46f, cy + s * 0.34f)
        tri.close()
        glyphPaint.color = alpha(accent, 0.85f)
        glyphPaint.strokeWidth = s * 0.09f
        c.drawPath(tri, glyphPaint)
        if (aspect.dhatu == Dhatu.VAYO) {
            val y = cy - s * 0.06f
            c.drawLine(cx - s * 0.30f, y, cx + s * 0.30f, y, glyphPaint)
        }
    }
}
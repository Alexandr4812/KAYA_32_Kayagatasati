package com.example.kaya32

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/**
 * Кнопка масштаба текста: лупа с плюсом или минусом.
 * Размер и поля совпадают с компактными чипами выбора языка,
 * поэтому оба ряда выглядят как одна линейка плашек.
 */
class ZoomButton(
    ctx: Context,
    private val minus: Boolean,
    private val active: Boolean,
    private val accent: Int,
    private val onTap: () -> Unit
) : Pressable(ctx) {

    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    /* Тот же кегль и те же поля, что у NeonButton(compact = true, fontSp = 9.5f). */
    private val metric = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = ctx.sp(9.5f) * L10n.scale
        letterSpacing = 0.08f
    }
    private val hPad = ctx.dp(10f)
    private val vPad = ctx.dp(5f)

    init {
        contentDescription = L10n.s("text_size") + if (minus) " −" else " +"
        setOnClickListener { onTap() }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        path.set(chamfer(w.toFloat(), h.toFloat(), context.dp(8f)))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val fm = metric.fontMetrics
        val wantW = Math.ceil((metric.measureText("RU") + 2 * hPad).toDouble()).toInt()
        val wantH = Math.ceil((fm.bottom - fm.top + 2 * vPad).toDouble()).toInt()
        setMeasuredDimension(resolveSize(wantW, widthMeasureSpec), resolveSize(wantH, heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        scaleCanvas(c)
        val col = if (active) accent else alpha(Cyber.DIM, 0.35f)

        platePaint.style = Paint.Style.FILL
        platePaint.color = if (active) alpha(accent, 0.15f) else Cyber.PLATE_DARK
        c.drawPath(path, platePaint)
        platePaint.style = Paint.Style.STROKE
        platePaint.strokeWidth = context.dp(5f)
        platePaint.color = alpha(col, if (down) 0.32f else 0.10f)
        c.drawPath(path, platePaint)
        platePaint.strokeWidth = context.dp(1f)
        platePaint.color = alpha(col, if (down) 1f else 0.75f)
        c.drawPath(path, platePaint)

        val m = minOf(width, height).toFloat()
        val r = m * 0.27f
        val cx = width * 0.42f
        val cy = height * 0.42f
        val sw = m * 0.085f

        iconPaint.color = alpha(col, 0.22f)
        iconPaint.strokeWidth = sw * 2.6f
        c.drawCircle(cx, cy, r, iconPaint)
        iconPaint.color = col
        iconPaint.strokeWidth = sw
        c.drawCircle(cx, cy, r, iconPaint)

        iconPaint.strokeWidth = sw * 1.15f
        c.drawLine(cx + r * 0.72f, cy + r * 0.72f, cx + r * 1.62f, cy + r * 1.62f, iconPaint)

        val bar = r * 0.55f
        iconPaint.strokeWidth = sw
        c.drawLine(cx - bar, cy, cx + bar, cy, iconPaint)
        if (!minus) c.drawLine(cx, cy - bar, cx, cy + bar, iconPaint)
    }
}
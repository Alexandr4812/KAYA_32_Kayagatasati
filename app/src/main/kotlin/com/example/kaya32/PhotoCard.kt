package com.example.kaya32

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView

/**
 * Окно изображения части тела — вертикальное, 3:4 (высота больше ширины),
 * с ограничением по высоте экрана, чтобы карточка не вытесняла текст.
 * Фото показывается целиком (FIT_CENTER); переключатель сверху меняет
 * режим на заполнение кадра и запоминается для всех частей.
 */
class PhotoCard(ctx: Context, private val accent: Int) : FrameLayout(ctx) {

    private val prefs = ctx.getSharedPreferences("kaya32", Context.MODE_PRIVATE)
    private var fit = prefs.getBoolean("photo_fit", true)

    private val path = Path()
    private val halo = Paint()
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ctx.dp(1f)
        color = alpha(accent, 0.8f)
    }

    private var image: ImageView? = null
    private var modeBtn: NeonButton? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val wanted = w * 4f / 3f
        val cap = resources.displayMetrics.heightPixels * 0.62f
        val h = minOf(wanted, cap).toInt()
        setMeasuredDimension(w, h)
        measureChildren(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        path.set(chamfer(w.toFloat(), h.toFloat(), context.dp(14f)))
        halo.shader = RadialGradient(
            w / 2f, h / 2f, maxOf(w, h) * 0.7f,
            intArrayOf(alpha(accent, 0.07f), alpha(accent, 0.02f), Color.TRANSPARENT),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun dispatchDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.clipPath(path)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), halo)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
        canvas.drawPath(path, borderPaint)
    }

    /** Ставит фото целиком и добавляет переключатель режима кадрирования. */
    fun setImage(bmp: Bitmap, desc: String) {
        val iv = ImageView(context)
        iv.contentDescription = desc
        iv.setImageBitmap(bmp)
        iv.scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        image = iv
        addView(iv, LayoutParams(MATCH, MATCH))

        val btn = NeonButton(context)
        modeBtn = btn
        refreshMode()
        addView(btn, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = context.dp(12f).toInt()
        })
    }

    private fun refreshMode() {
        image?.scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        val label = when (L10n.lang) {
            "en" -> if (fit) "⤢ FULL FRAME" else "⤡ FILL"
            "si" -> if (fit) "⤢ සම්පූර්ණ රූපය" else "⤡ පුරවන්න"
            else -> if (fit) "⤢ ВЕСЬ КАДР" else "⤡ ЗАПОЛНИТЬ"
        }
        modeBtn?.configure(label, if (fit) Cyber.MINT else Cyber.CYAN,
            filled = fit, compact = true, fontSp = 8.5f) {
            fit = !fit
            prefs.edit().putBoolean("photo_fit", fit).apply()
            refreshMode()
        }
    }
}
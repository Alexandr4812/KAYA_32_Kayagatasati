package com.example.kaya32

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/* ── Палитра «Бегущего по лезвию»: янтарь = земля (20), циан = вода (12) ── */

object Cyber {
    val BG_TOP     = 0xFF0A1424.toInt()
    val BG_MID     = 0xFF060A14.toInt()
    val BG_BOTTOM  = 0xFF03040A.toInt()
    val PANEL      = 0xCC0A1322.toInt()
    val PLATE_DARK = 0xB30A1120.toInt()
    val AMBER      = 0xFFFFA028.toInt()
    val CYAN       = 0xFF23D7FF.toInt()
    val MAGENTA    = 0xFFFF2E7E.toInt()
    val VIOLET     = 0xFFB48BFF.toInt()
    val MINT       = 0xFF46FFA6.toInt()
    val RED        = 0xFFFF4757.toInt()
    val FIRE       = 0xFFFF5A36.toInt()
    val AIR        = 0xFF7CF5D4.toInt()
    val BODY       = 0xFFD9E4F0.toInt()
    val WARM_WHITE = 0xFFFFE9C9.toInt()
    val DIM        = 0xFF6E87A0.toInt()
    val DIM_AMBER  = 0xFFB98A55.toInt()
    val DIM_CYAN   = 0xFF4E7F97.toInt()
}

fun alpha(color: Int, a: Float): Int =
    (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

val Dhatu.color: Int
    get() = when (this) {
        Dhatu.PATHAVI -> Cyber.AMBER
        Dhatu.APO     -> Cyber.CYAN
        Dhatu.TEJO    -> Cyber.FIRE
        Dhatu.VAYO    -> Cyber.AIR
    }

val Samutthana.color: Int
    get() = when (this) {
        Samutthana.KAMMA -> Cyber.MAGENTA
        Samutthana.CITTA -> Cyber.VIOLET
        Samutthana.UTU   -> Cyber.AMBER
        Samutthana.AHARA -> Cyber.MINT
    }

/* ── Мелкие помощники ── */

val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

fun Context.sp(v: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

fun Context.tv(
    text: String, sizeSp: Float, color: Int,
    bold: Boolean = false, ls: Float = 0f, italic: Boolean = false
): TextView = TextView(this).apply {
    this.text = text
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    typeface = Typeface.create(
        Typeface.MONOSPACE,
        when { bold && italic -> Typeface.BOLD_ITALIC; bold -> Typeface.BOLD; italic -> Typeface.ITALIC; else -> Typeface.NORMAL }
    )
    letterSpacing = ls
    includeFontPadding = false
}

fun chamfer(w: Float, h: Float, cut: Float): Path = Path().apply {
    moveTo(cut, 0f); lineTo(w, 0f); lineTo(w, h - cut)
    lineTo(w - cut, h); lineTo(0f, h); lineTo(0f, cut); close()
}

private fun drawPlate(c: Canvas, path: Path, fill: Int, border: Int, glow: Float, borderW: Float, glowW: Float, p: Paint) {
    p.style = Paint.Style.FILL; p.color = fill; c.drawPath(path, p)
    if (glow > 0.01f) {
        p.style = Paint.Style.STROKE; p.strokeWidth = glowW; p.color = alpha(border, glow); c.drawPath(path, p)
    }
    p.style = Paint.Style.STROKE; p.strokeWidth = borderW; p.color = border; c.drawPath(path, p)
}

private fun mono(sizePx: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textSize = sizePx
        this.color = color
        textAlign = align
    }

/** Поведение «нажал — сжался и засветился» для самодельных кнопок. */
open class Pressable(ctx: Context) : View(ctx) {
    protected var down = false
    private var scale = 1f
    private var anim: ValueAnimator? = null
    init { isClickable = true }

    protected fun animateScale(to: Float) {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(scale, to).apply {
            duration = 110
            interpolator = DecelerateInterpolator()
            addUpdateListener { scale = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    protected fun scaleCanvas(c: Canvas) = c.scale(scale, scale, width / 2f, height / 2f)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { down = true; animateScale(0.93f); invalidate() }
            MotionEvent.ACTION_UP -> {
                down = false; animateScale(1f); invalidate()
                if (e.x >= 0 && e.x <= width && e.y >= 0 && e.y <= height) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> { down = false; animateScale(1f); invalidate() }
        }
        return true
    }
}

/* ── Плашка со срезанными углами: контейнер и текст ── */

open class PlateLayout(ctx: Context) : LinearLayout(ctx) {
    var plateFill = Cyber.PANEL
    var plateBorder = alpha(Cyber.CYAN, 0.38f)
    var plateCut = ctx.dp(10f)
    var plateGlow = 0f
    private val platePath = Path()
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    init { orientation = VERTICAL }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        platePath.set(chamfer(w.toFloat(), h.toFloat(), plateCut))
    }
    override fun draw(canvas: Canvas) {
        drawPlate(canvas, platePath, plateFill, plateBorder, plateGlow, context.dp(1f), context.dp(5f), platePaint)
        super.draw(canvas)
    }
}

class PlateTextView(ctx: Context) : TextView(ctx) {
    var plateFill = Cyber.PLATE_DARK
    var plateBorder = Cyber.CYAN
    var plateCut = ctx.dp(6f)
    var plateGlow = 0f
    private val platePath = Path()
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    init { includeFontPadding = false }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        platePath.set(chamfer(w.toFloat(), h.toFloat(), plateCut))
    }
    override fun draw(canvas: Canvas) {
        drawPlate(canvas, platePath, plateFill, plateBorder, plateGlow, context.dp(1f), context.dp(5f), platePaint)
        super.draw(canvas)
    }
}

/** Панель-терминал с заголовком; содержимое добавляется через addView. */
class PanelLayout(ctx: Context, title: String, accent: Int, trailing: String?) : PlateLayout(ctx) {
    val trailingView: TextView?
    init {
        plateFill = Cyber.PANEL
        plateBorder = alpha(accent, 0.38f)
        plateCut = ctx.dp(10f)
        val pad = ctx.dp(12f).toInt()
        setPadding(pad, pad, pad, pad)
        val header = LinearLayout(ctx)
        header.orientation = HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val marker = View(ctx); marker.setBackgroundColor(accent)
        header.addView(marker, LayoutParams(ctx.dp(6f).toInt(), ctx.dp(6f).toInt()))
        val t = ctx.tv(title, 10f, accent, bold = true, ls = 0.14f)
        t.maxLines = 1; t.ellipsize = TextUtils.TruncateAt.END
        header.addView(t, LayoutParams(0, WRAP, 1f).apply { leftMargin = ctx.dp(7f).toInt() })
        if (trailing != null) {
            val tr = ctx.tv(trailing, 9f, Cyber.DIM, ls = 0.1f)
            tr.maxLines = 1
            header.addView(tr, LayoutParams(WRAP, WRAP).apply { leftMargin = ctx.dp(6f).toInt() })
            trailingView = tr
        } else trailingView = null
        addView(header, LayoutParams(MATCH, WRAP))
        addView(Space(ctx), LayoutParams(MATCH, ctx.dp(10f).toInt()))
    }
}

/* ── Неоновая кнопка ── */

class NeonButton(ctx: Context) : Pressable(ctx) {
    private var label = ""
    private var color = Cyber.CYAN
    private var filled = false
    private var hPad = ctx.dp(14f)
    private var vPad = ctx.dp(11f)
    private var paint = mono(ctx.sp(12f), color, true, Paint.Align.CENTER)
    private val path = Path()
    private val platePaintShared = Paint(Paint.ANTI_ALIAS_FLAG)

    fun configure(
        label: String, color: Int, filled: Boolean = false,
        compact: Boolean = false, fontSp: Float = 12f, onClick: () -> Unit
    ): NeonButton {
        this.label = label; this.color = color; this.filled = filled
        hPad = context.dp(if (compact) 10f else 14f)
        vPad = context.dp(if (compact) 5f else 11f)
        paint = mono(context.sp(fontSp), color, true, Paint.Align.CENTER).apply { letterSpacing = 0.08f }
        contentDescription = label
        setOnClickListener { onClick() }
        requestLayout(); invalidate()
        return this
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        path.set(chamfer(w.toFloat(), h.toFloat(), context.dp(8f)))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val fm = paint.fontMetrics
        val w = Math.ceil((paint.measureText(label) + 2 * hPad).toDouble()).toInt()
        val h = Math.ceil((fm.bottom - fm.top + 2 * vPad).toDouble()).toInt()
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        scaleCanvas(c)
        drawPlate(
            c, path,
            if (filled) alpha(color, 0.15f) else Cyber.PLATE_DARK,
            alpha(color, if (down) 1f else 0.75f),
            if (down) 0.32f else 0.10f,
            context.dp(1f), context.dp(5f), platePaintShared
        )
        val avail = width - 2 * hPad
        val shown = if (paint.measureText(label) > avail)
            TextUtils.ellipsize(label, TextPaint(paint), avail, TextUtils.TruncateAt.END).toString()
        else label
        val fm = paint.fontMetrics
        c.drawText(shown, width / 2f, height / 2f - (fm.ascent + fm.descent) / 2f, paint)
    }
}

/* ── Плашка части тела: две буквы, номер, точка созерцания ── */

class TileView(ctx: Context, val part: BodyPart, private val accent: Int, private val title: String) : Pressable(ctx) {
    var done = false
        private set
    fun setDone(v: Boolean) { done = v; invalidate() }

    private val codePaint = mono(ctx.sp(15f), accent, true, Paint.Align.CENTER)
    private val numPaint = mono(ctx.sp(7.5f), alpha(Cyber.DIM, 0.85f))
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init { contentDescription = "${part.pali}, $title, ${part.index} / 32" }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        path.set(chamfer(w.toFloat(), h.toFloat(), context.dp(6f)))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = context.dp(48f).toInt()
        setMeasuredDimension(resolveSize(s, widthMeasureSpec), resolveSize(s, heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        scaleCanvas(c)
        drawPlate(
            c, path,
            if (done) alpha(accent, 0.13f) else Cyber.PLATE_DARK,
            alpha(accent, if (down) 1f else if (done) 0.9f else 0.5f),
            if (down) 0.34f else if (done) 0.15f else 0.05f,
            context.dp(1f), context.dp(5f), platePaint
        )
        val fm = codePaint.fontMetrics
        c.drawText(part.code, width / 2f, height / 2f - (fm.ascent + fm.descent) / 2f, codePaint)
        val nfm = numPaint.fontMetrics
        c.drawText("%02d".format(part.index), context.dp(4f), context.dp(2f) - nfm.ascent, numPaint)
        if (done) {
            val cx = width - context.dp(7f); val cy = context.dp(7f)
            dotPaint.color = alpha(Cyber.MINT, 0.3f); c.drawCircle(cx, cy, context.dp(2.5f), dotPaint)
            dotPaint.color = Cyber.MINT; c.drawCircle(cx, cy, context.dp(1.4f), dotPaint)
        }
    }
}

/* ── Алхимический глиф элемента: ▽̶ земля, ▽ вода, △ огонь, △̶ ветер ── */

class GlyphView(ctx: Context, private val dhatu: Dhatu, private val lit: Boolean = true) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = context.dp(24f).toInt()
        setMeasuredDimension(resolveSize(s, widthMeasureSpec), resolveSize(s, heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        val s = minOf(width.toFloat(), height.toFloat())
        val cx = width / 2f; val cy = height / 2f
        val base = dhatu.color
        val col = if (lit) base else alpha(base, 0.22f)
        val up = dhatu == Dhatu.TEJO || dhatu == Dhatu.VAYO
        path.reset()
        if (up) {
            path.moveTo(cx, cy - s * 0.42f); path.lineTo(cx - s * 0.46f, cy + s * 0.34f); path.lineTo(cx + s * 0.46f, cy + s * 0.34f)
        } else {
            path.moveTo(cx - s * 0.46f, cy - s * 0.34f); path.lineTo(cx + s * 0.46f, cy - s * 0.34f); path.lineTo(cx, cy + s * 0.42f)
        }
        path.close()
        if (lit) { fillPaint.color = alpha(col, 0.10f); c.drawPath(path, fillPaint) }
        paint.color = alpha(col, 0.25f); paint.strokeWidth = s * 0.14f; c.drawPath(path, paint)
        paint.color = col; paint.strokeWidth = s * 0.07f; c.drawPath(path, paint)
        val barY = when (dhatu) {
            Dhatu.PATHAVI -> cy + s * 0.08f
            Dhatu.VAYO -> cy - s * 0.06f
            else -> null
        }
        if (barY != null) {
            paint.color = alpha(col, 0.25f); paint.strokeWidth = s * 0.14f
            c.drawLine(cx - s * 0.30f, barY, cx + s * 0.30f, barY, paint)
            paint.color = col; paint.strokeWidth = s * 0.07f
            c.drawLine(cx - s * 0.30f, barY, cx + s * 0.30f, barY, paint)
        }
    }
}

/* ── Прогресс: 32 сегмента, мигает следующий по порядку ── */

class SegmentsView(ctx: Context) : View(ctx) {
    private var done: Set<String> = emptySet()
    private var nextIdx = -1
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun setState(done: Set<String>) {
        this.done = done
        nextIdx = Kaya32Data.parts.firstOrNull { it.id !in done }?.index ?: -1
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(resolveSize(context.dp(300f).toInt(), widthMeasureSpec),
            resolveSize(context.dp(10f).toInt(), heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        val gap = context.dp(2f)
        val segW = (width - gap * 31) / 32f
        val t = SystemClock.uptimeMillis().toFloat()
        val pulse = 0.3f + 0.7f * (0.5f + 0.5f * sin(t * 0.0057f))
        Kaya32Data.parts.forEachIndexed { i, part ->
            val x = i * (segW + gap)
            paint.color = when {
                part.id in done -> part.dhatu.color
                part.index == nextIdx -> alpha(part.dhatu.color, pulse * 0.85f)
                else -> 0xFF1A2634.toInt()
            }
            rect.set(x, 0f, x + segW, height.toFloat())
            c.drawRoundRect(rect, context.dp(1.5f), context.dp(1.5f), paint)
        }
        if (nextIdx > 0) postInvalidateOnAnimation()
    }
}

/* ── Заголовок с хроматическим глитчем ── */

class GlitchTitleView(ctx: Context, private val text: String, sizeSp: Float) : View(ctx) {
    private val main = mono(ctx.sp(sizeSp), Cyber.WARM_WHITE, true).apply { letterSpacing = 0.12f }
    private val cyan = mono(ctx.sp(sizeSp), alpha(Cyber.CYAN, 0.55f), true).apply { letterSpacing = 0.12f }
    private val magenta = mono(ctx.sp(sizeSp), alpha(Cyber.MAGENTA, 0.45f), true).apply { letterSpacing = 0.12f }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = Math.ceil((main.measureText(text) + context.dp(8f)).toDouble()).toInt()
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(context.dp(40f).toInt(), heightMeasureSpec))
    }

    override fun onDraw(c: Canvas) {
        val t = SystemClock.uptimeMillis()
        val glitch = (t % 4300 < 80) || ((t + 1700) % 7100 < 55)
        val dx = context.dp(if (glitch) 3f else 1f)
        val dy = if (glitch) -context.dp(1f) else 0f
        val baseline = context.dp(2f) - main.fontMetrics.ascent
        c.drawText(text, dx, baseline + dy, cyan)
        c.drawText(text, -dx, baseline, magenta)
        c.drawText(text, 0f, baseline, main)
        postInvalidateOnAnimation()
    }
}

/* ── Фон: неоновая дымка города + бесконечный дождь ── */

private data class Drop(val x: Float, val y0: Float, val n: Int, val len: Float, val a: Float, val c: Int)

class CyberBackgroundView(ctx: Context) : View(ctx) {
    private val drops = run {
        val r = Random(32)
        List(48) {
            val hue = r.nextFloat()
            Drop(r.nextFloat(), r.nextFloat() * 1.3f, if (r.nextFloat() < 0.6f) 1 else 2,
                0.05f + r.nextFloat() * 0.07f, 0.05f + r.nextFloat() * 0.10f,
                when { hue < 0.7f -> Cyber.CYAN; hue < 0.9f -> Cyber.AMBER; else -> Cyber.MAGENTA })
        }
    }
    private val bgPaint = Paint()
    private val hazePaint = Paint()
    private val cityPaint = Paint()
    private val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = ctx.dp(0.8f); strokeCap = Paint.Cap.ROUND }
    private val blobM = Paint()
    private val blobC = Paint()
    private val matrix = Matrix()
    private val r1 = ctx.dp(240f)
    private val r2 = ctx.dp(300f)

    init {
        blobM.shader = RadialGradient(0f, 0f, r1, alpha(Cyber.MAGENTA, 0.08f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        blobC.shader = RadialGradient(0f, 0f, r2, alpha(Cyber.CYAN, 0.06f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
            intArrayOf(Cyber.BG_TOP, Cyber.BG_MID, Cyber.BG_BOTTOM), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        hazePaint.shader = RadialGradient(w * 0.15f, h * 0.05f, w * 0.9f,
            alpha(Cyber.CYAN, 0.07f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cityPaint.shader = RadialGradient(w * 0.5f, h * 1.12f, h * 0.85f,
            intArrayOf(alpha(Cyber.AMBER, 0.10f), alpha(Cyber.MAGENTA, 0.05f), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        c.drawRect(0f, 0f, w, h, bgPaint)
        c.drawRect(0f, 0f, w, h, hazePaint)
        c.drawRect(0f, 0f, w, h, cityPaint)
        val t = SystemClock.uptimeMillis().toFloat()
        val ang = t * 6.2832f / 32000f
        val cx1 = w * (0.78f + 0.08f * sin(ang)); val cy1 = h * (0.20f + 0.05f * cos(ang))
        matrix.setTranslate(cx1, cy1); blobM.shader.setLocalMatrix(matrix); c.drawCircle(cx1, cy1, r1, blobM)
        val cx2 = w * (0.12f + 0.06f * cos(ang + 2.1f)); val cy2 = h * (0.72f + 0.05f * sin(ang + 1.3f))
        matrix.setTranslate(cx2, cy2); blobC.shader.setLocalMatrix(matrix); c.drawCircle(cx2, cy2, r2, blobC)
        val tt = t / 2600f
        // for (d in drops) {
        //     val y = ((d.y0 + tt * 1.3f * d.n) % 1.3f - 0.15f) * h
        //     val x = d.x * w + y * 0.045f
        //     val len = d.len * h
        //     rainPaint.color = alpha(d.c, d.a)
        //     c.drawLine(x, y, x + len * 0.08f, y + len, rainPaint)
        // }
        postInvalidateOnAnimation()
    }
}

/* ── CRT-сканлайны + виньетка поверх всего (касания пропускает) ── */

class ScanlinesView(ctx: Context) : View(ctx) {
    private val lines = Path()
    private val linePaint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = alpha(Color.BLACK, 0.16f) }
    private val vigPaint = Paint()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        lines.reset()
        val step = context.dp(3f)
        var y = 0f
        while (y <= h) { lines.moveTo(0f, y); lines.lineTo(w.toFloat(), y); y += step }
        vigPaint.shader = RadialGradient(w / 2f, h / 2f, maxOf(w, h) * 0.75f,
            intArrayOf(Color.TRANSPARENT, alpha(Color.BLACK, 0.38f)), floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        c.drawPath(lines, linePaint)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vigPaint)
    }
}

/* ── Свой скроллбар в палитре приложения ── */

class ScrollbarView(ctx: Context, private val sv: ScrollView) : View(ctx) {
    var color = Cyber.AMBER
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        sv.setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
        sv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
    }

    override fun onDraw(c: Canvas) {
        val child = sv.getChildAt(0) ?: return
        val contentH = child.height
        val viewH = sv.height
        val max = contentH - viewH
        if (max <= 0 || viewH <= 0) return
        val trackH = height.toFloat()
        val thumbH = maxOf(context.dp(28f), trackH * viewH / contentH)
        val y = (trackH - thumbH) * sv.scrollY / max
        val r = context.dp(2f)
        paint.color = alpha(color, 0.10f); rect.set(0f, 0f, width.toFloat(), trackH); c.drawRoundRect(rect, r, r, paint)
        paint.color = alpha(color, 0.25f); rect.set(0f, y - context.dp(2f), width.toFloat(), y + thumbH + context.dp(2f)); c.drawRoundRect(rect, r, r, paint)
        paint.color = alpha(color, 0.9f); rect.set(0f, y, width.toFloat(), y + thumbH); c.drawRoundRect(rect, r, r, paint)
    }
}

/* ── Карточка фото 16:10 со срезанными углами ── */

class ScanCard(ctx: Context, private val accent: Int) : FrameLayout(ctx) {
    private val path = Path()
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = ctx.dp(1f); color = alpha(accent, 0.8f)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = (w * 10f / 16f).toInt()
        setMeasuredDimension(w, h)
        measureChildren(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        path.set(chamfer(w.toFloat(), h.toFloat(), context.dp(14f)))
    }

    override fun dispatchDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.clipPath(path)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
        canvas.drawPath(path, borderPaint)
    }
}

/* ── HUD поверх фото: затемнение, уголки, бегущая строка сканирования ── */

class SweepOverlay(ctx: Context, private val accent: Int) : View(ctx) {
    private val scrimPaint = Paint()
    private val bandPaint = Paint()
    private val linePaint = Paint().apply { strokeWidth = ctx.dp(1f); color = alpha(accent, 0.5f) }
    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = ctx.dp(1.5f); color = alpha(Cyber.CYAN, 0.7f); strokeCap = Paint.Cap.ROUND
    }
    private val brackets = Path()
    private val matrix = Matrix()
    private val band = ctx.dp(24f)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        scrimPaint.shader = LinearGradient(0f, h * 0.55f, 0f, h.toFloat(),
            Color.TRANSPARENT, alpha(Color.BLACK, 0.6f), Shader.TileMode.CLAMP)
        bandPaint.shader = LinearGradient(0f, -band, 0f, band,
            intArrayOf(Color.TRANSPARENT, alpha(accent, 0.12f), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        brackets.reset()
        val i = context.dp(8f); val l = context.dp(16f)
        brackets.moveTo(i, i + l); brackets.lineTo(i, i); brackets.lineTo(i + l, i)
        brackets.moveTo(w - i - l, i); brackets.lineTo(w - i, i); brackets.lineTo(w - i, i + l)
        brackets.moveTo(i, h - i - l); brackets.lineTo(i, h - i); brackets.lineTo(i + l, h - i)
        brackets.moveTo(w - i - l, h - i); brackets.lineTo(w - i, h - i); brackets.lineTo(w - i, h - i - l)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        c.drawRect(0f, h * 0.55f, w, h, scrimPaint)
        c.drawPath(brackets, bracketPaint)
        val y = (SystemClock.uptimeMillis() % 3400) / 3400f * h
        matrix.setTranslate(0f, y); bandPaint.shader.setLocalMatrix(matrix)
        c.drawRect(0f, y - band, w, y + band, bandPaint)
        c.drawLine(0f, y, w, y, linePaint)
        postInvalidateOnAnimation()
    }
}

/* ── Генеративная заглушка: контуры «органа», радар, призрачный код ── */

class PlaceholderScanView(ctx: Context, part: BodyPart, private val accent: Int) : View(ctx) {
    private val seed = run {
        val r = Random(part.index * 7919)
        Pair(r.nextFloat() * 6.28f, r.nextFloat() * 6.28f)
    }
    private val ghost = mono(ctx.sp(120f), alpha(accent, 0.09f), true, Paint.Align.CENTER)
    private val ghostText = part.code
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(Cyber.DIM, 0.10f) }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(1.1f) }
    private val crossPaint = Paint().apply { strokeWidth = ctx.dp(0.7f); color = alpha(accent, 0.25f) }
    private val tickPaint = Paint().apply { strokeWidth = ctx.dp(1f); color = alpha(Cyber.DIM, 0.4f) }
    private val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = ctx.dp(1.4f); strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val cx = w / 2f; val cy = h / 2f
        val maxR = minOf(w, h) * 0.42f
        radarPaint.shader = LinearGradient(cx, cy, cx, cy - maxR * 1.05f,
            alpha(accent, 0f), alpha(accent, 0.55f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f
        val maxR = minOf(w, h) * 0.42f
        val step = context.dp(20f)
        var gx = step
        while (gx < w) {
            var gy = step
            while (gy < h) { c.drawCircle(gx, gy, context.dp(0.8f), gridPaint); gy += step }
            gx += step
        }
        for (ring in 1..6) {
            val baseR = maxR * ring / 6f
            path.reset()
            var th = 0f
            var first = true
            while (th <= 6.2832f + 0.01f) {
                val wob = 1f + 0.14f * sin(3 * th + seed.first + ring * 0.7f) + 0.07f * sin(7 * th + seed.second)
                val rr = baseR * wob
                val px = cx + rr * cos(th); val py = cy + rr * sin(th) * 0.82f
                if (first) { path.moveTo(px, py); first = false } else path.lineTo(px, py)
                th += 6.2832f / 48f
            }
            path.close()
            ringPaint.color = alpha(accent, 0.5f - ring * 0.06f)
            c.drawPath(path, ringPaint)
        }
        c.drawLine(cx - maxR * 1.15f, cy, cx + maxR * 1.15f, cy, crossPaint)
        c.drawLine(cx, cy - maxR * 1.05f, cx, cy + maxR * 1.05f, crossPaint)
        c.save()
        c.rotate((SystemClock.uptimeMillis() % 3600) / 3600f * 360f, cx, cy)
        c.drawLine(cx, cy, cx, cy - maxR * 1.05f, radarPaint)
        c.restore()
        for (i in 0..8) {
            val ty = h * (i + 1) / 10f
            c.drawLine(context.dp(6f), ty, context.dp(12f), ty, tickPaint)
        }
        val fm = ghost.fontMetrics
        c.drawText(ghostText, cx, cy - (fm.ascent + fm.descent) / 2f, ghost)
        postInvalidateOnAnimation()
    }
}
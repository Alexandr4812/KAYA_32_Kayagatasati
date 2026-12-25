package com.example.kaya32

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import kotlin.math.max
import kotlin.math.min

private class CBox(val header: PlateLayout, val body: LinearLayout, val title: TextView, val ind: TextView, val acc: Int) {
    var open = false
    var anim: ValueAnimator? = null
}

private fun View.pressFx() {
    isClickable = true
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
        }
        false
    }
}

/**
 * Читалка. Два раздела-кнопки сверху: самадхи и випассана.
 * Открыт один раздел; внутри — чипы глав и свёрнутые главы.
 */
class IntroReaderView(
    ctx: Context,
    private var gate: Boolean,
    private val onClose: () -> Unit,
    private val onSeen: () -> Unit,
    private val langControl: View,
    startBook: Int = 0
) : FrameLayout(ctx) {

    companion object {
        /** Вертикальный отступ кнопок в строках шапки: в ландшафте высота на счету. */
        const val BAR_VPAD = 2.5f
    }

    private val books = Content.books(ctx)
    private var active = startBook.coerceIn(0, (books.size - 1).coerceAtLeast(0))
    val currentBook: Int get() = active
    private var gateOpened = false
    private lateinit var top: LinearLayout
    private var gatePanel: View? = null
    private val boxes = mutableListOf<CBox>()
    private val chips = mutableListOf<NeonButton>()
    private val sectionBtns = mutableListOf<NeonButton>()
    /** Шапка поверх текста: head уезжает при прокрутке, pins (чипы и «открыто») остаётся. */
    private lateinit var bar: LinearLayout
    private lateinit var pins: LinearLayout
    private lateinit var textArea: FrameLayout
    private lateinit var scrollbar: ScrollbarView
    private val scrollClip = Rect()
    private lateinit var scroll: ScrollView
    private lateinit var textCol: LinearLayout
    private lateinit var chipRow: HorizontalScrollView
    private lateinit var openedLabel: TextView
    private lateinit var expandBtn: NeonButton
    private var activeChapter = -1

    init { build() }

    private fun acc(i: Int) = when (i % 3) { 0 -> Cyber.AMBER; 1 -> Cyber.CYAN; else -> Cyber.VIOLET }
    private fun bookAcc(i: Int) = if (i == 0) Cyber.AMBER else Cyber.VIOLET

    private fun txt(t: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        val v = context.tv(t, L10n.size(sp), color, bold = bold)
        v.typeface = L10n.body(); v.setLineSpacing(L10n.gap(context), 1f)
        return v
    }

    private fun build() {
        val col = LinearLayout(context); col.orientation = LinearLayout.VERTICAL
        val pad = context.dp(14f).toInt()
        col.setPadding(pad, context.dp(6f).toInt(), pad, 0)

        top = LinearLayout(context)
        top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL
        if (!gate) {
            top.addView(backButton())
        } else {
            top.addView(PlateTextView(context).apply {
                text = L10n.s("gate")
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f); setTextColor(Cyber.MAGENTA)
                typeface = L10n.body()
                plateFill = alpha(Cyber.MAGENTA, 0.12f); plateBorder = alpha(Cyber.MAGENTA, 0.7f); plateCut = context.dp(4f)
                val p = context.dp(6f).toInt(); val v = context.dp(3f).toInt(); setPadding(p, v, p, v)
            })
        }
        top.addView(Space(context), LinearLayout.LayoutParams(0, WRAP, 0.15f))
        top.addView(context.tv(L10n.s("reader"), 9.5f, Cyber.DIM, ls = 0.1f).apply {
            typeface = L10n.body()
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(Space(context), LinearLayout.LayoutParams(0, WRAP, 0.15f))
        top.addView(langControl)
        val head = LinearLayout(context); head.orientation = LinearLayout.VERTICAL
        head.setPadding(0, 0, 0, context.dp(8f).toInt())
        head.addView(top, LinearLayout.LayoutParams(MATCH, WRAP))

        val srow = LinearLayout(context); srow.orientation = LinearLayout.HORIZONTAL
        books.forEachIndexed { i, _ ->
            val b = NeonButton(context)
            sectionBtns.add(b)
            srow.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                if (i > 0) leftMargin = context.dp(6f).toInt()
            })
        }
        head.addView(srow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(6f).toInt() })

        pins = LinearLayout(context); pins.orientation = LinearLayout.VERTICAL
        pins.setPadding(0, 0, 0, context.dp(4f).toInt())
        bar = LinearLayout(context); bar.orientation = LinearLayout.VERTICAL
        bar.isClickable = true // нажатия мимо кнопок не должны доставать до глав под шапкой
        bar.addView(head, LinearLayout.LayoutParams(MATCH, WRAP))
        bar.addView(pins, LinearLayout.LayoutParams(MATCH, WRAP))

        textArea = FrameLayout(context)
        val pane = ReaderPane(context)
        pane.addView(textArea, FrameLayout.LayoutParams(MATCH, MATCH))
        pane.addView(bar, FrameLayout.LayoutParams(MATCH, WRAP))
        col.addView(pane, LinearLayout.LayoutParams(MATCH, 0, 1f))

        if (gate) {
            val panel = gateBar()
            gatePanel = panel
            col.addView(panel, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                topMargin = context.dp(10f).toInt(); bottomMargin = context.dp(12f).toInt()
            })
        }

        addView(col, FrameLayout.LayoutParams(MATCH, MATCH))
        renderBook(active, false)
    }

    private fun backButton(): NeonButton =
        NeonButton(context).configure(L10n.s("back"), Cyber.CYAN, compact = true, fontSp = 10.5f, vPadDp = BAR_VPAD) { onClose() }

    /** Введение подтверждено: читалка остаётся на месте и становится обычной. */
    private fun unlock() {
        gate = false
        top.removeViewAt(0)
        top.addView(backButton(), 0)
        gatePanel?.let { (it.parent as ViewGroup).removeView(it) }
        gatePanel = null
    }

    /** Текст занимает всю высоту под шапкой, а отступ сверху равен её полной высоте. */
    private inner class ReaderPane(ctx: Context) : FrameLayout(ctx) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            measureChildWithMargins(bar, widthMeasureSpec, 0, heightMeasureSpec, 0)
            val topPad = bar.measuredHeight + context.dp(12f).toInt()
            if (textCol.paddingTop != topPad) textCol.setPadding(0, topPad, 0, 0)
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            super.onLayout(changed, l, t, r, b)
            placeBar()
        }
    }

    private fun barBottom() = bar.height - min(scroll.scrollY, pins.top)

    /** Сдвигает шапку вслед за прокруткой и обрезает текст по её нижнему краю. */
    private fun placeBar() {
        val bottom = barBottom()
        bar.translationY = (bottom - bar.height).toFloat()
        scrollClip.set(0, bottom, scroll.width, max(bottom, scroll.height))
        scroll.clipBounds = scrollClip
        scrollbar.top = min(bottom + context.dp(4f).toInt(), scrollbar.bottom)
        scrollbar.invalidate()
    }

    /** Прокрутка, при которой заголовок главы встаёт сразу под прилипшей частью шапки. */
    private fun scrollToHeader(box: CBox) =
        scroll.smoothScrollTo(0, max(0, box.header.top - pins.height - context.dp(8f).toInt()))

    private fun renderBook(index: Int, animate: Boolean) {
        active = index
        boxes.clear(); chips.clear(); activeChapter = -1
        pins.removeAllViews(); textArea.removeAllViews()

        sectionBtns.forEachIndexed { j, b ->
            val on = j == active
            b.configure((if (on) "− " else "+ ") + books[j].label,
                if (on) bookAcc(j) else Cyber.DIM, filled = on, compact = true, fontSp = 9.5f) {
                if (j != active) renderBook(j, true)
            }
        }
        val chapters = books[active].chapters

        chipRow = HorizontalScrollView(context)
        chipRow.isHorizontalScrollBarEnabled = false
        chipRow.overScrollMode = View.OVER_SCROLL_NEVER
        val chipsLin = LinearLayout(context); chipsLin.orientation = LinearLayout.HORIZONTAL
        chapters.forEachIndexed { i, ch ->
            val chip = NeonButton(context).configure(ch.chip, acc(i), compact = true, fontSp = 9.5f) { goto(i) }
            chips.add(chip)
            chipsLin.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = context.dp(6f).toInt() })
        }
        chipRow.addView(chipsLin, ViewGroup.LayoutParams(WRAP, WRAP))
        pins.addView(chipRow, LinearLayout.LayoutParams(MATCH, WRAP))
        pins.addView(HBar(chipRow), LinearLayout.LayoutParams(MATCH, context.dp(3f).toInt()).apply { topMargin = context.dp(3f).toInt() })

        val strip = LinearLayout(context)
        strip.orientation = LinearLayout.HORIZONTAL; strip.gravity = Gravity.CENTER_VERTICAL
        openedLabel = txt("${L10n.s("opened")} 0/${chapters.size}", 9f, Cyber.DIM)
        strip.addView(openedLabel, LinearLayout.LayoutParams(0, WRAP, 1f))
        expandBtn = NeonButton(context).configure(L10n.s("expand"), Cyber.CYAN, compact = true, fontSp = 9f, vPadDp = BAR_VPAD) { toggleAll() }
        strip.addView(expandBtn, LinearLayout.LayoutParams(WRAP, WRAP))
        pins.addView(strip, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(5f).toInt() })

        scroll = ScrollView(context)
        scroll.id = View.generateViewId()
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        textCol = LinearLayout(context); textCol.orientation = LinearLayout.VERTICAL

        textCol.addView(PlateTextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); setTextColor(alpha(Cyber.CYAN, 0.9f))
            typeface = L10n.body(); includeFontPadding = false
            setLineSpacing(context.dp(4f), 1f)
            text = L10n.s("reader_hint")
            plateFill = alpha(Cyber.CYAN, 0.07f); plateBorder = alpha(Cyber.CYAN, 0.45f); plateCut = context.dp(8f)
            val p = context.dp(10f).toInt(); setPadding(p, p, p, p)
        }, LinearLayout.LayoutParams(MATCH, WRAP))

        chapters.forEachIndexed { i, ch ->
            val box = chapter(ch, acc(i))
            boxes.add(box)
            textCol.addView(box.header, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                topMargin = context.dp(if (i == 0) 14f else 10f).toInt()
            })
            textCol.addView(box.body, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        textCol.addView(Space(context), LinearLayout.LayoutParams(MATCH, context.dp(20f).toInt()))
        scroll.addView(textCol, ViewGroup.LayoutParams(MATCH, WRAP))

        textArea.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        scrollbar = ScrollbarView(context, scroll); scrollbar.color = bookAcc(active)
        textArea.addView(scrollbar, FrameLayout.LayoutParams(context.dp(5f).toInt(), MATCH, Gravity.END).apply {
            bottomMargin = context.dp(4f).toInt()
        })

        scroll.setOnScrollChangeListener { _, _, _, _, _ -> placeBar(); updateActive() }
        if (gate && active == 0 && !gateOpened && boxes.isNotEmpty()) {
            setOpen(boxes[0], true, false); gateOpened = true
        }
        updateOpened()
        post { updateActive() }
        if (animate) {
            listOf(pins, textArea).forEach {
                it.alpha = 0f
                it.translationX = context.dp(14f) * (if (index > 0) 1 else -1)
                it.animate().alpha(1f).translationX(0f).setDuration(220)
                    .setInterpolator(DecelerateInterpolator()).start()
            }
        }
    }

    private fun chapter(ch: Content.Chapter, a: Int): CBox {
        val header = PlateLayout(context)
        header.orientation = LinearLayout.HORIZONTAL; header.gravity = Gravity.CENTER_VERTICAL
        header.plateFill = alpha(a, 0.07f); header.plateBorder = alpha(a, 0.5f)
        header.plateCut = context.dp(8f); header.plateGlow = 0.08f
        val p = context.dp(9f).toInt(); header.setPadding(p, p, p, p)

        val chip = PlateTextView(context).apply {
            text = ch.chip
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f); setTextColor(a)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            plateFill = alpha(a, 0.14f); plateBorder = alpha(a, 0.6f); plateCut = context.dp(4f)
            setPadding(context.dp(5f).toInt(), context.dp(2f).toInt(), context.dp(5f).toInt(), context.dp(2f).toInt())
        }
        val title = txt(ch.title, 12f, Cyber.BODY, bold = true)
        title.maxLines = 3; title.ellipsize = TextUtils.TruncateAt.END
        val ind = context.tv("+", 17f, a, bold = true); ind.gravity = Gravity.CENTER
        header.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP))
        header.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
            leftMargin = context.dp(8f).toInt(); rightMargin = context.dp(6f).toInt()
        })
        header.addView(ind, LinearLayout.LayoutParams(context.dp(20f).toInt(), WRAP))

        val body = LinearLayout(context); body.orientation = LinearLayout.VERTICAL
        body.visibility = View.GONE
        body.setPadding(context.dp(4f).toInt(), 0, context.dp(4f).toInt(), context.dp(2f).toInt())
        if (ch.ru) body.addView(tag(L10n.s("fallback"), Cyber.DIM), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(10f).toInt() })
        if (ch.rev) body.addView(tag("⚑ " + L10n.s("rev"), Cyber.AMBER), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(10f).toInt() })
        ch.blocks.forEach { b ->
            if (b.head != null) body.addView(txt(b.head, 10.5f, a, bold = true),
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(14f).toInt() })
            if (b.rev) body.addView(tag("⚑ " + L10n.s("rev_short"), Cyber.AMBER),
                LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = context.dp(8f).toInt() })
            b.paras.forEach { t ->
                body.addView(txt(t, 12.5f, Cyber.BODY), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(8f).toInt() })
            }
        }
        val box = CBox(header, body, title, ind, a)
        body.addView(NeonButton(context).configure(L10n.s("collapse_ch"), a, compact = true, fontSp = 9f) {
            setOpen(box, false, true)
            scrollToHeader(box)
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = context.dp(12f).toInt() })
        header.pressFx()
        header.setOnClickListener { setOpen(box, !box.open, true) }
        return box
    }

    private fun tag(t: String, color: Int): PlateTextView = PlateTextView(context).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f); setTextColor(color)
        typeface = L10n.body(); includeFontPadding = false
        plateFill = alpha(color, 0.10f); plateBorder = alpha(color, 0.55f); plateCut = context.dp(6f)
        val p = context.dp(8f).toInt(); setPadding(p, p, p, p)
    }

    private fun setOpen(box: CBox, open: Boolean, animate: Boolean) {
        if (box.open == open) return
        box.open = open
        box.ind.text = if (open) "−" else "+"
        box.title.setTextColor(if (open) box.acc else Cyber.BODY)
        box.header.plateFill = alpha(box.acc, if (open) 0.12f else 0.07f)
        box.header.plateGlow = if (open) 0.16f else 0.08f
        box.header.invalidate()
        box.anim?.cancel()
        val b = box.body; val lp = b.layoutParams
        val w = if (b.width > 0) b.width else textCol.width
        if (!animate || w == 0) {
            lp.height = WRAP; b.layoutParams = lp
            b.visibility = if (open) View.VISIBLE else View.GONE; b.alpha = 1f
        } else if (open) {
            b.visibility = View.VISIBLE; b.alpha = 0f
            b.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            val target = b.measuredHeight
            lp.height = 0; b.layoutParams = lp
            box.anim = ValueAnimator.ofInt(0, target).apply {
                duration = 260; interpolator = DecelerateInterpolator()
                addUpdateListener { lp.height = it.animatedValue as Int; b.layoutParams = lp }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(a: Animator) { if (box.open) { lp.height = WRAP; b.layoutParams = lp } }
                })
                start()
            }
            b.animate().alpha(1f).setDuration(220).start()
        } else {
            box.anim = ValueAnimator.ofInt(b.height, 0).apply {
                duration = 200; interpolator = DecelerateInterpolator()
                addUpdateListener { lp.height = it.animatedValue as Int; b.layoutParams = lp }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(a: Animator) {
                        if (!box.open) { b.visibility = View.GONE; lp.height = WRAP; b.layoutParams = lp; b.alpha = 1f }
                    }
                })
                start()
            }
            b.animate().alpha(0f).setDuration(180).start()
        }
        updateOpened()
    }

    private fun toggleAll() {
        val anyOpen = boxes.any { it.open }
        boxes.forEach { setOpen(it, !anyOpen, false) }
        if (anyOpen) scroll.smoothScrollTo(0, 0)
    }

    private fun updateOpened() {
        val n = boxes.count { it.open }
        openedLabel.text = "${L10n.s("opened")} $n/${boxes.size}"
        openedLabel.setTextColor(if (n == boxes.size) Cyber.MINT else Cyber.DIM)
        expandBtn.configure(if (n > 0) L10n.s("collapse") else L10n.s("expand"),
            if (n > 0) Cyber.MAGENTA else Cyber.CYAN, compact = true, fontSp = 9f, vPadDp = BAR_VPAD) { toggleAll() }
    }

    private fun goto(i: Int) {
        setOpen(boxes[i], true, true)
        scroll.post { scrollToHeader(boxes[i]) }
    }

    private fun gateBar(): PlateLayout {
        val bar = PlateLayout(context)
        bar.plateFill = 0xF20B1322.toInt(); bar.plateBorder = alpha(Cyber.MAGENTA, 0.6f)
        bar.plateCut = context.dp(12f); bar.plateGlow = 0.12f
        val q = context.dp(14f).toInt(); bar.setPadding(q, q, q, q)
        val cb = CheckBox(context)
        cb.text = L10n.s("gate_check"); cb.setTextColor(Cyber.BODY)
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f); cb.typeface = L10n.body()
        cb.buttonTintList = ColorStateList.valueOf(Cyber.MINT)
        val btn = NeonButton(context)
        fun refresh() {
            btn.configure(L10n.s("gate_go"), if (cb.isChecked) Cyber.MINT else Cyber.DIM, filled = cb.isChecked, fontSp = 11f) {
                if (cb.isChecked) { onSeen(); unlock() }
                else Toast.makeText(context, L10n.s("gate_toast"), Toast.LENGTH_SHORT).show()
            }
        }
        cb.setOnCheckedChangeListener { _, _ -> refresh() }
        refresh()
        bar.addView(cb, LinearLayout.LayoutParams(MATCH, WRAP))
        bar.addView(btn, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(10f).toInt() })
        bar.addView(txt(L10n.s("gate_hint"), 9f, Cyber.DIM), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(8f).toInt() })
        return bar
    }

    private fun updateActive() {
        if (boxes.isEmpty()) return
        val y = scroll.scrollY + barBottom() + context.dp(24f)
        var idx = 0
        boxes.forEachIndexed { i, b -> if (b.header.top <= y) idx = i }
        if (idx != activeChapter) {
            activeChapter = idx
            val chapters = books[active].chapters
            chips.forEachIndexed { i, c ->
                c.configure(chapters[i].chip, acc(i), filled = i == idx, compact = true, fontSp = 9.5f) { goto(i) }
            }
            chipRow.post { chipRow.smoothScrollTo(max(0, chips[idx].left - context.dp(60f).toInt()), 0) }
        }
    }
}

private class HBar(private val hsv: HorizontalScrollView) : View(hsv.context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    init {
        hsv.setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
        hsv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
    }
    override fun onDraw(c: Canvas) {
        val child = hsv.getChildAt(0) ?: return
        val cw = child.width; val vw = hsv.width; val max = cw - vw
        if (max <= 0 || vw <= 0) return
        val tw = width.toFloat()
        val th = maxOf(context.dp(28f), tw * vw / cw)
        val x = (tw - th) * hsv.scrollX / max
        val r = context.dp(1.5f); val h = height.toFloat()
        paint.color = alpha(Cyber.AMBER, 0.10f); rect.set(0f, 0f, tw, h); c.drawRoundRect(rect, r, r, paint)
        paint.color = alpha(Cyber.AMBER, 0.85f); rect.set(x, 0f, x + th, h); c.drawRoundRect(rect, r, r, paint)
    }
}
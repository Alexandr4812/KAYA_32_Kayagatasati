@file:Suppress("DEPRECATION")

package com.dhamma.kaya32

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var screenBox: FrameLayout
    private lateinit var mainView: View
    private var detailView: View? = null
    private var selected: BodyPart? = null
    private var selectedAspect: Kaya32Data.ElementAspect? = null
    private var readerView: IntroReaderView? = null
    private var readerGate = false
    private var readerBook = 0
    private var introSeen = false
    private var pendingPickId: String? = null
    private val REQ_PICK = 701

    private lateinit var prefs: SharedPreferences
    private val done = mutableSetOf<String>()
    private val tiles = mutableMapOf<String, TileView>()
    private lateinit var segments: SegmentsView
    private lateinit var progressCount: TextView
    private lateinit var progressHint: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("kaya32", MODE_PRIVATE)
        L10n.init(this)
        done.addAll(prefs.getStringSet("done", emptySet()) ?: emptySet())
        introSeen = prefs.getBoolean("intro_seen", false)
        selected = savedInstanceState?.getString("selected")?.let { Kaya32Data.byId(it) }
        selectedAspect = savedInstanceState?.getString("aspect")?.let { Kaya32Data.aspectById(it) }
        readerBook = savedInstanceState?.getInt("reader_book", 0) ?: 0
        pendingPickId = savedInstanceState?.getString("pick_id")

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.setSystemBarsAppearance(0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
        }

        root = FrameLayout(this)
        root.setOnApplyWindowInsetsListener { v, i ->
            if (Build.VERSION.SDK_INT >= 30) {
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(b.left, b.top, b.right, b.bottom)
            } else {
                v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
            }
            i
        }
        root.addView(CyberBackgroundView(this), frame(MATCH, MATCH))
        screenBox = FrameLayout(this)
        root.addView(screenBox, frame(MATCH, MATCH))
        root.addView(ScanlinesView(this), frame(MATCH, MATCH))
        setContentView(root)

        // на новых Android системная «Назад» не вызывает onBackPressed
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                if (!goBack() && !moveTaskToBack(false)) finish()
            }
        }

        val readerOpen = savedInstanceState?.getBoolean("reader_open") == true
        rebuild(restoreReader = readerOpen)
    }

    override fun onSaveInstanceState(o: Bundle) {
        super.onSaveInstanceState(o)
        o.putString("selected", selected?.id)
        o.putString("aspect", selectedAspect?.id)
        o.putString("pick_id", pendingPickId)
        o.putInt("reader_book", readerView?.currentBook ?: readerBook)
        o.putBoolean("reader_open", readerView != null && !readerGate)
    }

    override fun onBackPressed() {
        if (!goBack()) super.onBackPressed()
    }

    /** true — «Назад» обработана внутри приложения. */
    private fun goBack(): Boolean {
        when {
            readerGate -> {}
            readerView != null -> closeReader()
            selected != null || selectedAspect != null -> closeDetail()
            else -> return false
        }
        return true
    }

    /* ── своё фото ── */

    private fun pickPhoto(id: String) {
        pendingPickId = id
        val i = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        try {
            startActivityForResult(Intent.createChooser(i, L10n.s("pick_title")), REQ_PICK)
        } catch (t: Throwable) {
            pendingPickId = null
            toast(L10n.s("photo_failed"))
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK) return
        val id = pendingPickId
        pendingPickId = null
        if (resultCode != RESULT_OK || id == null) return
        val uri = data?.data ?: return
        val ok = PartImages.save(this, id, uri)
        toast(L10n.s(if (ok) "photo_added" else "photo_failed"))
        if (ok) refreshDetail()
    }

    private fun removePhoto(part: BodyPart) {
        confirmDialog(L10n.s("rm_photo_title"), L10n.s("rm_photo_body"), L10n.s("remove_photo")) {
            PartImages.clear(this, part.id)
            toast(L10n.s("photo_removed"))
            refreshDetail()
        }
    }

    private fun refreshDetail() {
        val p = selected ?: return
        val old = detailView
        val v = buildDetail(p)
        detailView = v
        screenBox.addView(v, frame(MATCH, MATCH))
        old?.let { it.animate().cancel(); screenBox.removeView(it) }
    }

    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }

    /* ── язык, размер текста, пересборка ── */

    private fun rebuild(restoreReader: Boolean = false) {
        screenBox.removeAllViews()
        tiles.clear()
        detailView = null
        readerView = null
        mainView = buildMain()
        screenBox.addView(mainView, frame(MATCH, MATCH))
        refreshMain()
        when {
            !introSeen -> openReader(true, false)
            restoreReader -> openReader(false, false)
            selected != null -> openDetail(selected!!, 1, false)
            selectedAspect != null -> openAspect(selectedAspect!!, 1, false)
        }
    }

    private fun rememberPlace(): Boolean {
        val wasReader = readerView != null && !readerGate
        readerBook = readerView?.currentBook ?: readerBook
        return wasReader
    }

    private fun switchLang(l: String) {
        if (l == L10n.lang) return
        val wasReader = rememberPlace()
        L10n.set(this, l)
        rebuild(restoreReader = wasReader)
    }

    private fun setTextScale(s: Float) {
        if (abs(s - L10n.scale) < 0.01f) return
        val wasReader = rememberPlace()
        L10n.setScale(this, s)
        rebuild(restoreReader = wasReader)
    }

    private fun langRow(): LinearLayout {
        val row = hrow()
        row.addView(tv(L10n.s("lang_set"), 8.5f, Cyber.DIM, ls = 0.12f),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(6f).toInt() })
        L10n.langs.forEach { l ->
            val on = l == L10n.lang
            row.addView(NeonButton(this).configure(L10n.tag(l), if (on) Cyber.MINT else Cyber.DIM,
                filled = on, compact = true, fontSp = 9.5f) { switchLang(l) },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(5f).toInt() })
        }
        return row
    }

    /** Четыре ступени размера: буква «A» на кнопке показана в самом этом размере. */
    /** Лупа− и лупа+: шаг по ступеням размера текста, на границе кнопка гаснет. */
    /** Лупа− и лупа+: размер плашек совпадает с чипами языка. */
    private fun textSizeRow(): LinearLayout {
        val row = hrow()
        val pct = (L10n.scale * 100f).roundToInt()
        row.addView(tv("${L10n.s("text_size")} · $pct%", 8.5f, Cyber.DIM, ls = 0.12f),
            LinearLayout.LayoutParams(0, WRAP, 1f))
        val i = L10n.scales.indices.minByOrNull { abs(L10n.scales[it] - L10n.scale) } ?: 0
        row.addView(ZoomButton(this, minus = true, active = i > 0, accent = Cyber.CYAN) {
            if (i > 0) setTextScale(L10n.scales[i - 1])
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(5f).toInt() })
        row.addView(ZoomButton(this, minus = false, active = i < L10n.scales.lastIndex, accent = Cyber.MINT) {
            if (i < L10n.scales.lastIndex) setTextScale(L10n.scales[i + 1])
        }, LinearLayout.LayoutParams(WRAP, WRAP))
        return row
    }

    private fun langChip(vPadDp: Float = 5f): NeonButton =
        NeonButton(this).configure(L10n.tag(L10n.lang), Cyber.VIOLET, compact = true, fontSp = 9.5f, vPadDp = vPadDp) {
            val i = L10n.langs.indexOf(L10n.lang)
            switchLang(L10n.langs[(i + 1) % L10n.langs.size])
        }

    /* ── состояние ── */

    private fun persist() { prefs.edit().putStringSet("done", HashSet(done)).apply() }

    private fun toggle(id: String) {
        if (id in done) done.remove(id) else done.add(id); persist(); refreshMain()
    }

    private fun refreshMain() {
        segments.setState(done)
        progressCount.text = "${done.size}/32"
        if (done.size == 32) { progressHint.text = L10n.s("all_done"); progressHint.setTextColor(Cyber.MINT) }
        else { progressHint.text = L10n.s("hint"); progressHint.setTextColor(Cyber.DIM) }
        tiles.forEach { (id, t) -> t.setDone(id in done) }
    }

    /* ── читалка ── */

    private fun openReader(gate: Boolean, animate: Boolean = true) {
        detailView?.let { it.animate().cancel(); screenBox.removeView(it) }
        detailView = null
        readerView?.let { it.animate().cancel(); screenBox.removeView(it) }
        readerGate = gate
        val v = IntroReaderView(this, gate, { closeReader() }, {
            introSeen = true; readerGate = false; prefs.edit().putBoolean("intro_seen", true).apply()
        }, langChip(IntroReaderView.BAR_VPAD), readerBook)
        readerView = v
        screenBox.addView(v, frame(MATCH, MATCH))
        val w = screenW()
        if (animate) {
            v.translationX = w / 8f; v.alpha = 0f
            v.animate().alpha(1f).translationX(0f).setDuration(240).setInterpolator(DecelerateInterpolator()).start()
            if (mainView.visibility == View.VISIBLE)
                mainView.animate().alpha(0f).translationX(-w / 10f).setDuration(200)
                    .withEndAction { mainView.visibility = View.GONE }.start()
        } else { mainView.visibility = View.GONE; mainView.alpha = 0f }
    }

    private fun closeReader() {
        val v = readerView ?: return
        readerBook = v.currentBook
        readerView = null; readerGate = false
        mainView.visibility = View.VISIBLE
        mainView.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        v.animate().alpha(0f).translationX(screenW() / 8f).setDuration(200)
            .withEndAction { screenBox.removeView(v) }.start()
    }

    /* ── карточки ── */

    private fun screenW(): Float =
        if (root.width > 0) root.width.toFloat() else resources.displayMetrics.widthPixels.toFloat()

    private fun presentDetail(v: View, dir: Int, animate: Boolean) {
        detailView?.let { it.animate().cancel(); screenBox.removeView(it) }
        detailView = v
        screenBox.addView(v, frame(MATCH, MATCH))
        val w = screenW()
        if (animate) {
            v.translationX = dir * w / 8f; v.alpha = 0f
            v.animate().alpha(1f).translationX(0f).setDuration(240).setInterpolator(DecelerateInterpolator()).start()
            if (mainView.visibility == View.VISIBLE)
                mainView.animate().alpha(0f).translationX(-dir * w / 10f).setDuration(200)
                    .withEndAction { mainView.visibility = View.GONE }.start()
        } else { mainView.visibility = View.GONE; mainView.alpha = 0f }
    }

    private fun openDetail(part: BodyPart, dir: Int, animate: Boolean = true) {
        selectedAspect = null
        selected = part
        presentDetail(buildDetail(part), dir, animate)
    }

    private fun openAspect(a: Kaya32Data.ElementAspect, dir: Int, animate: Boolean = true) {
        selected = null
        selectedAspect = a
        presentDetail(buildAspect(a), dir, animate)
    }

    private fun closeDetail() {
        val v = detailView ?: return
        selected = null; selectedAspect = null; detailView = null
        refreshMain()
        mainView.visibility = View.VISIBLE
        mainView.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        v.animate().alpha(0f).translationX(screenW() / 8f).setDuration(200)
            .withEndAction { screenBox.removeView(v) }.start()
    }

    /* ── главный экран ── */

    private fun buildMain(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val pad = dp(16f).toInt()
        col.setPadding(pad, dp(12f).toInt(), pad, 0)

        val flavor = hrow()
        flavor.addView(tv("VISM.XI // ANUSSATI.SYS", 9f, Cyber.DIM_CYAN, ls = 0.15f))
        flavor.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 1f))
        flavor.addView(tv("B.E. 2569", 9f, Cyber.DIM_AMBER, ls = 0.15f))
        col.put(flavor)

        col.put(GlitchTitleView(this, "KĀYAGATĀSATI", 26f), top = 8f)
        val sub = tv(L10n.s("sub"), 10f, alpha(Cyber.CYAN, 0.85f), ls = 0.08f)
        sub.typeface = L10n.body(); sub.maxLines = 2
        col.put(sub, top = 3f)

        col.put(langRow(), top = 10f)
        col.put(textSizeRow(), top = 7f)
        col.put(NeonButton(this).configure(L10n.s("text"), Cyber.VIOLET, fontSp = 10.5f) { openReader(false) }, top = 10f)

        val progress = PanelLayout(this, L10n.s("progress"), Cyber.AMBER, "${done.size}/32")
        progressCount = progress.trailingView!!
        segments = SegmentsView(this)
        progress.addView(segments, LinearLayout.LayoutParams(MATCH, dp(10f).toInt()))
        val prow = hrow()
        progressHint = tv(L10n.s("hint"), 9.5f, Cyber.DIM)
        progressHint.typeface = L10n.body()
        prow.addView(progressHint, LinearLayout.LayoutParams(0, WRAP, 1f))
        prow.addView(NeonButton(this).configure(L10n.s("rst"), Cyber.RED, compact = true, fontSp = 9.5f) { showResetDialog() },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8f).toInt() })
        progress.addView(prow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8f).toInt() })
        col.put(progress, top = 12f)

        val legend = hrow()
        legend.addView(GlyphView(this, Dhatu.PATHAVI), LinearLayout.LayoutParams(dp(13f).toInt(), dp(13f).toInt()))
        legend.addView(tv("PATHAVĪ · 20", 9f, Cyber.AMBER, ls = 0.1f),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(5f).toInt() })
        legend.addView(GlyphView(this, Dhatu.APO), LinearLayout.LayoutParams(dp(13f).toInt(), dp(13f).toInt()).apply { leftMargin = dp(14f).toInt() })
        legend.addView(tv("ĀPO · 12", 9f, Cyber.CYAN, ls = 0.1f),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(5f).toInt() })
        legend.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 1f))
        legend.addView(tv("VISM XI", 8.5f, Cyber.DIM))
        col.put(legend, top = 14f)

        Kaya32Data.groups.forEach { g -> col.put(groupBlock(g), top = if (g.num == 1) 12f else 14f) }
        col.put(aspectsBlock(), top = 16f)

        val div = View(this)
        div.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0x0023D7FF, 0x6623D7FF, 0x66FFA028, 0x00FFA028))
        col.put(div, h = dp(1f).toInt(), top = 16f)

        col.put(tv(L10n.s("quote"), 10f, Cyber.DIM_AMBER, italic = true), top = 10f)
        val ex = tv(L10n.s("explain"), 9.5f, Cyber.DIM)
        ex.typeface = L10n.body(); ex.setLineSpacing(dp(4f), 1f)
        col.put(ex, top = 3f)
        val attr = tv(L10n.s("attr"), 9f, Cyber.VIOLET)
        attr.typeface = L10n.body()
        attr.setOnClickListener { openReader(false) }
        col.put(attr, top = 8f)
        col.put(Space(this), h = dp(26f).toInt())

        return scrollScreen(col, Cyber.AMBER)
    }

    private fun groupBlock(g: PartGroup): View {
        val accent = g.parts.first().dhatu.color
        val block = LinearLayout(this); block.orientation = LinearLayout.VERTICAL
        val header = hrow()
        header.addView(badge("0${g.num}", accent, 9f))
        val names = LinearLayout(this); names.orientation = LinearLayout.VERTICAL
        val pali = tv(g.pali.uppercase(), 11f, accent, bold = true, ls = 0.12f)
        pali.maxLines = 1; pali.ellipsize = TextUtils.TruncateAt.END
        names.addView(pali)
        val gn = tv(Content.group(this, g.num), 9f, Cyber.DIM); gn.typeface = L10n.body()
        gn.maxLines = 2
        names.addView(gn)
        header.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(8f).toInt() })
        header.addView(tv("×${g.parts.size}", 10f, Cyber.DIM))
        block.put(header)

        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        g.parts.forEach { part ->
            val tile = TileView(this, part, accent, Content.name(this, part.id))
            tile.setOnClickListener { openDetail(part, 1) }
            tiles[part.id] = tile
            row.addView(tile, LinearLayout.LayoutParams(0, dp(48f).toInt(), 1f).apply {
                leftMargin = dp(3f).toInt(); rightMargin = dp(3f).toInt()
            })
        }
        block.put(row, top = 7f)
        block.alpha = 0f; block.translationY = dp(24f)
        block.post {
            block.animate().alpha(1f).translationY(0f).setStartDelay(50L * g.num)
                .setDuration(340).setInterpolator(DecelerateInterpolator()).start()
        }
        return block
    }

    private fun aspectsBlock(): View {
        val head = Content.aspectsHead()
        val block = LinearLayout(this); block.orientation = LinearLayout.VERTICAL
        val header = hrow()
        header.addView(badge("42", Cyber.VIOLET, 9f))
        val names = LinearLayout(this); names.orientation = LinearLayout.VERTICAL
        val t = tv(head.first, 11f, Cyber.VIOLET, bold = true, ls = 0.12f)
        t.typeface = L10n.body(); t.maxLines = 2; t.ellipsize = TextUtils.TruncateAt.END
        names.addView(t)
        val s = tv(head.second, 9f, Cyber.DIM); s.typeface = L10n.body(); s.maxLines = 2
        names.addView(s)
        header.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(8f).toInt() })
        header.addView(tv("×2", 10f, Cyber.DIM))
        block.put(header)

        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        Kaya32Data.aspects.forEach { a ->
            val acc = a.dhatu.color
            val tile = AspectTileView(this, a, acc, Content.aspect(this, a).name)
            tile.setOnClickListener { openAspect(a, 1) }
            row.addView(tile, LinearLayout.LayoutParams(0, dp(48f).toInt(), 1f).apply {
                leftMargin = dp(3f).toInt(); rightMargin = dp(3f).toInt()
            })
        }
        repeat(3) {
            row.addView(Space(this), LinearLayout.LayoutParams(0, dp(1f).toInt(), 1f).apply {
                leftMargin = dp(3f).toInt(); rightMargin = dp(3f).toInt()
            })
        }
        block.put(row, top = 7f)

        val why = tv(Content.aspectsNote(), 9f, Cyber.DIM)
        why.typeface = L10n.body(); why.setLineSpacing(dp(3f), 1f)
        block.put(why, top = 8f)

        block.alpha = 0f; block.translationY = dp(24f)
        block.post {
            block.animate().alpha(1f).translationY(0f).setStartDelay(380L)
                .setDuration(340).setInterpolator(DecelerateInterpolator()).start()
        }
        return block
    }

    /* ── карточка части ── */

    private fun buildDetail(part: BodyPart): View {
        val accent = part.dhatu.color
        val info = Content.part(this, part.id)
        val group = Kaya32Data.groups[part.group - 1]
        val pos = group.parts.indexOf(part) + 1
        val prev = Kaya32Data.parts[(part.index + 30) % 32]
        val next = Kaya32Data.parts[part.index % 32]

        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        val pad = dp(16f).toInt(); col.setPadding(pad, dp(10f).toInt(), pad, 0)

        val top = hrow()
        top.addView(NeonButton(this).configure(L10n.s("back"), Cyber.CYAN, compact = true, fontSp = 10.5f) { closeDetail() })
        top.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 0.2f))
        top.addView(tv("%02d/32".format(part.index), 10f, Cyber.DIM, ls = 0.15f).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 0.2f))
        top.addView(langChip())
        col.put(top)

        val card = PhotoCard(this, accent)
        val own = PartImages.load(this, part.id)
        val defId = if (own == null) resources.getIdentifier("part_${part.id}", "drawable", packageName) else 0
        val def = if (own == null && defId != 0) decodeSampled(defId) else null
        val shown = own ?: def
        if (shown != null) {
            card.setImage(shown, info.name)
        } else {
            card.addView(PhotoSlotView(this, part, accent), frame(MATCH, MATCH))
            card.setOnClickListener { pickPhoto(part.id) }
        }
        card.addView(SweepOverlay(this, accent), frame(MATCH, MATCH))
        card.addView(tv("SCAN.%02d".format(part.index), 8.5f, Cyber.CYAN, ls = 0.1f).apply {
            setBackgroundColor(alpha(Color.BLACK, 0.45f))
            setPadding(dp(5f).toInt(), dp(2f).toInt(), dp(5f).toInt(), dp(2f).toInt())
        }, frame(WRAP, WRAP, Gravity.TOP or Gravity.START).apply { setMargins(dp(12f).toInt(), dp(12f).toInt(), 0, 0) })
        card.addView(GlyphView(this, part.dhatu),
            frame(dp(20f).toInt(), dp(20f).toInt(), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(12f).toInt(), dp(12f).toInt(), 0) })

        val srcLabel = when {
            own != null -> L10n.s("src_custom")
            def != null -> L10n.s("src_default")
            else -> L10n.s("no_signal")
        }
        val srcColor = when {
            own != null -> Cyber.MINT
            def != null -> Cyber.DIM_AMBER
            else -> alpha(Cyber.RED, 0.9f)
        }
        card.addView(tv(srcLabel, 8.5f, srcColor, ls = 0.1f).apply {
            typeface = L10n.body(); maxLines = 1
            setBackgroundColor(alpha(Color.BLACK, 0.5f))
            setPadding(dp(6f).toInt(), dp(3f).toInt(), dp(6f).toInt(), dp(3f).toInt())
        }, frame(WRAP, WRAP, Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(12f).toInt(), 0, 0, dp(12f).toInt()) })

        val actions = LinearLayout(this); actions.orientation = LinearLayout.HORIZONTAL
        actions.gravity = Gravity.CENTER_VERTICAL
        actions.addView(NeonButton(this).configure(
            if (own != null) L10n.s("replace_photo") else L10n.s("add_photo"),
            if (own != null) Cyber.CYAN else Cyber.MINT,
            filled = own == null, compact = true, fontSp = 9f) { pickPhoto(part.id) })
        if (own != null) {
            actions.addView(NeonButton(this).configure(L10n.s("remove_photo"), Cyber.RED,
                compact = true, fontSp = 11f) { removePhoto(part) },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(6f).toInt() })
        }
        card.addView(actions, frame(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(12f).toInt(), dp(12f).toInt()) })
        col.put(card, top = 12f)

        if (shown == null) col.put(tv("res/drawable/part_${part.id}.jpg", 8.5f, Cyber.DIM_AMBER), top = 6f)

        val nav = LinearLayout(this); nav.orientation = LinearLayout.HORIZONTAL
        nav.addView(NeonButton(this).configure("‹ %02d · ${prev.pali}".format(prev.index), Cyber.CYAN, fontSp = 10.5f) { openDetail(prev, -1) },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(4f).toInt() })
        nav.addView(NeonButton(this).configure("%02d · ${next.pali} ›".format(next.index), Cyber.CYAN, fontSp = 10.5f) { openDetail(next, 1) },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(4f).toInt() })
        col.put(nav, top = 10f)

        col.put(nameRow(part.code, part.pali, info.name, accent), top = 14f)
        val gl = tv("${group.pali} · ${Content.group(this, group.num)} · $pos/${group.parts.size}", 9.5f, Cyber.DIM)
        gl.typeface = L10n.body(); gl.maxLines = 2
        col.put(gl, top = 4f)

        col.put(elementsPanel(part.dhatu), top = 14f)

        val origins = PanelLayout(this, L10n.s("origins"), Cyber.MAGENTA, "${part.origins.size}/4")
        val orow = LinearLayout(this); orow.orientation = LinearLayout.HORIZONTAL
        Samutthana.values().forEach { o ->
            orow.addView(originCell(o, o in part.origins),
                LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(3f).toInt(); rightMargin = dp(3f).toInt() })
        }
        origins.addView(orow, LinearLayout.LayoutParams(MATCH, WRAP))
        origins.addView(note(originSentence(part, info.name), 10.5f),
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10f).toInt() })
        col.put(origins, top = 12f)

        val vism = PanelLayout(this, L10n.s("tab_vism"), Cyber.AMBER, "§${info.sec}")
        if (info.rev) vism.addView(revBadge(), LinearLayout.LayoutParams(MATCH, WRAP))
        Content.fullText(this, part).forEachIndexed { i, t ->
            vism.addView(note(t, 12.5f), LinearLayout.LayoutParams(MATCH, WRAP).apply {
                topMargin = if (i == 0 && !info.rev) 0 else dp(8f).toInt()
            })
        }
        col.put(vism, top = 12f)

        val markBtn = NeonButton(this)
        fun refreshMark() {
            val d = part.id in done
            markBtn.configure(if (d) L10n.s("marked") else L10n.s("mark"),
                if (d) Cyber.MINT else Cyber.AMBER, filled = d, fontSp = 11f) { toggle(part.id); refreshMark() }
        }
        refreshMark()
        col.put(markBtn, top = 14f)
        col.put(Space(this), h = dp(28f).toInt())
        return scrollScreen(col, accent)
    }

    /* ── карточка стихии ── */

    private fun buildAspect(a: Kaya32Data.ElementAspect): View {
        val accent = a.dhatu.color
        val info = Content.aspect(this, a)
        val other = Kaya32Data.aspects.first { it.id != a.id }

        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        val pad = dp(16f).toInt(); col.setPadding(pad, dp(10f).toInt(), pad, 0)

        val top = hrow()
        top.addView(NeonButton(this).configure(L10n.s("back"), Cyber.CYAN, compact = true, fontSp = 10.5f) { closeDetail() })
        top.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 0.2f))
        top.addView(tv("§${a.sec}", 10f, Cyber.DIM, ls = 0.15f).apply {
            maxLines = 1; gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 0.2f))
        top.addView(langChip())
        col.put(top)

        val banner = PlateLayout(this)
        banner.orientation = LinearLayout.HORIZONTAL
        banner.gravity = Gravity.CENTER_VERTICAL
        banner.plateFill = alpha(accent, 0.09f)
        banner.plateBorder = alpha(accent, 0.6f)
        banner.plateCut = dp(12f); banner.plateGlow = 0.16f
        val bp = dp(14f).toInt(); banner.setPadding(bp, bp, bp, bp)
        banner.addView(GlyphView(this, a.dhatu), LinearLayout.LayoutParams(dp(40f).toInt(), dp(40f).toInt()))
        val bt = LinearLayout(this); bt.orientation = LinearLayout.VERTICAL
        val bn = tv(info.name.uppercase(), 15f, accent, bold = true, ls = 0.12f)
        bn.typeface = L10n.body(); bn.maxLines = 2
        bt.addView(bn)
        val bs = tv(info.sub, 9.5f, Cyber.BODY); bs.typeface = L10n.body(); bs.maxLines = 3
        bs.setLineSpacing(dp(3f), 1f)
        bt.addView(bs, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4f).toInt() })
        banner.addView(bt, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12f).toInt() })
        col.put(banner, top = 12f)

        col.put(nameRow(a.code, a.pali, info.name, accent), top = 14f)
        col.put(elementsPanel(a.dhatu), top = 14f)

        val chars = PanelLayout(this, info.charTitle, accent, null)
        val labelW = dp(104f * L10n.scale).toInt()
        info.traits.forEachIndexed { i, tr ->
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL
            val l = tv(tr.label, 9.5f, Cyber.DIM); l.typeface = L10n.body()
            l.setLineSpacing(dp(2f), 1f)
            r.addView(l, LinearLayout.LayoutParams(labelW, WRAP).apply { rightMargin = dp(6f).toInt() })
            val v = tv(tr.value, 11.5f, Cyber.BODY); v.typeface = L10n.body()
            v.setLineSpacing(dp(3f), 1f)
            r.addView(v, LinearLayout.LayoutParams(0, WRAP, 1f))
            chars.addView(r, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                topMargin = if (i == 0) 0 else dp(9f).toInt()
            })
        }
        col.put(chars, top = 12f)

        val kinds = PanelLayout(this, info.kindsTitle, accent, "${info.kinds.size}")
        info.kinds.forEachIndexed { i, k ->
            val row = PlateLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.plateFill = alpha(accent, 0.06f)
            row.plateBorder = alpha(accent, 0.28f)
            row.plateCut = dp(6f)
            val q = dp(9f).toInt(); row.setPadding(q, q, q, q)
            val left = LinearLayout(this); left.orientation = LinearLayout.VERTICAL
            val pn = tv(k.pali, 11f, accent, bold = true); pn.typeface = L10n.body()
            left.addView(pn)
            val gl = tv(k.gloss, 9.5f, Cyber.BODY); gl.typeface = L10n.body()
            gl.setLineSpacing(dp(3f), 1f)
            left.addView(gl, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(3f).toInt() })
            val mc = markColor(k.mark)
            val og = tv(k.origin, 8.5f, mc); og.typeface = L10n.body()
            left.addView(og, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(3f).toInt() })
            row.addView(left, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8f).toInt() })
            row.addView(badge(k.mark, mc, 12f))
            kinds.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                topMargin = if (i == 0) 0 else dp(7f).toInt()
            })
        }
        col.put(kinds, top = 12f)

        val vism = PanelLayout(this, L10n.s("tab_vism"), Cyber.AMBER, "§${a.sec}")
        if (info.paras.isEmpty()) {
            vism.addView(note(L10n.s("fallback"), 11f), LinearLayout.LayoutParams(MATCH, WRAP))
        } else {
            info.paras.forEachIndexed { i, t ->
                vism.addView(note(t, 12.5f), LinearLayout.LayoutParams(MATCH, WRAP).apply {
                    topMargin = if (i == 0) 0 else dp(8f).toInt()
                })
            }
        }
        col.put(vism, top = 12f)

        val otherName = Content.aspect(this, other).name
        col.put(NeonButton(this).configure("${other.pali} · $otherName ›", other.dhatu.color, fontSp = 11f) {
            openAspect(other, 1)
        }, top = 14f)
        col.put(Space(this), h = dp(28f).toInt())
        return scrollScreen(col, accent)
    }

    private fun markColor(mark: String): Int = when (mark) {
        "K" -> Cyber.MAGENTA
        "C" -> Cyber.VIOLET
        else -> Cyber.MINT
    }

    private fun nameRow(code: String, pali: String, name: String, accent: Int): View {
        val row = hrow()
        row.addView(PlateTextView(this).apply {
            text = code
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f); setTextColor(accent)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            plateFill = alpha(accent, 0.12f); plateBorder = accent; plateCut = dp(8f); plateGlow = 0.15f
            setPadding(dp(10f).toInt(), dp(6f).toInt(), dp(10f).toInt(), dp(6f).toInt())
        })
        val names = LinearLayout(this); names.orientation = LinearLayout.VERTICAL
        val pn = tv(pali, 23f, Cyber.WARM_WHITE, bold = true); pn.typeface = L10n.body()
        pn.maxLines = 2; pn.ellipsize = TextUtils.TruncateAt.END
        names.addView(pn)
        val rn = tv(name.uppercase(), 11f, alpha(accent, 0.85f), ls = 0.1f)
        rn.typeface = L10n.body(); rn.maxLines = 2
        names.addView(rn)
        row.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12f).toInt() })
        return row
    }

    private fun elementsPanel(lit: Dhatu): PanelLayout {
        val accent = lit.color
        val p = PanelLayout(this, L10n.s("elements"), accent, "${L10n.s("bahula")}: ${lit.pali.uppercase()}")
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        Dhatu.values().forEach { d ->
            row.addView(elementCell(d, d == lit),
                LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(3f).toInt(); rightMargin = dp(3f).toInt() })
        }
        p.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        p.addView(note(L10n.s("el_note"), 9f), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8f).toInt() })
        return p
    }

    private fun originSentence(part: BodyPart, name: String): String {
        val n = part.origins.size
        return when (L10n.lang) {
            "en" -> when (n) {
                4 -> "$name: arising from all four origins — kamma, citta, utu, āhāra."
                2 -> "$name: arising from temperature and mind only — utu + citta."
                else -> "$name: arising from temperature only — utu."
            }
            "si" -> when (n) {
                4 -> "$name: හේතු සතරෙන්ම හටගැනීම — කම්ම, සිත, උතු, ආහාර."
                2 -> "$name: උතු සහ සිතින් පමණක් හටගැනීම — උතු + චිත්ත."
                else -> "$name: උතුෙන් පමණක් හටගැනීම — උතු."
            }
            else -> when (n) {
                4 -> "$name: возникновение по всем четырём причинам — камма, читта, уту, āhāra."
                2 -> "$name: возникновение только от температуры и ума — уту + читта."
                else -> "$name: возникновение только от температуры — уту."
            }
        }
    }

    private fun revBadge(): PlateTextView = PlateTextView(this).apply {
        text = "⚑  ${L10n.s("rev")}"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f); setTextColor(Cyber.AMBER)
        typeface = L10n.body(); includeFontPadding = false
        plateFill = alpha(Cyber.AMBER, 0.10f); plateBorder = alpha(Cyber.AMBER, 0.6f); plateCut = dp(6f)
        val p = dp(8f).toInt(); setPadding(p, p, p, p)
    }

    private fun note(t: String, sp: Float): TextView {
        val v = tv(t, L10n.size(sp), Cyber.BODY)
        v.typeface = L10n.body(); v.setLineSpacing(L10n.gap(this), 1f)
        return v
    }

    private fun elementCell(d: Dhatu, lit: Boolean): PlateLayout {
        val c = PlateLayout(this); c.gravity = Gravity.CENTER_HORIZONTAL
        c.plateFill = if (lit) alpha(d.color, 0.12f) else alpha(Cyber.PLATE_DARK, 0.40f)
        c.plateBorder = if (lit) d.color else alpha(Cyber.DIM, 0.14f)
        c.plateCut = dp(6f); c.plateGlow = if (lit) 0.22f else 0f
        c.setPadding(0, dp(8f).toInt(), 0, dp(8f).toInt())
        c.addView(GlyphView(this, d, lit).apply { if (!lit) alpha = 0.38f },
            LinearLayout.LayoutParams(dp(24f).toInt(), dp(24f).toInt()))
        val pn = tv(d.pali.uppercase(), 9.5f, if (lit) d.color else alpha(Cyber.DIM, 0.42f), bold = lit)
        pn.maxLines = 1; pn.ellipsize = TextUtils.TruncateAt.END
        c.addView(pn, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(5f).toInt() })
        val n = tv(Content.elName(d), 8.5f, if (lit) Cyber.BODY else alpha(Cyber.DIM, 0.30f))
        n.typeface = L10n.body(); n.maxLines = 1; n.ellipsize = TextUtils.TruncateAt.END
        c.addView(n)
        val s = tv(if (lit) L10n.s("predom") else L10n.s("present"), 7f,
            if (lit) alpha(d.color, 0.85f) else alpha(Cyber.DIM, 0.26f))
        s.typeface = L10n.body(); s.maxLines = 1; s.ellipsize = TextUtils.TruncateAt.END
        c.addView(s, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(2f).toInt() })
        return c
    }

    private fun originCell(o: Samutthana, on: Boolean): PlateLayout {
        val c = PlateLayout(this); c.gravity = Gravity.CENTER_HORIZONTAL
        c.plateFill = if (on) alpha(o.color, 0.10f) else Cyber.PLATE_DARK
        c.plateBorder = if (on) alpha(o.color, 0.85f) else alpha(Cyber.DIM, 0.3f)
        c.plateCut = dp(6f); c.plateGlow = if (on) 0.15f else 0f
        c.setPadding(0, dp(8f).toInt(), 0, dp(8f).toInt())
        c.addView(tv(o.letter, 15f, if (on) o.color else alpha(Cyber.DIM, 0.5f), bold = true))
        val pn = tv(o.pali.uppercase(), 9f, if (on) o.color else Cyber.DIM)
        pn.maxLines = 1; pn.ellipsize = TextUtils.TruncateAt.END
        c.addView(pn, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(3f).toInt() })
        val n = tv(Content.orName(o), 8.5f, if (on) Cyber.BODY else alpha(Cyber.DIM, 0.6f))
        n.typeface = L10n.body(); n.maxLines = 1; n.ellipsize = TextUtils.TruncateAt.END
        c.addView(n)
        val h = tv(if (on) Content.orHint(o) else "—", 7.5f, if (on) alpha(o.color, 0.75f) else alpha(Cyber.DIM, 0.5f))
        h.typeface = L10n.body(); h.maxLines = 1; h.ellipsize = TextUtils.TruncateAt.END
        c.addView(h)
        return c
    }

    private fun badge(t: String, accent: Int, sp: Float): PlateTextView = PlateTextView(this).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); setTextColor(accent)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        plateFill = alpha(accent, 0.12f); plateBorder = alpha(accent, 0.7f); plateCut = dp(4f)
        setPadding(dp(6f).toInt(), dp(3f).toInt(), dp(6f).toInt(), dp(3f).toInt())
    }

    /* ── диалог подтверждения ── */

    private fun confirmDialog(title: String, body: String, okLabel: String, action: () -> Unit) {
        val box = PlateLayout(this)
        box.plateFill = 0xFF0B1322.toInt(); box.plateBorder = alpha(Cyber.AMBER, 0.6f); box.plateCut = dp(12f)
        val pad = dp(18f).toInt(); box.setPadding(pad, pad, pad, pad); box.minimumWidth = dp(300f).toInt()
        box.addView(tv(title, 14f, Cyber.AMBER, bold = true, ls = 0.1f).apply { typeface = L10n.body() })
        box.addView(note(body, 12f), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10f).toInt() })
        val dialog = AlertDialog.Builder(this).setView(box).create()
        val row = hrow()
        row.addView(Space(this), LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(NeonButton(this).configure(L10n.s("cancel"), Cyber.CYAN, compact = true, fontSp = 10.5f) { dialog.dismiss() })
        row.addView(NeonButton(this).configure(okLabel, Cyber.RED, compact = true, fontSp = 10.5f) {
            action(); dialog.dismiss()
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8f).toInt() })
        box.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16f).toInt() })
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
    }

    private fun showResetDialog() {
        confirmDialog(L10n.s("reset"), L10n.s("reset_body"), L10n.s("confirm")) {
            done.clear(); persist(); refreshMain()
        }
    }

    /* ── общее ── */

    private fun scrollScreen(content: LinearLayout, accent: Int): View {
        val sv = ScrollView(this)
        sv.id = View.generateViewId()
        sv.isVerticalScrollBarEnabled = false
        sv.overScrollMode = View.OVER_SCROLL_NEVER
        sv.addView(content, android.view.ViewGroup.LayoutParams(MATCH, WRAP))
        val screen = FrameLayout(this)
        screen.addView(sv, frame(MATCH, MATCH))
        val sb = ScrollbarView(this, sv); sb.color = accent
        screen.addView(sb, frame(dp(5f).toInt(), MATCH, Gravity.END).apply { topMargin = dp(4f).toInt(); bottomMargin = dp(4f).toInt() })
        return screen
    }

    private fun hrow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    }

    private fun frame(w: Int, h: Int, g: Int = Gravity.NO_GRAVITY) = FrameLayout.LayoutParams(w, h, g)

    private fun LinearLayout.put(v: View, w: Int = MATCH, h: Int = WRAP, weight: Float = 0f, top: Float = 0f): View {
        addView(v, LinearLayout.LayoutParams(w, h, weight).apply { topMargin = dp(top).toInt() }); return v
    }

    private fun decodeSampled(resId: Int): Bitmap? {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, resId, b)
        var s = 1
        while (b.outWidth / (s * 2) >= 1200 && b.outHeight / (s * 2) >= 1200) s *= 2
        // inScaled = false: иначе картинка из drawable/ растягивается под плотность экрана (×3 и больше),
        // и битмап превышает предел, который Canvas может нарисовать
        return BitmapFactory.decodeResource(resources, resId,
            BitmapFactory.Options().apply { inSampleSize = s; inScaled = false })
    }
}
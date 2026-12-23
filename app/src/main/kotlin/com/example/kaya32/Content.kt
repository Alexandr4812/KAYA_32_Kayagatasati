package com.example.kaya32

import android.content.Context
import org.json.JSONObject

/** Тексты: parts_<lang>.json (введение + 32 части) и method_<lang>.json (§§306–360). */
object Content {

    class Part(
        val name: String, val note: String, val sec: String,
        val paras: List<String>, val tail: String?, val rev: Boolean
    )

    class Preface(
        val title: String, val paras: List<String>, val credits: List<String>,
        val license: String, val contact: String
    )

    class Chapter(val chip: String, val title: String, val blocks: List<Block>, val ru: Boolean, val rev: Boolean)
    class Block(val head: String?, val paras: List<String>, val rev: Boolean)

    private var cache: Pair<String, JSONObject>? = null
    private var methodCache: Pair<String, JSONObject>? = null
    private var methodFallback = false

    private fun raw(ctx: Context, name: String): JSONObject? {
        val id = ctx.resources.getIdentifier(name, "raw", ctx.packageName)
        if (id == 0) return null
        return JSONObject(ctx.resources.openRawResource(id).bufferedReader().use { it.readText() })
    }

    private fun doc(ctx: Context): JSONObject {
        cache?.let { if (it.first == L10n.lang) return it.second }
        val j = raw(ctx, "parts_${L10n.lang}") ?: raw(ctx, "parts_ru")!!
        cache = Pair(L10n.lang, j)
        return j
    }

    fun part(ctx: Context, id: String): Part {
        val o = doc(ctx).optJSONObject("parts")?.optJSONObject(id)
            ?: return Part(id, "", "", emptyList(), null, false)
        val list = mutableListOf<String>()
        val a = o.optJSONArray("p")
        if (a != null) for (i in 0 until a.length()) list.add(a.getString(i))
        return Part(
            o.optString("name", id), o.optString("note", ""), o.optString("n", ""),
            list, o.optString("tail", "").takeIf { it.isNotEmpty() }, o.optBoolean("rev", false)
        )
    }

    fun name(ctx: Context, id: String) = part(ctx, id).name
    fun group(ctx: Context, n: Int): String =
        doc(ctx).optJSONObject("groups")?.optString(n.toString(), "") ?: ""

    fun elName(d: Dhatu) = L10n.s(
        when (d) { Dhatu.PATHAVI -> "el_earth"; Dhatu.APO -> "el_water"; Dhatu.TEJO -> "el_fire"; else -> "el_air" }
    )

    fun orName(o: Samutthana) = L10n.s(
        when (o) { Samutthana.KAMMA -> "o_kamma"; Samutthana.CITTA -> "o_citta"; Samutthana.UTU -> "o_utu"; else -> "o_ahara" }
    )

    fun orHint(o: Samutthana) = L10n.s(
        when (o) { Samutthana.KAMMA -> "h_kamma"; Samutthana.CITTA -> "h_citta"; Samutthana.UTU -> "h_utu"; else -> "h_ahara" }
    )

    fun fullText(ctx: Context, p: BodyPart): List<String> {
        val d = doc(ctx)
        val info = part(ctx, p.id)
        val f = d.optJSONObject("formula")
        val out = mutableListOf<String>()
        out.addAll(info.paras)
        f?.optString("mutual")?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        val tail = info.tail ?: f?.optString(if (p.dhatu == Dhatu.PATHAVI) "earth" else "water") ?: ""
        if (tail.isNotEmpty()) out.add(tail.replace("{n}", info.name))
        return out
    }

    fun preface(ctx: Context): Preface {
        val o = doc(ctx).optJSONObject("preface") ?: return Preface("", emptyList(), emptyList(), "", "")
        val ps = mutableListOf<String>(); val cr = mutableListOf<String>()
        o.optJSONArray("paras")?.let { for (i in 0 until it.length()) ps.add(it.getString(i)) }
        o.optJSONArray("credits")?.let { for (i in 0 until it.length()) cr.add(it.getString(i)) }
        return Preface(o.optString("title", ""), ps, cr, o.optString("license", ""), o.optString("contact", ""))
    }

    fun revCount(ctx: Context): Int {
        val o = doc(ctx).optJSONObject("parts") ?: return 0
        var n = 0
        o.keys().forEach { if (o.optJSONObject(it)?.optBoolean("rev") == true) n++ }
        return n
    }

    private fun method(ctx: Context): JSONObject? {
        methodCache?.let { if (it.first == L10n.lang) return it.second }
        val own = raw(ctx, "method_${L10n.lang}")
        methodFallback = own == null
        val j = own ?: raw(ctx, "method_ru") ?: raw(ctx, "intro_ru")
        if (j != null) methodCache = Pair(L10n.lang, j)
        return j
    }

    private fun blocksOf(c: JSONObject): List<Block> {
        val out = mutableListOf<Block>()
        val pa = c.optJSONArray("paras") ?: return out
        val acc = mutableListOf<String>()
        for (j in 0 until pa.length()) {
            val p = pa.getJSONObject(j)
            val items = p.optJSONArray("items")
            when {
                items != null && p.optString("kind") == "verse" -> {
                    if (acc.isNotEmpty()) { out.add(Block(null, ArrayList(acc), false)); acc.clear() }
                    val v = mutableListOf<String>()
                    for (k in 0 until items.length()) v.add(items.getString(k))
                    out.add(Block(null, listOf(v.joinToString("\n")), false))
                }
                items != null -> { for (k in 0 until items.length()) acc.add(items.getString(k)) }
                else -> {
                    val n = p.optString("n", "")
                    val t = p.optString("t", "")
                    acc.add(if (n.isNotEmpty()) "§ $n. $t" else t)
                }
            }
        }
        if (acc.isNotEmpty()) out.add(Block(null, acc, false))
        return out
    }

    /** Читалка: введение → метод (§§306–360) → шесть групп частей (§§311–342). */
    fun chapters(ctx: Context): List<Chapter> {
        val out = mutableListOf<Chapter>()
        val pre = preface(ctx)
        val preBlocks = mutableListOf(Block(null, pre.paras, false))
        if (pre.credits.isNotEmpty()) preBlocks.add(Block(L10n.s("authors"), pre.credits, false))
        if (pre.license.isNotEmpty()) preBlocks.add(Block(L10n.s("license"), listOf(pre.license), false))
        if (pre.contact.isNotEmpty()) preBlocks.add(Block(L10n.s("contact"), listOf(pre.contact), false))
        preBlocks.add(Block(L10n.s("status"), listOf(L10n.s("status_body"),
            "${L10n.s("rev_count")}: ${revCount(ctx)}"), false))
        out.add(Chapter("0", pre.title.ifEmpty { L10n.s("preface") }, preBlocks, false, false))

        val m = method(ctx)
        val fb = methodFallback
        m?.optJSONArray("chapters")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                out.add(Chapter(c.optString("chip", "§"), c.optString("title", ""), blocksOf(c), fb, c.optBoolean("rev", false)))
            }
        }

        Kaya32Data.groups.forEach { g ->
            val blocks = mutableListOf<Block>()
            var rev = false
            g.parts.forEach { p ->
                val info = part(ctx, p.id)
                if (info.rev) rev = true
                blocks.add(Block("${p.code.uppercase()} · ${p.pali} · ${info.name} · §${info.sec}", fullText(ctx, p), info.rev))
            }
            out.add(Chapter("G${g.num}", "${g.pali} — ${group(ctx, g.num)}", blocks, false, rev))
        }
        return out
    }
}
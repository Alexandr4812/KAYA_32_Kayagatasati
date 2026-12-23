package com.example.kaya32

import android.content.Context
import org.json.JSONObject

/**
 * Введение хранится в res/raw/intro_<lang>.json.
 * Сейчас есть intro_ru.json; для сингальского достаточно добавить intro_si.json
 * и записать в настройки "lang" = "si" — загрузчик сам возьмёт нужный файл,
 * а при его отсутствии вернётся к русскому.
 */

data class IntroPara(
    val n: String? = null,          // номер параграфа (§)
    val text: String = "",
    val kind: String = "text",      // text | note | list | verse
    val items: List<String> = emptyList(),
    val el: String? = null          // pathavi | apo | tejo | vayo — подсветка элементом
)

data class IntroChapter(
    val id: String,
    val chip: String,               // короткая подпись кнопки
    val title: String,
    val paras: List<IntroPara>
)

data class IntroDoc(val title: String, val source: String, val chapters: List<IntroChapter>)

object Intro {
    private var cached: IntroDoc? = null
    private var cachedLang: String? = null

    fun load(ctx: Context): IntroDoc {
        val lang = ctx.getSharedPreferences("kaya32", Context.MODE_PRIVATE)
            .getString("lang", "ru") ?: "ru"
        cached?.let { if (cachedLang == lang) return it }

        val byLang = ctx.resources.getIdentifier("intro_$lang", "raw", ctx.packageName)
        val resId = if (byLang != 0) byLang
        else ctx.resources.getIdentifier("intro_ru", "raw", ctx.packageName)
        val raw = ctx.resources.openRawResource(resId).bufferedReader().use { it.readText() }
        val root = JSONObject(raw)

        val chapters = mutableListOf<IntroChapter>()
        val chArr = root.getJSONArray("chapters")
        for (i in 0 until chArr.length()) {
            val c = chArr.getJSONObject(i)
            val paras = mutableListOf<IntroPara>()
            val pArr = c.getJSONArray("paras")
            for (j in 0 until pArr.length()) {
                val p = pArr.getJSONObject(j)
                val items = mutableListOf<String>()
                val arr = p.optJSONArray("items")
                if (arr != null) for (k in 0 until arr.length()) items.add(arr.getString(k))
                paras.add(
                    IntroPara(
                        n = p.optString("n", "").takeIf { it.isNotEmpty() },
                        text = p.optString("t", ""),
                        kind = p.optString("kind", "text"),
                        items = items,
                        el = p.optString("el", "").takeIf { it.isNotEmpty() }
                    )
                )
            }
            chapters.add(IntroChapter(c.getString("id"), c.getString("chip"), c.getString("title"), paras))
        }
        val doc = IntroDoc(root.getString("title"), root.optString("source", ""), chapters)
        cached = doc
        cachedLang = lang
        return doc
    }
}
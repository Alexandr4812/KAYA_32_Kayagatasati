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
    /** Читалка: введение → вступление к практике → метод → шесть групп частей. */
    fun chapters(ctx: Context): List<Chapter> {
        val out = mutableListOf<Chapter>()
        val pre = preface(ctx)

        /* ── Глава 0: «Введение» — только о приложении, авторах, лицензии ── */
        val introBlocks = mutableListOf<Block>()
        val metaParas = if (pre.paras.size > 1) pre.paras.drop(1) else emptyList()
        if (metaParas.isNotEmpty()) introBlocks.add(Block(null, metaParas, false))
        if (pre.credits.isNotEmpty()) introBlocks.add(Block(L10n.s("authors"), pre.credits, false))
        if (pre.license.isNotEmpty()) introBlocks.add(Block(L10n.s("license"), listOf(pre.license), false))
        if (pre.contact.isNotEmpty()) introBlocks.add(Block(L10n.s("contact"), listOf(pre.contact), false))
        val review = when (L10n.lang) {
            "en" -> "The Sinhala and English translation texts are taken from OpenTipitaka and have not been verified. We are awaiting proof-reading by native speakers of English and Sinhala. Please send any remarks on the translation to the email given above."
            "si" -> "සිංහල හා ඉංග්‍රීසි පරිවර්තන පාඨ OpenTipitaka වෙතින් ලබාගත් ඒවා වන අතර, ඒවා තවම පරීක්ෂා කර නැත. ඉංග්‍රීසි හා සිංහල මව් භාෂිකයන්ගේ නැවත කියවීම අපේක්ෂාවෙන් සිටිමු. පරිවර්තනය පිළිබඳ යෝජනා හා නිවැරදි කිරීම් ඉහත දැක්වූ විද්‍යුත් තැපෑලට එවන්න."
            else -> "Текст перевода на сингальский и английский взят из OpenTipitaka и не проверялся. Ожидаем вычитки носителей английского и сингальского языков. Замечания по переводу присылайте на почту, указанную выше."
        }
        introBlocks.add(Block(L10n.s("status"), listOf(L10n.s("status_body"), review,
            "${L10n.s("rev_count")}: ${revCount(ctx)}"), false))
        out.add(Chapter("0", L10n.s("preface"), introBlocks, false, false))

        /* ── Первый параграф — начало самой практики, отдельная глава ── */
        if (pre.paras.isNotEmpty()) {
            val practiceTitle = when (L10n.lang) {
                "en" -> "The practice of contemplation of the elements by means of the 32 parts of the body"
                "si" -> "කාය කොටස් 32 ඇසුරෙන් ධාතු මෙනෙහි කිරීමේ භාවනාව"
                else -> "Практика созерцания элементов материи посредством 32 частей тела"
            }
            out.add(Chapter("▸", practiceTitle,
                listOf(Block(null, listOf(pre.paras.first()), false)), false, false))
        }

        /* ── Метод (§§306–360) ── */
        val m = method(ctx)
        val fb = methodFallback
        m?.optJSONArray("chapters")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                out.add(Chapter(c.optString("chip", "§"), c.optString("title", ""),
                    blocksOf(c), fb, c.optBoolean("rev", false)))
            }
        }

        /* ── Шесть групп частей тела (§§311–342) ── */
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
    class Book(val id: String, val label: String, val title: String, val chapters: List<Chapter>)

    /** Два раздела читалки: самадхи (введение + метод + части) и випассана. */
    fun books(ctx: Context): List<Book> {
        val l1 = when (L10n.lang) { "en" -> "I · SAMĀDHI"; "si" -> "I · සමාධි"; else -> "I · САМАДХИ" }
        val t1 = when (L10n.lang) {
            "en" -> "Determination of the four elements · Vism XI §§306–360"
            "si" -> "චතුධාතු වවත්ථානය · විසුද්ධිමග්ග XI §§306–360"
            else -> "Определение четырёх элементов · Vism XI §§306–360"
        }
        val l2 = when (L10n.lang) { "en" -> "II · VIPASSANĀ"; "si" -> "II · විපස්සනා"; else -> "II · ВИПАССАНА" }
        val out = mutableListOf(Book("samadhi", l1, t1, chapters(ctx)))

        val own = raw(ctx, "vipassana_${L10n.lang}")
        val v = own ?: raw(ctx, "vipassana_ru")
        if (v != null) {
            val fb = own == null
            val list = mutableListOf<Chapter>()
            val arr = v.optJSONArray("chapters")
            if (arr != null) for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                list.add(Chapter(c.optString("chip", "§"), c.optString("title", ""),
                    blocksOf(c), fb, c.optBoolean("rev", false)))
            }
            out.add(Book("vipassana", l2, v.optString("title", ""), list))
        }
        return out
    }
    class Kind(val pali: String, val gloss: String, val mark: String, val origin: String)
    class Trait(val label: String, val value: String)
    class AspectInfo(
        val name: String, val sub: String, val charTitle: String, val kindsTitle: String,
        val traits: List<Trait>, val kinds: List<Kind>, val paras: List<String>
    )

    fun aspectsHead(): Pair<String, String> = when (L10n.lang) {
        "en" -> "FIRE AND WIND" to "32 parts + 4 fires + 6 winds = 42 aspects"
        "si" -> "තේජෝ හා වායෝ" to "කොටස් 32 + තේජෝ 4 + වායෝ 6 = ආකාර 42"
        else -> "СТИХИИ ОГНЯ И ВЕТРА" to "32 части + 4 огня + 6 ветров = 42 аспекта"
    }

    /** Почему в сетке отдельные плашки только для двух махабхут из четырёх. */
    fun aspectsNote(): String = when (L10n.lang) {
        "en" -> "Only fire and wind are set apart in the grid: earth and water are already given by the 32 parts (20 + 12), while these two mahābhūtas are taken as additional aspects to the 32 body parts."
        "si" -> "ජාලකයේ වෙනම දක්වා ඇත්තේ තේජෝ හා වායෝ පමණි: පඨවි හා ආපෝ දැනටමත් කොටස් 32න් (20 + 12) දැක්වෙන අතර, මෙම මහාභූත දෙක කාය කොටස් 32ට අමතර ආකාර ලෙස ගැනේ."
        else -> "В сетке отдельно вынесены только огонь и ветер: земля и вода уже даны 32 частями (20 + 12), а эти две махабхуты берутся как дополнительные аспекты к 32 частям тела."
    }

    /** Канонический текст §343 (огонь) или §344 (ветер) прямо из method_<lang>.json. */
    private fun aspectParas(ctx: Context, sec: String): List<String> {
        val arr = method(ctx)?.optJSONArray("chapters") ?: return emptyList()
        for (i in 0 until arr.length()) {
            val c = arr.getJSONObject(i)
            if (!c.optString("chip").contains("343")) continue
            val pa = c.optJSONArray("paras") ?: return emptyList()
            val fire = mutableListOf<String>()
            val wind = mutableListOf<String>()
            var side = 0
            for (j in 0 until pa.length()) {
                val p = pa.getJSONObject(j)
                val n = p.optString("n", "")
                if (n == "344") side = 1
                val t = p.optString("t", "")
                if (t.isEmpty()) continue
                val line = if (n.isNotEmpty()) "§ $n. $t" else t
                if (side == 0) fire.add(line) else wind.add(line)
            }
            return if (sec == "343") fire else wind
        }
        return emptyList()
    }

    fun aspect(ctx: Context, a: Kaya32Data.ElementAspect): AspectInfo {
        val paras = aspectParas(ctx, a.sec)
        if (a.dhatu == Dhatu.TEJO) {
            return when (L10n.lang) {
                "en" -> AspectInfo("Fire", "Four kinds of fire in the body",
                    "CHARACTERISTICS // §350", "KINDS // §306, §351",
                    listOf(Trait("Characteristic", "heat (uṇhatta)"),
                        Trait("Function", "ripening (paripācana)"),
                        Trait("Manifestation", "providing softness (maddavānuppadāna)")),
                    listOf(
                        Kind("santappana-tejo", "warms the body", "4", "four origins"),
                        Kind("jīraṇa-tejo", "ages the body", "4", "four origins"),
                        Kind("ḍāha-tejo", "burns the body", "4", "four origins"),
                        Kind("pācaka-tejo", "digests what is eaten, drunk, chewed and tasted", "K", "kamma only")
                    ), paras)
                "si" -> AspectInfo("ගිනි", "ශරීරයේ තේජෝ වර්ග සතර",
                    "ලක්ෂණාදි // §350", "වර්ග // §306, §351",
                    listOf(Trait("ලක්ෂණය", "උණුසුම් බව (uṇhatta)"),
                        Trait("කෘත්‍යය (රස)", "පැසවීම (paripācana)"),
                        Trait("පච්චුපට්ඨාන", "මෘදු බව ලබා දීම (maddavānuppadāna)")),
                    listOf(
                        Kind("සන්තප්පන තේජෝ", "ශරීරය තැවීම", "4", "හේතු සතර"),
                        Kind("ජීරණ තේජෝ", "ශරීරය දිරාපත් කිරීම", "4", "හේතු සතර"),
                        Kind("දාහ තේජෝ", "ශරීරය දැවීම", "4", "හේතු සතර"),
                        Kind("පාචක තේජෝ", "කෑ-බී-සැපූ-රස බැලූ දෑ දිරවීම", "K", "කම්මයෙන් පමණි")
                    ), paras)
                else -> AspectInfo("Огонь", "Четыре вида огня в теле",
                    "ХАРАКТЕРИСТИКИ // §350", "ВИДЫ // §306, §351",
                    listOf(Trait("Характеристика", "тепло (uṇhatta)"),
                        Trait("Функция", "созревание (paripācana)"),
                        Trait("Проявление", "придание мягкости (maddavānuppadāna)")),
                    listOf(
                        Kind("santappana-tejo", "согревает тело", "4", "четыре причины"),
                        Kind("jīraṇa-tejo", "старит тело", "4", "четыре причины"),
                        Kind("ḍāha-tejo", "сжигает тело", "4", "четыре причины"),
                        Kind("pācaka-tejo", "переваривает съеденное, выпитое, разжёванное и вкушённое", "K", "только камма")
                    ), paras)
            }
        }
        return when (L10n.lang) {
            "en" -> AspectInfo("Wind", "Six kinds of wind in the body",
                "CHARACTERISTICS // §350", "KINDS // §306, §351",
                listOf(Trait("Characteristic", "supporting (vitthambhana)"),
                    Trait("Function", "impelling (samudīraṇa)"),
                    Trait("Manifestation", "conveying forward (abhinīhāra)")),
                listOf(
                    Kind("uddhaṅgamā vātā", "upward-moving: belching, hiccup", "4", "four origins"),
                    Kind("adhogamā vātā", "downward-moving: feces, urine", "4", "four origins"),
                    Kind("kucchisayā vātā", "in the belly, outside the bowels", "4", "four origins"),
                    Kind("koṭṭhāsayā vātā", "inside the bowels", "4", "four origins"),
                    Kind("aṅgamaṅgānusārino vātā", "through all limbs: bending, stretching", "4", "four origins"),
                    Kind("assāsa-passāsa", "in-breath and out-breath", "C", "mind only")
                ), paras)
            "si" -> AspectInfo("සුළං", "ශරීරයේ වායෝ වර්ග හය",
                "ලක්ෂණාදි // §350", "වර්ග // §306, §351",
                listOf(Trait("ලක්ෂණය", "දරා සිටීම (vitthambhana)"),
                    Trait("කෘත්‍යය (රස)", "චලනය කිරීම (samudīraṇa)"),
                    Trait("පච්චුපට්ඨාන", "ඉදිරියට ගෙනයාම (abhinīhāra)")),
                listOf(
                    Kind("උද්ධංගම වාතා", "උඩුකුරු: උද්ගාර, ඉක්කාව", "4", "හේතු සතර"),
                    Kind("අධෝගම වාතා", "යටිකුරු: මළ, මුත්‍රා", "4", "හේතු සතර"),
                    Kind("කුච්ඡිසය වාතා", "කුස තුළ, අතුණුබහන්ගෙන් පිටත", "4", "හේතු සතර"),
                    Kind("කොට්ඨාසය වාතා", "අතුණුබහන් ඇතුළත", "4", "හේතු සතර"),
                    Kind("අංගමංගානුසාරී වාතා", "සියලු අඟපසඟ පුරා: නැමීම, දිග හැරීම", "4", "හේතු සතර"),
                    Kind("ආශ්වාස ප්‍රශ්වාස", "ඇතුළට හා පිටතට යන වාතය", "C", "සිතින් පමණි")
                ), paras)
            else -> AspectInfo("Ветер", "Шесть видов ветра в теле",
                "ХАРАКТЕРИСТИКИ // §350", "ВИДЫ // §306, §351",
                listOf(Trait("Характеристика", "поддержание (vitthambhana)"),
                    Trait("Функция", "приведение в движение (samudīraṇa)"),
                    Trait("Проявление", "перемещение (abhinīhāra)")),
                listOf(
                    Kind("uddhaṅgamā vātā", "восходящие: отрыжка, икота", "4", "четыре причины"),
                    Kind("adhogamā vātā", "нисходящие: кал, моча", "4", "четыре причины"),
                    Kind("kucchisayā vātā", "в брюшной полости вне кишок", "4", "четыре причины"),
                    Kind("koṭṭhāsayā vātā", "внутри кишок", "4", "четыре причины"),
                    Kind("aṅgamaṅgānusārino vātā", "по всем членам тела: сгибание, разгибание", "4", "четыре причины"),
                    Kind("assāsa-passāsa", "вдох и выдох", "C", "только ум")
                ), paras)
        }
    }
}
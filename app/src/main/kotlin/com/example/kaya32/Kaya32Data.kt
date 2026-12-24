package com.example.kaya32

import com.example.kaya32.Dhatu.*
import com.example.kaya32.Samutthana.*

/**
 * Порядок и группы — Висуддхимагга VIII. Преобладание — XI §§345–346.
 * Причины — XI §351: 4 части только уту; 4 части уту+читта; остальные 24 — четыре.
 * Названия, заметки и канонические тексты — в parts_<lang>.json.
 */

enum class Dhatu(val pali: String) { PATHAVI("pathavī"), APO("āpo"), TEJO("tejo"), VAYO("vāyo") }

enum class Samutthana(val pali: String, val letter: String) {
    KAMMA("kamma", "K"), CITTA("citta", "C"), UTU("utu", "U"), AHARA("āhāra", "Ā")
}

data class BodyPart(
    val index: Int, val id: String, val pali: String, val group: Int,
    val dhatu: Dhatu, val origins: Set<Samutthana>, val code: String = pali.take(2)
)

data class PartGroup(val num: Int, val pali: String, val parts: List<BodyPart> = emptyList())

object Kaya32Data {
    private val KCUA = setOf(KAMMA, CITTA, UTU, AHARA)
    private val CU = setOf(CITTA, UTU)
    private val U = setOf(UTU)

    private fun p(id: String, pali: String, g: Int, d: Dhatu, o: Set<Samutthana>) =
        BodyPart(0, id, pali, g, d, o)

    val parts: List<BodyPart> = listOf(
        p("kesa", "kesā", 1, PATHAVI, KCUA),
        p("loma", "lomā", 1, PATHAVI, KCUA),
        p("nakha", "nakhā", 1, PATHAVI, KCUA),
        p("danta", "dantā", 1, PATHAVI, KCUA),
        p("taco", "taco", 1, PATHAVI, KCUA),
        p("mamsa", "maṃsaṃ", 2, PATHAVI, KCUA),
        p("naharu", "nahāru", 2, PATHAVI, KCUA),
        p("atthi", "aṭṭhi", 2, PATHAVI, KCUA),
        p("atthiminjam", "aṭṭhimiñjaṃ", 2, PATHAVI, KCUA),
        p("vakkam", "vakkaṃ", 2, PATHAVI, KCUA),
        p("hadayam", "hadayaṃ", 3, PATHAVI, KCUA),
        p("yakanam", "yakanaṃ", 3, PATHAVI, KCUA),
        p("kilomakam", "kilomakaṃ", 3, PATHAVI, KCUA),
        p("pihakam", "pihakaṃ", 3, PATHAVI, KCUA),
        p("papphasam", "papphāsaṃ", 3, PATHAVI, KCUA),
        p("antam", "antaṃ", 4, PATHAVI, KCUA),
        p("antagunam", "antaguṇaṃ", 4, PATHAVI, KCUA),
        p("udariyam", "udariyaṃ", 4, PATHAVI, U),
        p("karisam", "karīsaṃ", 4, PATHAVI, U),
        p("matthalungam", "matthaluṅgaṃ", 4, PATHAVI, KCUA),
        p("pittam", "pittaṃ", 5, APO, KCUA),
        p("semham", "semhaṃ", 5, APO, KCUA),
        p("pubbo", "pubbo", 5, APO, U),
        p("lohitam", "lohitaṃ", 5, APO, KCUA),
        p("sedo", "sedo", 5, APO, CU),
        p("medo", "medo", 5, APO, KCUA),
        p("assu", "assu", 6, APO, CU),
        p("vasa", "vasā", 6, APO, KCUA),
        p("khelo", "kheḷo", 6, APO, CU),
        p("singhanika", "siṅghāṇikā", 6, APO, CU),
        p("lasika", "lasikā", 6, APO, KCUA),
        p("muttam", "muttaṃ", 6, APO, U)
    ).mapIndexed { i, b -> b.copy(index = i + 1) }

    val groups: List<PartGroup> = listOf(
        PartGroup(1, "tacapañcakaṃ"), PartGroup(2, "vakkapañcakaṃ"),
        PartGroup(3, "papphāsapañcakaṃ"), PartGroup(4, "matthaluṅgapañcakaṃ"),
        PartGroup(5, "medachakkaṃ"), PartGroup(6, "muttachakkaṃ")
    ).map { g -> g.copy(parts = parts.filter { it.group == g.num }) }

    fun byId(id: String): BodyPart? = parts.firstOrNull { it.id == id }
    
    /** Два дополнительных аспекта практики: 4 вида огня и 6 видов ветра (42 = 32 + 4 + 6). */
    data class ElementAspect(
        val id: String, val pali: String, val dhatu: Dhatu, val sec: String,
        val code: String = pali.take(2)
    )

    val aspects = listOf(
        ElementAspect("tejo", "tejo", Dhatu.TEJO, "343"),
        ElementAspect("vayo", "vāyo", Dhatu.VAYO, "344")
    )

    fun aspectById(id: String): ElementAspect? = aspects.firstOrNull { it.id == id }
}
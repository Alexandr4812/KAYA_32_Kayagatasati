package com.kaya32

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface

object L10n {
    val langs = listOf("ru", "en", "si")
    var lang = "ru"; private set

    /** Четыре ступени размера текста; 1.0 — сброс к исходному. */
    val scales = listOf(1f, 1.1f, 1.2f, 1.3f, 1.4f, 1.5f, 1.6f)
    var scale = 1f; private set

    fun init(ctx: Context) {
        val p = ctx.getSharedPreferences("kaya32", Context.MODE_PRIVATE)
        val savedLang = p.getString("lang", null)
        if (savedLang in langs) {
            lang = savedLang!!
        } else {
            // Язык ещё не выбран. Кто уже пользовался приложением до автоопределения,
            // видел русский по умолчанию — ему его и оставляем.
            set(ctx, if (p.getBoolean("intro_seen", false)) "ru" else systemLang())
        }
        val saved = p.getFloat("text_scale", 1f)
        scale = scales.minByOrNull { kotlin.math.abs(it - saved) } ?: 1f
    }

    /** Основной язык системы, если он у нас есть; иначе английский. */
    private fun systemLang(): String {
        val l = Resources.getSystem().configuration.locales[0]?.language
        return if (l in langs) l!! else "en"
    }

    fun set(ctx: Context, l: String) {
        lang = l
        ctx.getSharedPreferences("kaya32", Context.MODE_PRIVATE).edit().putString("lang", l).apply()
    }

    fun setScale(ctx: Context, s: Float) {
        scale = s.coerceIn(scales.first(), scales.last())
        ctx.getSharedPreferences("kaya32", Context.MODE_PRIVATE).edit().putFloat("text_scale", scale).apply()
    }

    fun tag(l: String) = when (l) { "ru" -> "RU"; "en" -> "EN"; else -> "සිං" }

    fun body(): Typeface = if (lang == "si") Typeface.SANS_SERIF else Typeface.MONOSPACE
    fun gap(ctx: Context): Float = ctx.dp((if (lang == "si") 9f else 6f) * scale)
    fun size(sp: Float): Float = if (lang == "si") sp + 0.5f else sp

    fun s(k: String): String = T[lang]?.get(k) ?: T["ru"]!![k] ?: k

    private val RU = mapOf(
        "sub" to "DVATTIṂSA KOṬṬHĀSA · 32 ЧАСТИ ТЕЛА",
        "text" to "ТЕКСТ ПРАКТИКИ // VISM.XI",
        "progress" to "СОЗЕРЦАНИЕ // ПРОГРЕСС",
        "hint" to "мигающий сегмент — следующий по порядку формулы",
        "all_done" to "ВСЕ 32 ОБРАЗА ЗАПОМНЕНЫ · SĀDHU",
        "reset" to "СБРОС ПРОГРЕССА",
        "reset_body" to "Снять отметки со всех 32 образов?",
        "cancel" to "ОТМЕНА", "confirm" to "СБРОСИТЬ", "rst" to "RST",
        "back" to "‹ СЕТКА", "back_text" to "‹ ТЕКСТ",
        "elements" to "MAHĀBHŪTA // 4 ЭЛЕМЕНТА", "bahula" to "BAHULA",
        "predom" to "ПРЕОБЛАДАЕТ", "present" to "присутствует",
        "el_note" to "Все четыре махабхуты есть в каждой части; различается преобладание (Vism XI §§345–346).",
        "origins" to "SAMUṬṬHĀNA // ПРИЧИНЫ",
        "or_note" to "По Висуддхимагге XI §351: 4 части — только уту; 4 — уту+читта; остальные 24 — четыре причины.",
        "tab_note" to "ЗАМЕТКА", "tab_vism" to "ВИСУДДХИМАГГА",
        "mark" to "ОБРАЗ ЗАПОМНЕН", "marked" to "✓ ОБРАЗ ЗАПОМНЕН — СНЯТЬ",
        "reader" to "ТЕКСТ // VISM.XI", "gate" to "ОЗНАКОМЛЕНИЕ",
        "opened" to "ОТКРЫТО", "expand" to "РАЗВЕРНУТЬ ВСЁ", "collapse" to "СВЕРНУТЬ ВСЁ",
        "collapse_ch" to "▴ СВЕРНУТЬ",
        "gate_check" to "Я ознакомился с введением",
        "gate_go" to "ПРОДОЛЖИТЬ",
        "gate_hint" to "Окно появляется только один раз. Разворачивай главы по очереди. Кнопка «ТЕКСТ» откроет его в любой момент.",
        "gate_toast" to "Сначала отметь галочку «Я ознакомился»",
        "reader_hint" to "Текст свёрнут по главам. Нажми заголовок — глава развернётся.",
        "preface" to "Введение", "method" to "Метод и способы", "parts_sec" to "32 части тела",
        "rev" to "ПРАВКА РЕДАКТОРА — НУЖНА ВЫЧИТКА",
        "rev_short" to "⚑ правка",
        "source" to "ИСТОЧНИК И ЛИЦЕНЗИЯ",
        "authors" to "Приложение создано", "license" to "Лицензия переводов",
        "contact" to "Связь", "status" to "Состояние перевода",
        "status_body" to "Интерфейс: ru · en · si. Введение, описания частей (§§311–342) и метод (§§306–360): ru · en · si. Места, помеченные ⚑, — правки редактора, ожидающие вычитки носителя языка.",
        "rev_count" to "Мест, помеченных ⚑ и ожидающих вычитки носителя",
        "fallback" to "Раздел пока только по-русски",
        "attr" to "OpenTipitaka · CC BY-NC-SA 4.0 · источник и авторы",
        "quote" to "«atthi imasmiṃ kāye kesā lomā nakhā dantā taco…»",
        "explain" to "Формула созерцания (Кхп 3). Порядок групп — по Висуддхимагге VIII: четыре пятёрки и две шестёрки.",
        "lang_set" to "ЯЗЫК",
        "text_size" to "ТЕКСТ",
        "no_signal" to "NO SIGNAL",
        "add_photo" to "+ ДОБАВИТЬ ФОТО",
        "replace_photo" to "ЗАМЕНИТЬ",
        "remove_photo" to "×",
        "pick_title" to "Выбери изображение",
        "photo_added" to "Фото добавлено",
        "photo_removed" to "Фото удалено",
        "photo_failed" to "Не удалось загрузить изображение",
        "src_default" to "ГРАВЮРА",
        "src_custom" to "СВОЁ ФОТО",
        "rm_photo_title" to "УДАЛИТЬ ФОТО",
        "rm_photo_body" to "Убрать своё изображение этой части? Вернётся гравюра или пустой слот.",
        "el_earth" to "земля", "el_water" to "вода", "el_fire" to "огонь", "el_air" to "ветер",
        "o_kamma" to "камма", "o_citta" to "читта", "o_utu" to "уту", "o_ahara" to "ахара",
        "h_kamma" to "деяние", "h_citta" to "ум", "h_utu" to "тепло", "h_ahara" to "питание"
    )

    private val EN = mapOf(
        "sub" to "DVATTIṂSA KOṬṬHĀSA · 32 PARTS OF THE BODY",
        "text" to "PRACTICE TEXT // VISM.XI",
        "progress" to "CONTEMPLATION // PROGRESS",
        "hint" to "the blinking segment is next in the formula",
        "all_done" to "ALL 32 IMAGES REMEMBERED · SĀDHU",
        "reset" to "RESET PROGRESS", "reset_body" to "Clear the marks on all 32 images?",
        "cancel" to "CANCEL", "confirm" to "RESET", "rst" to "RST",
        "back" to "‹ GRID", "back_text" to "‹ TEXT",
        "elements" to "MAHĀBHŪTA // 4 ELEMENTS", "bahula" to "BAHULA",
        "predom" to "PREDOMINANT", "present" to "present",
        "el_note" to "All four great elements are in every part; what differs is predominance (Vism XI §§345–346).",
        "origins" to "SAMUṬṬHĀNA // ORIGINS",
        "or_note" to "Per Visuddhimagga XI §351: 4 parts — temperature only; 4 — temperature + mind; the other 24 — all four origins.",
        "tab_note" to "NOTE", "tab_vism" to "VISUDDHIMAGGA",
        "mark" to "IMAGE REMEMBERED", "marked" to "✓ REMEMBERED — UNMARK",
        "reader" to "TEXT // VISM.XI", "gate" to "FIRST READING",
        "opened" to "OPEN", "expand" to "EXPAND ALL", "collapse" to "COLLAPSE ALL",
        "collapse_ch" to "▴ COLLAPSE",
        "gate_check" to "I have read the introduction",
        "gate_go" to "CONTINUE",
        "gate_hint" to "This window appears only once. Expand the chapters one by one. The TEXT button opens it again any time.",
        "gate_toast" to "Tick “I have read” first",
        "reader_hint" to "The text is collapsed into chapters. Tap a heading to expand it.",
        "preface" to "Introduction", "method" to "Method and modes", "parts_sec" to "The 32 body parts",
        "rev" to "EDITOR'S EDIT — NEEDS NATIVE REVIEW",
        "rev_short" to "⚑ edited",
        "source" to "SOURCE AND LICENCE",
        "authors" to "Application created by", "license" to "Translation licence",
        "contact" to "Contact", "status" to "Translation status",
        "status_body" to "Interface: ru · en · si. Introduction, part descriptions (§§311–342) and method (§§306–360): ru · en · si. Passages marked ⚑ are editor's edits awaiting native review.",
        "rev_count" to "Passages marked ⚑ awaiting native review",
        "fallback" to "This section is Russian only for now",
        "attr" to "OpenTipitaka · CC BY-NC-SA 4.0 · source and authors",
        "quote" to "«atthi imasmiṃ kāye kesā lomā nakhā dantā taco…»",
        "explain" to "The formula of contemplation (Khp 3). Group order follows Visuddhimagga VIII: four pentads and two hexads.",
        "lang_set" to "LANGUAGE",
        "text_size" to "TEXT",
        "no_signal" to "NO SIGNAL",
        "add_photo" to "+ ADD PHOTO",
        "replace_photo" to "REPLACE",
        "remove_photo" to "×",
        "pick_title" to "Choose an image",
        "photo_added" to "Photo added",
        "photo_removed" to "Photo removed",
        "photo_failed" to "Could not load the image",
        "src_default" to "ENGRAVING",
        "src_custom" to "MY PHOTO",
        "rm_photo_title" to "REMOVE PHOTO",
        "rm_photo_body" to "Remove your image for this part? The engraving or the empty slot returns.",
        "el_earth" to "earth", "el_water" to "water", "el_fire" to "fire", "el_air" to "air",
        "o_kamma" to "kamma", "o_citta" to "citta", "o_utu" to "utu", "o_ahara" to "āhāra",
        "h_kamma" to "action", "h_citta" to "mind", "h_utu" to "heat", "h_ahara" to "nutriment"
    )

    private val SI = mapOf(
        "sub" to "ද්වත්තිංස කොට්ඨාස · කාය කොටස් 32",
        "text" to "භාවනා පාඨය // VISM.XI",
        "progress" to "භාවනාව // ප්‍රගතිය",
        "hint" to "දිලිසෙන කොටස — පිළිවෙළින් ඊළඟ කොටසයි",
        "all_done" to "කොටස් 32ම මතක තබාගෙන ඇත · සාධු",
        "reset" to "ප්‍රගතිය යළි සකසන්න", "reset_body" to "කොටස් 32හි සලකුණු ඉවත් කරන්නද?",
        "cancel" to "අවලංගු", "confirm" to "සකසන්න", "rst" to "RST",
        "back" to "‹ ජාලකය", "back_text" to "‹ පාඨය",
        "elements" to "මහාභූත // ධාතු සතර", "bahula" to "බහුල",
        "predom" to "බහුල වේ", "present" to "පවතී",
        "el_note" to "සෑම කොටසකම මහාභූත සතරම ඇත; වෙනස බහුල බවයි (විසුද්ධිමග්ග XI §§345–346).",
        "origins" to "සමුට්ඨාන // හේතු",
        "or_note" to "විසුද්ධිමග්ග XI §351 අනුව: කොටස් 4ක් උතුෙන් පමණි; 4ක් උතු+සිතින්; ඉතිරි 24 හේතු සතරෙන්ම.",
        "tab_note" to "සටහන", "tab_vism" to "විසුද්ධිමග්ග",
        "mark" to "රූපය මතකයි", "marked" to "✓ මතකයි — ඉවත් කරන්න",
        "reader" to "පාඨය // VISM.XI", "gate" to "හැඳින්වීම",
        "opened" to "විවෘත", "expand" to "සියල්ල විවෘත", "collapse" to "සියල්ල වසන්න",
        "collapse_ch" to "▴ වසන්න",
        "gate_check" to "මම හැඳින්වීම කියවා ඇත",
        "gate_go" to "ඉදිරියට",
        "gate_hint" to "මෙම කවුළුව එක් වරක් පමණක් පෙනේ. පරිච්ඡේද එකින් එක විවෘත කරන්න. «පාඨය» බොත්තමෙන් නැවත කියවිය හැක.",
        "gate_toast" to "පළමුව «කියවා ඇත» සලකුණු කරන්න",
        "reader_hint" to "පාඨය පරිච්ඡේද වශයෙන් වසා ඇත. විවෘත කිරීමට මාතෘකාව ඔබන්න.",
        "preface" to "හැඳින්වීම", "method" to "ක්‍රමය හා ආකාර", "parts_sec" to "කාය කොටස් 32",
        "rev" to "සංස්කාරක සංශෝධනය — නැවත පරීක්ෂා කරන්න",
        "rev_short" to "⚑ සංශෝධිත",
        "source" to "මූලාශ්‍රය හා බලපත්‍රය",
        "authors" to "යෙදුම නිර්මාණය", "license" to "පරිවර්තන බලපත්‍රය",
        "contact" to "සම්බන්ධ වීමට", "status" to "පරිවර්තන තත්ත්වය",
        "status_body" to "අතුරුමුහුණත: ru · en · si. හැඳින්වීම, කොටස් විස්තර (§§311–342) හා ක්‍රමය (§§306–360): ru · en · si. ⚑ සලකුණු ඇති තැන් සංස්කාරක සංශෝධන වන අතර, මව් භාෂිකයෙකුගේ පරීක්ෂාව අපේක්ෂා කරයි.",
        "rev_count" to "⚑ සලකුණු කළ, පරීක්ෂාව අපේක්ෂිත ස්ථාන",
        "fallback" to "මෙම කොටස දැනට රුසියානු භාෂාවෙන් පමණි",
        "attr" to "OpenTipitaka · CC BY-NC-SA 4.0 · මූලාශ්‍රය",
        "quote" to "«අත්ථි ඉමස්මිං කායේ කේසා ලෝමා නඛා දන්තා තචෝ…»",
        "explain" to "භාවනා සූත්‍රය (ඛුද්දකපාඨ 3). කණ්ඩායම් පිළිවෙළ විසුද්ධිමග්ග VIII අනුව: පංචක සතරක් හා ඡක්ක දෙකක්.",
        "lang_set" to "භාෂාව",
        "text_size" to "අකුරු",
        "no_signal" to "NO SIGNAL",
        "add_photo" to "+ ඡායාරූපයක්",
        "replace_photo" to "වෙනස් කරන්න",
        "remove_photo" to "×",
        "pick_title" to "රූපයක් තෝරන්න",
        "photo_added" to "ඡායාරූපය එක් කරන ලදී",
        "photo_removed" to "ඡායාරූපය ඉවත් කරන ලදී",
        "photo_failed" to "රූපය පූරණය කළ නොහැකි විය",
        "src_default" to "පැරණි චිත්‍රය",
        "src_custom" to "මගේ ඡායාරූපය",
        "rm_photo_title" to "ඡායාරූපය ඉවත් කරන්න",
        "rm_photo_body" to "මෙම කොටස සඳහා ඔබේ රූපය ඉවත් කරන්නද? නැවත පැරණි චිත්‍රය හෝ හිස් තැන පෙනේ.",
        "el_earth" to "පොළොව", "el_water" to "දිය", "el_fire" to "ගිනි", "el_air" to "සුළං",
        "o_kamma" to "කම්ම", "o_citta" to "සිත", "o_utu" to "උතු", "o_ahara" to "ආහාර",
        "h_kamma" to "කර්මය", "h_citta" to "සිත", "h_utu" to "උණුසුම", "h_ahara" to "පෝෂණය"
    )

    private val T = mapOf("ru" to RU, "en" to EN, "si" to SI)
}
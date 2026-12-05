package com.ehab.arkeyboard

class EmojiCat(
    val tab: String,
    val ranges: List<IntRange>,
    val bmp: String = "",
    val flags: Boolean = false
)

object KbData {

    private fun w(s: String): List<String> = s.trim().split(Regex("\\s+"))

    private fun cps(vararg cp: Int): String {
        val sb = StringBuilder()
        for (c in cp) sb.appendCodePoint(c)
        return sb.toString()
    }

    private fun range(from: Int, to: Int): List<String> =
        (from..to).map { cps(it) }

    // ---------------- Letters ----------------

    val digits = w("1 2 3 4 5 6 7 8 9 0")

    val arRows = listOf(
        w("ض ص ث ق ف غ ع ه خ ح ج د"),
        w("ش س ي ب ل ا ت ن م ك ط ذ"),
        w("ئ ء ؤ ر لا ى ة و ز ظ")
    )

    val enRows = listOf(
        w("q w e r t y u i o p"),
        w("a s d f g h j k l"),
        w("z x c v b n m")
    )

    // ---------------- Symbols ----------------

    private val punct = w(
        """
        . , ; : ! ? ' " ` ~ ، ؛ ؟ … ¡ ¿ ‽ « » ‹ › “ ” ‘ ’ „ ‚ · • ‣ ¶ § † ‡ ‰ ‱
        – — ‒ ― _ - / \ | ¦ @ # & * ^ % ٪ ٭ ٫ ٬ ¨ ´ ¯ ˜ ° ′ ″ ‴ ※ ‾ ❝ ❞ ❛ ❜ ‼ ⁇ ⁈ ⁉ ⸮ ؍ ۔
        """
    )

    private val brackets = w(
        """
        ( ) [ ] { } < > ⟨ ⟩ ⟦ ⟧ 〈 〉 《 》 「 」 『 』 【 】 〔 〕 ﴾ ﴿
        ❨ ❩ ❪ ❫ ❬ ❭ ❮ ❯ ❰ ❱ ❲ ❳ ❴ ❵ ⁽ ⁾ ₍ ₎
        """
    )

    private val numbers = digits + range(0x0660, 0x0669) + range(0x06F0, 0x06F9) + w(
        """
        ½ ⅓ ⅔ ¼ ¾ ⅕ ⅖ ⅗ ⅘ ⅙ ⅚ ⅛ ⅜ ⅝ ⅞ ¹ ² ³ ⁴ ⁵ ⁶ ⁷ ⁸ ⁹ ⁰ ₀ ₁ ₂ ₃ ₄ ₅ ₆ ₇ ₈ ₉
        ① ② ③ ④ ⑤ ⑥ ⑦ ⑧ ⑨ ⑩ ⑪ ⑫ ⑬ ⑭ ⑮ ⑯ ⑰ ⑱ ⑲ ⑳ ⓪ ❶ ❷ ❸ ❹ ❺ ❻ ❼ ❽ ❾ ❿
        Ⅰ Ⅱ Ⅲ Ⅳ Ⅴ Ⅵ Ⅶ Ⅷ Ⅸ Ⅹ ⁺ ⁻ ⁼ ⁿ ⁱ ₊ ₋ ₌
        """
    )

    private val currency = w(
        "\$ € £ ¥ ¢ ₹ ₽ ₺ ₩ ₪ ₫ ₴ ₦ ₱ ฿ ₡ ₲ ₵ ₸ ₼ ₾ ₿ ﷼ ¤ ƒ ₠ ₢ ₣ ₤ ₥ ₧ ₨ ₭ ₮ ₯ ₰ ₳ " +
            "ج.م ر.س د.إ د.ك د.ب ر.ع ر.ق د.أ ل.ل ل.س د.ع ر.ي د.ل د.ت د.ج د.م"
    )

    private val math = w(
        """
        + − × ÷ = ≠ ≈ ≡ ≤ ≥ < > ± ∓ ∞ √ ∛ ∜ ∑ ∏ ∐ ∫ ∬ ∭ ∮ ∂ ∆ ∇ ∈ ∉ ∋ ∌ ⊂ ⊃ ⊄ ⊅ ⊆ ⊇
        ∪ ∩ ∅ ∧ ∨ ¬ ∀ ∃ ∄ ∴ ∵ ∝ ∠ ∡ ⊥ ∥ ∦ ∼ ≅ ≃ ≪ ≫ ≺ ≻ ≲ ≳ ⊕ ⊖ ⊗ ⊘ ⊙ ⌊ ⌋ ⌈ ⌉
        % ‰ ° ′ ″ ℝ ℕ ℤ ℚ ℂ ℙ π ℯ ℏ ℓ Ω ∘ ∙ ⋅ ⋯ ⋮ ⋱ ≜ ≝ ≔ ≕ ≐ ∶ ∷ ⁄ ∕ ∖ ‖ ⟂ ⊢ ⊨ ⊤
        """
    )

    private val greek: List<String> =
        (0x03B1..0x03C9).map { cps(it) } +
            (0x0391..0x03A9).filter { it != 0x03A2 }.map { cps(it) } +
            w("ϐ ϑ ϕ ϖ ϰ ϱ ϵ")

    private val arrows = w(
        """
        ← ↑ → ↓ ↔ ↕ ↖ ↗ ↘ ↙ ⇐ ⇑ ⇒ ⇓ ⇔ ⇕ ⇄ ⇅ ⇆ ⇇ ⇈ ⇉ ⇊ ↩ ↪ ↺ ↻ ↶ ↷ ⟲ ⟳
        ⟵ ⟶ ⟷ ⟸ ⟹ ⟺ ➔ ➜ ➝ ➞ ➟ ➠ ➡ ➢ ➣ ➤ ➥ ➦ ➧ ➨ ➩ ➪ ➫ ➬ ➭ ➮ ➯ ➱ ➲ ➳ ➴ ➵ ➶ ➷ ➸ ➹ ➺ ➻ ➼ ➽ ➾
        ⬅ ⬆ ⬇ ⬈ ⬉ ⬊ ⬋ ⬌ ⬍ ↤ ↥ ↦ ↧ ↞ ↠ ↢ ↣ ↰ ↱ ↲ ↳ ↴ ↵ ⏎ ⌅
        """
    )

    private val shapes = w(
        """
        ■ □ ▪ ▫ ▲ △ ▴ ▵ ▶ ▷ ▼ ▽ ▾ ▿ ◀ ◁ ◆ ◇ ◈ ◊ ○ ● ◎ ◉ ◌ ◍ ◐ ◑ ◒ ◓ ◔ ◕ ◖ ◗ ◘ ◙ ◢ ◣ ◤ ◥ ◯
        ★ ☆ ✦ ✧ ✩ ✪ ✫ ✬ ✭ ✮ ✯ ✰ ✱ ✲ ✳ ✴ ✵ ✶ ✷ ✸ ✹ ✺ ✻ ✼ ✽ ✾ ✿ ❀ ❁ ❂ ❃ ❄ ❅ ❆ ❇ ❈ ❉ ❊ ❋
        ✓ ✔ ✕ ✖ ✗ ✘ ✙ ✚ ✛ ✜ ✝ ✞ ✟ ✠ ✡ ✢ ✣ ✤ ♠ ♣ ♥ ♦ ♤ ♧ ♡ ♢ ❤ ❥ ❦ ❧
        ☀ ☁ ☂ ☃ ☎ ☏ ☑ ☒ ☐ ☺ ☻ ☹ ☼ ☽ ☾ ♪ ♫ ♬ ♭ ♮ ♯ ✂ ✆ ✈ ✉ ✎ ✏ ✐ ❖
        ▀ ▄ █ ▌ ▐ ░ ▒ ▓ ─ │ ┌ ┐ └ ┘ ├ ┤ ┬ ┴ ┼ ═ ║ ╔ ╗ ╚ ╝ ╠ ╣ ╦ ╩ ╬
        """
    )

    // Arabic diacritics (tashkeel). Shown with a dotted circle so they are visible.
    private val tashkeel: List<String> =
        listOf(
            0x064B, 0x064C, 0x064D, 0x064E, 0x064F, 0x0650, 0x0651, 0x0652,
            0x0653, 0x0654, 0x0655, 0x0656, 0x0657, 0x0658, 0x0670
        ).map { cps(it) } +
            listOf(
                cps(0x0651, 0x064E), cps(0x0651, 0x064F), cps(0x0651, 0x0650),
                cps(0x0651, 0x064B), cps(0x0651, 0x064C), cps(0x0651, 0x064D),
                cps(0x0640)
            )

    private val latinLower = w(
        "à á â ã ä å æ ç è é ê ë ì í î ï ñ ò ó ô õ ö ø ù ú û ü ý ÿ ß þ ð œ " +
            "ž š č ř ě ł ń ś ź ż ą ę ğ ş ı ő ű ť ď ľ ĺ ŕ ĉ ĝ ĥ ĵ ŝ ŭ ā ē ī ō ū ă ș ț"
    )
    private val latin: List<String> =
        latinLower + latinLower.map { it.uppercase() }.filter { it !in latinLower && it.length == 1 }.distinct()

    private val misc = w(
        """
        © ® ™ ℠ № ℗ ℃ ℉ ℮ ℅ ℀ ℁ ⌘ ⌥ ⇧ ⎋ ⌫ ⌦ ♀ ♂ ⚥ ☮ ☯ ☪ ☭ ☢ ☣ ⚠ ⚡ ⚓ ⚖ ⚙ ⚛ ☸ ☦ ☧
        ﷽ ﷲ ﷺ ﷻ ﷴ ﷵ ﷶ ﷷ ﷸ ﷹ ﷱ ﷳ ۞ ۩ ﴾ ﴿ ؋ ؏ ؈ ؉ ؊ ؎
        """
    )

    val symbolTabs: List<Pair<String, List<String>>> = listOf(
        Pair("ترقيم", punct),
        Pair("أقواس", brackets),
        Pair("أرقام", numbers),
        Pair("عملات", currency),
        Pair("رياضيات", math),
        Pair("يونانية", greek),
        Pair("أسهم", arrows),
        Pair("أشكال", shapes),
        Pair("تشكيل", tashkeel),
        Pair("لاتينية", latin),
        Pair("متنوعة", misc)
    )

    // ---------------- Emoji ----------------

    val emojiCats: List<EmojiCat> = listOf(
        EmojiCat(
            "😀",
            listOf(
                0x1F600..0x1F644, 0x1F648..0x1F64A, 0x1F910..0x1F925, 0x1F927..0x1F92F,
                0x1F970..0x1F97A, 0x1F479..0x1F47B, 0x1F47D..0x1F480, 0x1F4A9..0x1F4A9,
                0x1FAE0..0x1FAE8
            ),
            "☺☹☠"
        ),
        EmojiCat(
            "👋",
            listOf(
                0x1F440..0x1F450, 0x1F466..0x1F478, 0x1F47C..0x1F47C, 0x1F481..0x1F483,
                0x1F485..0x1F487, 0x1F4AA..0x1F4AA, 0x1F590..0x1F590, 0x1F595..0x1F596,
                0x1F645..0x1F64F, 0x1F90C..0x1F90F, 0x1F918..0x1F91F, 0x1F926..0x1F926,
                0x1F930..0x1F939, 0x1F9B4..0x1F9B7, 0x1F9BB..0x1F9BB, 0x1F9CD..0x1F9DF,
                0x1FAF0..0x1FAF8
            ),
            "☝✊✋✌✍"
        ),
        EmojiCat(
            "🐶",
            listOf(
                0x1F400..0x1F43F, 0x1F980..0x1F9AE, 0x1F331..0x1F335, 0x1F337..0x1F344,
                0x1F490..0x1F490, 0x1F311..0x1F320, 0x1F324..0x1F32C, 0x1F308..0x1F308,
                0x1F30A..0x1F30A, 0x1F525..0x1F525, 0x1F4A7..0x1F4A7, 0x1FAB0..0x1FABF
            ),
            "☀☁☂☃☄⛄⛅❄☘⚡"
        ),
        EmojiCat(
            "🍔",
            listOf(
                0x1F32D..0x1F330, 0x1F336..0x1F336, 0x1F345..0x1F37F, 0x1F950..0x1F96F,
                0x1F9C0..0x1F9CB, 0x1FAD0..0x1FADB
            ),
            "☕"
        ),
        EmojiCat(
            "⚽",
            listOf(
                0x1F380..0x1F393, 0x1F396..0x1F397, 0x1F3A0..0x1F3CA, 0x1F3CF..0x1F3D3,
                0x1F3F8..0x1F3F9, 0x1F93A..0x1F945, 0x1F947..0x1F94F
            ),
            "⚽⚾⛳⛸♟"
        ),
        EmojiCat(
            "🚗",
            listOf(
                0x1F680..0x1F6C5, 0x1F6CB..0x1F6D7, 0x1F6E0..0x1F6EC, 0x1F6F0..0x1F6FC,
                0x1F3D4..0x1F3DF, 0x1F3E0..0x1F3F0, 0x1F30B..0x1F310, 0x1F301..0x1F307,
                0x1F309..0x1F309, 0x1F5FA..0x1F5FF, 0x1F54B..0x1F54C
            ),
            "✈⛪⛲⛵⛺⛽⚓⛰⛱⛴"
        ),
        EmojiCat(
            "💡",
            listOf(
                0x1F451..0x1F465, 0x1F484..0x1F484, 0x1F488..0x1F48A, 0x1F48D..0x1F48E,
                0x1F4A1..0x1F4A1, 0x1F4A3..0x1F4A3, 0x1F4B0..0x1F4FF, 0x1F50A..0x1F517,
                0x1F526..0x1F52E, 0x1F5A5..0x1F5A8, 0x1F5B1..0x1F5B2, 0x1F5BC..0x1F5BC,
                0x1F5C2..0x1F5C4, 0x1F5D1..0x1F5D3, 0x1F5DC..0x1F5DE, 0x1F5E1..0x1F5E1,
                0x1F9E2..0x1F9FF, 0x1FA70..0x1FAAF
            ),
            "⌚⌛⌨☎✉✏✒✂⚙⚖⚗⚔⏰⏳⏱⏲"
        ),
        EmojiCat(
            "❤",
            listOf(
                0x1F493..0x1F49F, 0x1F90D..0x1F90E, 0x1F5A4..0x1F5A4, 0x1F9E1..0x1F9E1,
                0x1F48B..0x1F48C, 0x1F4A2..0x1F4A2, 0x1F4A4..0x1F4A8, 0x1F4AB..0x1F4AF,
                0x1F500..0x1F504, 0x1F518..0x1F524, 0x1F52F..0x1F53D, 0x1F7E0..0x1F7EB,
                0x1F170..0x1F171, 0x1F17E..0x1F17F, 0x1F18E..0x1F18E, 0x1F191..0x1F19A,
                0x1F201..0x1F202, 0x1F21A..0x1F21A, 0x1F22F..0x1F22F, 0x1F232..0x1F23A,
                0x1F250..0x1F251
            ),
            "❤❣✅❌❎✔✖➕➖➗➰➿♻⚜☑⭐⭕⬛⬜⚪⚫⚠⛔☢☣☮☯☪✝✡☸♈♉♊♋♌♍♎♏♐♑♒♓⛎♀♂♾‼⁉❓❔❕❗ℹⓂ▶◀⏩⏪⏫⏬⏭⏮⏯⏸⏹⏺▪▫◻◼◽◾↔↕↖↗↘↙↩↪⤴⤵™©®〰"
        ),
        EmojiCat("🏁", emptyList(), "", true)
    )

    private val flagCodes = w(
        """
        EG SA AE KW QA BH OM JO LB SY IQ PS YE LY TN DZ MA SD SO DJ KM MR
        US GB CA AU NZ DE FR IT ES PT NL BE CH AT SE NO DK FI IE IS PL CZ SK HU RO BG GR CY MT HR RS SI
        BA AL MK ME XK LT LV EE BY UA MD RU GE AM AZ KZ UZ TM KG TJ TR IR AF PK IN BD LK NP BT MV
        CN JP KR KP MN TW HK MO TH VN LA KH MM MY SG ID PH BN TL BR AR CL CO PE VE EC BO PY UY
        MX GT BZ SV HN NI CR PA CU DO HT JM BS BB TT NG GH KE ET TZ UG RW BI CD CG CM GA GQ TD CF
        NE ML BF SN GM GN GW SL LR CI TG BJ AO ZM ZW MW MZ NA BW ZA LS SZ MG MU SC ER SS EH
        LU LI MC SM VA AD
        """
    )

    private fun flagItems(has: (String) -> Boolean): List<String> {
        val out = ArrayList<String>()
        val extra = listOf(cps(0x1F3C1), cps(0x1F6A9), cps(0x1F38C), cps(0x1F3F4), cps(0x1F3F3, 0xFE0F))
        for (s in extra) if (has(s)) out.add(s)
        for (code in flagCodes) {
            val s = cps(0x1F1E6 + (code[0] - 'A'), 0x1F1E6 + (code[1] - 'A'))
            if (has(s)) out.add(s)
        }
        return out
    }

    /** Builds the emoji list of a category, keeping only what the device can draw. */
    fun emojiItems(cat: EmojiCat, has: (String) -> Boolean): List<String> {
        if (cat.flags) {
            val f = flagItems(has)
            return if (f.size >= 5) f else flagItems { true }
        }
        val out = ArrayList<String>()
        for (c in cat.bmp) {
            val withVs = c.toString() + "\uFE0F"
            if (has(withVs)) out.add(withVs) else if (has(c.toString())) out.add(c.toString())
        }
        for (r in cat.ranges) {
            for (cp in r) {
                if (Character.getType(cp) == Character.UNASSIGNED.toInt()) continue
                val s = cps(cp)
                if (has(s)) out.add(s)
            }
        }
        if (out.size >= 3) return out
        // Fallback when glyph detection is unreliable on a device.
        val all = ArrayList<String>()
        for (c in cat.bmp) all.add(c.toString() + "\uFE0F")
        for (r in cat.ranges) for (cp in r) {
            if (Character.getType(cp) != Character.UNASSIGNED.toInt()) all.add(cps(cp))
        }
        return all
    }
}

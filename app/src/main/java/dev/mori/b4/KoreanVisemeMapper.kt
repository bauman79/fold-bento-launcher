package dev.mori.b4

/**
 * Korean text -> mouth-shape units. Pure Kotlin, no Android dependency.
 *
 * Each [MoriViseme] is one spoken syllable or one pause. Values are 0..1 shape targets;
 * timing is decided later by [MoriLipSync] against the real audio.
 */
object KoreanVisemeMapper {

    private const val BASE = 0xAC00
    private const val LAST = 0xD7A3

    // 중성 order: ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ
    private val OPEN = floatArrayOf(
        1f, .68f, .95f, .66f, .78f, .62f, .74f, .60f, .55f, .82f, .62f, .56f,
        .52f, .40f, .64f, .54f, .38f, .38f, .34f, .33f, .34f
    )
    private val ROUND = floatArrayOf(
        0f, 0f, 0f, 0f, .06f, 0f, .06f, 0f, .88f, .55f, .50f, .58f,
        .88f, 1f, .66f, .60f, .72f, 1f, 0f, 0f, 0f
    )
    private val WIDE = floatArrayOf(
        .12f, .48f, .20f, .50f, .10f, .52f, .14f, .56f, 0f, .08f, .22f, .18f,
        0f, 0f, 0f, .18f, .20f, 0f, .66f, .80f, .92f
    )

    private val LIP_ONSETS = setOf(6, 7, 8, 17)        // ㅁ ㅂ ㅃ ㅍ
    private val TEETH_ONSETS = setOf(9, 10, 12, 13, 14) // ㅅ ㅆ ㅈ ㅉ ㅊ
    private val LIP_CODAS = setOf(10, 14, 16, 17, 18, 26) // ㄻ ㄿ ㅁ ㅂ ㅄ ㅍ
    private const val SILENT_ONSET = 11 // ㅇ

    private const val DIGITS = "공일이삼사오육칠팔구"
    private val PAUSE_CHARS = setOf('.', ',', '!', '?', '…', '\n', ';', ':', '。', '、')

    fun map(text: String): List<MoriViseme> {
        val out = ArrayList<MoriViseme>(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c.code in BASE..LAST -> {
                    out.add(syllable(c, i, text.getOrNull(i + 1)))
                    i++
                }
                c.isDigit() -> {
                    var end = i
                    while (end < text.length && (text[end].isDigit() || (text[end] == ',' && text.getOrNull(end + 1)?.isDigit() == true))) end++
                    val reading = readNumber(text.substring(i, end).replace(",", ""))
                    reading.forEachIndexed { k, s -> out.add(syllable(s, i, reading.getOrNull(k + 1))) }
                    i = end
                }
                c.isLetter() -> {
                    var end = i
                    while (end < text.length && text[end].isLetter() && text[end].code !in BASE..LAST) end++
                    repeat(latinSyllables(text.substring(i, end))) {
                        out.add(MoriViseme.unknown(i))
                    }
                    i = end
                }
                c in PAUSE_CHARS -> {
                    if (out.isNotEmpty() && !out.last().pause) {
                        out[out.lastIndex] = out.last().lengthened(1.3f)
                        out.add(MoriViseme.pause(i))
                    }
                    i++
                }
                else -> i++
            }
        }
        return out
    }

    private fun syllable(c: Char, index: Int, next: Char?): MoriViseme {
        val n = c.code - BASE
        val onset = n / 588
        val vowel = n % 588 / 28
        val coda = n % 28
        val nextOnset = next?.takeIf { it.code in BASE..LAST }?.let { (it.code - BASE) / 588 }
        // ㅂ before ㄴ/ㅁ still closes the lips ("합니다" -> [함니다]), so no nasal special case is needed.
        // A lip coda directly before a lip onset is one closure, owned by the onset.
        val lipCoda = coda in LIP_CODAS && nextOnset !in LIP_ONSETS
        return MoriViseme(
            OPEN[vowel], ROUND[vowel], WIDE[vowel],
            onset in LIP_ONSETS, lipCoda, onset in TEETH_ONSETS,
            if (coda != 0 && nextOnset != SILENT_ONSET) 1.15f else 1f,
            false, true, index
        )
    }

    /** Sino-Korean reading. Native readings ("3시" -> 세 시) have the same syllable count for 1..4. */
    internal fun readNumber(digits: String): String {
        if (digits.isEmpty()) return ""
        // Codes and phone numbers are read digit by digit.
        if (digits.length > 8 || (digits.length > 1 && digits[0] == '0')) {
            return digits.map { DIGITS[it.digitToInt()] }.joinToString("")
        }
        val value = digits.toInt()
        if (value == 0) return "영"
        val high = value / 10_000
        val low = value % 10_000
        return buildString {
            if (high > 0) {
                if (high > 1) append(below10k(high))
                append('만')
            }
            append(below10k(low))
        }
    }

    private fun below10k(v: Int): String = buildString {
        var rest = v
        for ((unit, name) in listOf(1000 to "천", 100 to "백", 10 to "십")) {
            val d = rest / unit
            if (d > 0) {
                if (d > 1) append(DIGITS[d])
                append(name)
            }
            rest %= unit
        }
        if (rest > 0) append(DIGITS[rest])
    }

    private fun latinSyllables(word: String): Int {
        if (word.length <= 4 && word.all { it.isUpperCase() }) return word.length // "AI", "USB"
        var groups = 0
        var inVowel = false
        for (ch in word.lowercase()) {
            val v = ch in "aeiouy"
            if (v && !inVowel) groups++
            inVowel = v
        }
        return groups.coerceAtLeast(1)
    }
}

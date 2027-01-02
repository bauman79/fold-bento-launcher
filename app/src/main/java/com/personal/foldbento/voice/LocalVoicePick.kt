package com.personal.foldbento.voice

/**
 * Android does not say whether a voice is a man's, so only known names count.
 * Without one the usual voice is spoken lower instead.
 */
internal object LocalVoicePick {
    const val LOW_PITCH = 0.72f
    private val MALE = Regex("ko-kr-x-(koc|kod)\\b.*|ko.*smtm\\d+.*|(?!.*female).*\\bmale.*", RegexOption.IGNORE_CASE)

    fun male(names: List<String>): String? = names.filter { MALE.matches(it) }.minOrNull()
}

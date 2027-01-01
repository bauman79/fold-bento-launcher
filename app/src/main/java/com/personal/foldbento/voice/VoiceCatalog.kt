package com.personal.foldbento.voice

/** One selectable voice. [female] is null when the provider does not publish it. */
data class VoiceOption(val id: String, val hintKr: String, val female: Boolean?)

/** Preset voices by provider. Names and styles follow the providers' own lists; genders follow Google's Chirp 3 HD table. */
object VoiceCatalog {
    val gemini: List<VoiceOption> = listOf(
        VoiceOption("Kore", "또렷하고 단단한", true),
        VoiceOption("Aoede", "산뜻하고 가벼운", true),
        VoiceOption("Leda", "앳되고 젊은", true),
        VoiceOption("Zephyr", "밝은", true),
        VoiceOption("Sulafat", "따뜻한", true),
        VoiceOption("Achernar", "부드러운", true),
        VoiceOption("Vindemiatrix", "다정하고 온화한", true),
        VoiceOption("Despina", "매끄러운", true),
        VoiceOption("Callirrhoe", "느긋한", true),
        VoiceOption("Autonoe", "밝고 환한", true),
        VoiceOption("Erinome", "맑은", true),
        VoiceOption("Laomedeia", "경쾌한", true),
        VoiceOption("Gacrux", "성숙한", true),
        VoiceOption("Pulcherrima", "당당한", true),
        VoiceOption("Puck", "경쾌한", false),
        VoiceOption("Charon", "차분히 설명하는", false),
        VoiceOption("Fenrir", "들뜨고 활기찬", false),
        VoiceOption("Orus", "단단한", false),
        VoiceOption("Achird", "친근한", false),
        VoiceOption("Zubenelgenubi", "편안한", false),
        VoiceOption("Algieba", "매끄러운", false),
        VoiceOption("Umbriel", "느긋한", false),
        VoiceOption("Enceladus", "숨결이 느껴지는", false),
        VoiceOption("Iapetus", "맑은", false),
        VoiceOption("Algenib", "거칠고 낮은", false),
        VoiceOption("Rasalgethi", "설명을 잘하는", false),
        VoiceOption("Alnilam", "힘 있는", false),
        VoiceOption("Schedar", "고른", false),
        VoiceOption("Sadachbia", "생기 있는", false),
        VoiceOption("Sadaltager", "박식한", false)
    )

    val openAi: List<VoiceOption> = listOf("marin", "cedar", "alloy", "ash", "ballad", "coral", "echo", "sage", "shimmer", "verse")
        .map { VoiceOption(it, if (it == "marin" || it == "cedar") "최신 · 자연스러운" else "", null) }

    fun of(provider: VoiceProvider): List<VoiceOption> = when (provider) {
        VoiceProvider.GEMINI_LIVE -> gemini
        VoiceProvider.OPENAI_REALTIME -> openAi
        VoiceProvider.LOCAL_GEMMA -> emptyList()
    }
}

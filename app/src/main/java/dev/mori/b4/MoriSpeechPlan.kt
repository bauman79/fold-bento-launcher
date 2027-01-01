package dev.mori.b4

import kotlin.math.sqrt

/** TTS range callback: character [start] is spoken from audio [frame] of the synthesized file. */
data class TtsRangeMark(val start: Int, val frame: Int)

/**
 * Lip-sync plan for a reply whose whole audio is known before playback (on-device TTS file).
 * Range marks are optional: many engines never send them, then the average speaking rate is used.
 */
class MoriSpeechPlan private constructor(
    val units: List<MoriViseme>,
    val binsPerUnit: Float,
    val anchorBins: LongArray,
    val anchorUnits: IntArray
) {
    fun applyTo(turn: MoriTurn) {
        turn.setTiming(binsPerUnit, anchorBins, anchorUnits)
        turn.appendText(units)
    }

    companion object {
        private const val BIN = 240 // 10 ms at 24 kHz

        fun build(text: String, pcm24k: ByteArray, marks: List<TtsRangeMark>, fileRateHz: Int): MoriSpeechPlan? {
            val units = KoreanVisemeMapper.map(text)
            val weight = units.sumOf { it.weight.toDouble() }.toFloat()
            val bins = pcm24k.size / 2 / BIN
            if (weight <= 0f || bins < 10) return null

            val rms = FloatArray(bins) { b ->
                var sum = 0.0
                for (i in b * BIN until (b + 1) * BIN) {
                    val s = ((pcm24k[2 * i].toInt() and 255) or (pcm24k[2 * i + 1].toInt() shl 8)) / 32768.0
                    sum += s * s
                }
                sqrt(sum / BIN).toFloat()
            }
            val floor = .0028f + .02f * rms.max()
            var spoken = 0
            var silent = 0
            for (r in rms) {
                if (r > floor) { spoken++; silent = 0 } else if (++silent <= 8 && spoken > 0) spoken++
            }

            val anchors = anchors(units, marks, fileRateHz, bins)
            return MoriSpeechPlan(
                units, spoken / weight,
                LongArray(anchors.size) { anchors[it].first },
                IntArray(anchors.size) { anchors[it].second }
            )
        }

        private fun anchors(
            units: List<MoriViseme>, marks: List<TtsRangeMark>, rate: Int, bins: Int
        ): List<Pair<Long, Int>> {
            if (marks.size < 2 || rate <= 0) return emptyList()
            val sorted = marks.sortedBy { it.start }
            // Some engines report zeros or playback-relative values. Use marks only if they are plausible.
            val ordered = sorted.zipWithNext().all { (a, b) -> b.frame >= a.frame }
            val lastBin = sorted.last().frame * 100L / rate
            if (!ordered || sorted.last().frame <= sorted.first().frame || lastBin >= bins) return emptyList()
            return sorted.mapNotNull { m ->
                val unit = units.indexOfFirst { !it.pause && it.charIndex >= m.start }
                if (unit < 0) null else (m.frame * 100L / rate) to unit
            }.distinctBy { it.second }.distinctBy { it.first }
        }
    }
}

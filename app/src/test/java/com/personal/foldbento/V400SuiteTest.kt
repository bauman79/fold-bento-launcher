package com.personal.foldbento

import com.personal.foldbento.data.MarketTickerRepository
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.ui.buildMorningBriefingText
import com.personal.foldbento.ui.isDaytimeRoutineHour
import com.personal.foldbento.voice.BaseConversationMemoryStore
import com.personal.foldbento.voice.ConversationMemoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V400SuiteTest {

    private class FakeMemoryStore : BaseConversationMemoryStore(retentionDays = 30L, maxStoredEntries = 5) {
        private var items = listOf<ConversationMemoryEntry>()
        override fun readRawEntries(): List<ConversationMemoryEntry> = items
        override fun writeRawEntries(entries: List<ConversationMemoryEntry>) {
            items = entries
        }
    }

    @Test
    fun `pinned conversation memories survive 30 day expiry and can be toggled or deleted`() {
        val store = FakeMemoryStore()
        val day0 = 1_700_000_000_000L
        val day45 = day0 + 45L * 86_400_000L

        store.recordTurn("계좌번호 기억해줘", "알겠어 기억할게", nowMillis = day0)
        store.recordTurn("오늘 점심 뭐먹지", "김치찌개 추천해", nowMillis = day0 + 1000L)

        val initial = store.listValidMemories(nowMillis = day0 + 2000L)
        assertEquals(2, initial.size)
        val pinnedTarget = initial.first { it.userText.contains("계좌") }
        assertTrue(store.togglePin(pinnedTarget.id))

        val after45Days = store.listValidMemories(nowMillis = day45)
        assertEquals(1, after45Days.size)
        assertEquals(pinnedTarget.id, after45Days.first().id)
        assertTrue(after45Days.first().pinned)

        assertTrue(store.deleteById(pinnedTarget.id))
        assertTrue(store.listValidMemories(nowMillis = day45).isEmpty())
    }

    @Test
    fun `parseErApiRates extracts USD KRW JPY100 KRW and EUR KRW`() {
        val json = """
            {
              "result": "success",
              "rates": {
                "KRW": 1400.0,
                "JPY": 150.0,
                "EUR": 0.92
              }
            }
        """.trimIndent()

        val quotes = MarketTickerRepository.parseErApiRates(json)
        assertNotNull(quotes["USD/KRW"])
        assertNotNull(quotes["JPY100/KRW"])
        assertNotNull(quotes["EUR/KRW"])
        assertEquals("1,400.0", quotes["USD/KRW"]!!.formattedPrice)
        assertTrue(quotes["JPY100/KRW"]!!.formattedPrice.contains("933"))
        assertTrue(quotes["EUR/KRW"]!!.formattedPrice.contains("1,521"))
    }

    @Test
    fun `parseCoinbaseBtcUsd parses valid spot response and rejects invalid payload`() {
        val valid = """{"data":{"base":"BTC","currency":"USD","amount":"96420.55"}}"""
        val quote = MarketTickerRepository.parseCoinbaseBtcUsd(valid)
        assertNotNull(quote)
        assertEquals("BTC/USD", quote!!.symbol)
        assertEquals("96,421", quote.formattedPrice)
        assertEquals("$", quote.unit)

        assertNull(MarketTickerRepository.parseCoinbaseBtcUsd("""{"data":{}}"""))
    }

    @Test
    fun `smart time routine daytime helper follows 07_00 to 18_59 boundary`() {
        assertFalse(isDaytimeRoutineHour(6))
        assertTrue(isDaytimeRoutineHour(7))
        assertTrue(isDaytimeRoutineHour(12))
        assertTrue(isDaytimeRoutineHour(18))
        assertFalse(isDaytimeRoutineHour(19))
        assertFalse(isDaytimeRoutineHour(23))
    }

    @Test
    fun `morning briefing text summarizes weather events and todos cleanly`() {
        val text = buildMorningBriefingText(
            weatherCity = "서울",
            weatherTempC = 14,
            weatherCondition = "맑음",
            eventTitles = listOf("디자인 리뷰", "점심 약속"),
            pendingTodoCount = 3,
            firstTodoTitle = "견적서 보내기"
        )
        assertTrue(text.contains("서울 현재 날씨는 14도 맑음"))
        assertTrue(text.contains("디자인 리뷰, 점심 약속 등 2건"))
        assertTrue(text.contains("남은 할일은 3개"))
        assertTrue(text.contains("견적서 보내기"))
    }

    @Test
    fun `v400 defaults keep monochrome icons and auto time routine opt-in off`() {
        val state = LauncherState()
        assertFalse(state.monochromeAppIcons)
        assertFalse(state.autoTimeRoutineEnabled)
        assertTrue(state.layoutPresets.isEmpty())
        assertTrue(BlockType.entries.contains(BlockType.CLIPBOARD_SNIPPETS))
        assertTrue(BlockType.entries.contains(BlockType.MARKET_TICKER))
        assertTrue(BlockType.entries.contains(BlockType.VOICE_MEMO_CARD))
    }
}

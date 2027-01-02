package com.personal.foldbento

import com.personal.foldbento.companion.CompanionStage
import com.personal.foldbento.companion.CompanionTuning
import com.personal.foldbento.companion.SamuraiEngine
import com.personal.foldbento.companion.SamuraiFrame
import com.personal.foldbento.companion.SamuraiPictures
import com.personal.foldbento.companion.SamuraiPose
import com.personal.foldbento.companion.WidgetSurface
import com.personal.foldbento.companion.WorldRect
import com.personal.foldbento.data.WeatherRepository
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.scenery.Scenery
import com.personal.foldbento.scenery.SceneryGl
import com.personal.foldbento.scenery.SceneryLook
import com.personal.foldbento.scenery.SceneryView
import com.personal.foldbento.scenery.at
import com.personal.foldbento.scenery.hourOfDay
import com.personal.foldbento.scenery.placeClock
import com.personal.foldbento.scenery.sceneryFor
import com.personal.foldbento.scenery.sceneryHeightDp
import com.personal.foldbento.voice.VoiceSessionState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class V490Test {
    private val assets = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")

    // ---- the little place ----

    private fun forecast(offset: Int = 32400): String {
        val n = 48
        return """{"elevation":612.0,"utc_offset_seconds":$offset,
            "current":{"temperature_2m":-3.4,"weather_code":73,"wind_speed_10m":18.2},
            "hourly":{"temperature_2m":[${(0 until n).joinToString { "${it - 10}.0" }}],"weather_code":[${(0 until n).joinToString { if (it in 9..12) "61" else "1" }}],
            "wind_speed_10m":[${(0 until n).joinToString { "9.0" }}],"snow_depth":[${(0 until n).joinToString { if (it == 3) "null" else "0.12" }}]},
            "daily":{"temperature_2m_max":[2.6,1.0],"temperature_2m_min":[-7.5,-4.0],"sunrise":["2027-01-02T07:46","x"],"sunset":["2027-01-02T17:24","x"]}}"""
    }

    @Test
    fun forecast_isReadForTheCardAndTheOldCardAlike() {
        val w = WeatherRepository().parseForecast(forecast(), "평창", 37.37, 128.39)
        assertTrue(w.loaded)
        assertEquals(-3, w.tempC); assertEquals("눈", w.conditionKr); assertEquals(18.2f, w.windKmh, .01f)
        assertEquals(7 + 46 / 60f, w.sunrise, .01f); assertEquals(17.4f, w.sunset, .01f)
        assertEquals(48, w.hours.size); assertEquals(12f, w.hours[0].snowCm, .01f); assertEquals("a gap is no snow", 0f, w.hours[3].snowCm, .01f)
        // Now is measured, another hour is forecast.
        assertEquals(73, w.at(null, 10f).code)
        assertEquals(61, w.at(10.5f, 3f).code); assertEquals(.5f, w.at(10.5f, 3f).tempC, .01f)
        assertEquals(14f, w.at(24f, 3f).tempC, .01f)
        // An answer without the new parts still makes a card.
        val old = WeatherRepository().parseForecast("""{"current":{"temperature_2m":5,"weather_code":0},"daily":{"temperature_2m_max":[9],"temperature_2m_min":[1]}}""", "서울", 0.0, 0.0)
        assertTrue(old.loaded && old.hours.isEmpty()); assertNull(old.utcOffsetSec); assertEquals(5f, old.at(13f, 3f).tempC, .01f)
    }

    @Test
    fun clock_isTheOneOfThePlace() {
        val utc = java.time.Instant.parse("2027-01-01T20:30:00Z").toEpochMilli()
        assertEquals(5.5f, placeClock(utc, 32400).hourOfDay(), .01f)
        assertEquals(15.5f, placeClock(utc, -18000).hourOfDay(), .01f)
        assertEquals(2, placeClock(utc, 32400).get(java.util.Calendar.DAY_OF_MONTH))
    }

    @Test
    fun town_getsItsModel() {
        mapOf(
            "서울" to Scenery.SEOUL, "송파구" to Scenery.SEOUL, "부산" to Scenery.BUSAN, "해운대구" to Scenery.BUSAN, "서귀포시" to Scenery.JEJU, "전주" to Scenery.HANOK,
            "인천" to Scenery.COAST, "속초시" to Scenery.COAST, "평창군" to Scenery.MOUNTAIN, "대구" to Scenery.CITY, "광주" to Scenery.CITY, "파리" to Scenery.CITY
        ).forEach { (town, model) -> assertEquals(town, model, sceneryFor(town)) }
        assertEquals(Scenery.MOUNTAIN, sceneryFor("라파스", 3600f))
    }

    @Test
    fun look_followsHourAndWeather() {
        fun at(h: Float, code: Int = 0, snow: Float = 0f) = SceneryLook.of(h, 6.5f, 18.5f, code, 8f, 2f, snow)
        assertTrue(at(0f).night > .95f); assertEquals(0f, at(12f).night, .01f)
        assertTrue("dusk is red", at(18.5f).skyBottom.let { it[0] > it[2] + .15f })
        assertTrue(at(12f, 65).rain == 1f && at(12f, 65).wet > .9f && at(12f, 65).snowfall == 0f)
        assertTrue(at(12f, 75).snowfall == 1f && at(12f, 75).rain == 0f && at(12f, 75).snowCover > .8f)
        assertEquals("snow lies on a clear day too", 1f, at(12f, 0, 8f).snowCover, .01f)
        assertTrue(at(12f, 45).fog == 1f); assertTrue(at(12f, 95).storm)
        assertTrue(at(0f).lightInk()); assertFalse(at(12f).lightInkBelow())
        for (h in 0..96) for (c in listOf(0, 3, 45, 63, 73, 95)) at(h / 4f, c).let { k ->
            (k.skyTop + k.skyBottom + k.light + k.lightColor + k.above + k.below).forEach { assertTrue("$h $c", it.isFinite()) }
            assertTrue("the light never comes from below", k.light[1] > .2f)
        }
        // Moving on ends, and ends where it should.
        val k = at(12f); val night = at(23f, 73); var n = 0
        while (!k.near(night)) { k.towards(night, .2f); assertTrue(n++ < 60) }
        assertTrue(k.night > .95f && k.snowfall > .75f)
    }

    @Test
    fun everyModel_isWholeAndWithinLimits() {
        val files = assets.resolve("scenery").listFiles()!!.map { it.name }.toSet()
        assertEquals(Scenery.entries.filter { it != Scenery.AUTO }.map { "${it.asset}.bin" }.toSet(), files)
        for (s in Scenery.entries) if (s != Scenery.AUTO) {
            val f = assets.resolve("scenery/${s.asset}.bin")
            f.inputStream().use { SceneryGl(it) }
            val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN); b.int
            val points = b.int; val corners = b.int; val parts = b.int; val lamps = b.int
            assertEquals(s.asset, 20L + parts * 40 + lamps * 36 + points * 16 + corners * 2, f.length())
            b.position(20 + parts * 40 + lamps * 36 + points * 16)
            repeat(corners) { assertTrue((b.short.toInt() and 0xffff) < points) }
        }
    }

    @Test
    fun card_keepsRoomForTheIsland() {
        for ((w, h, compact) in listOf(Triple(379, 340, false), Triple(379, 240, false), Triple(379, 520, false), Triple(183, 250, true), Triple(183, 170, true), Triple(440, 340, false))) {
            val (x, y, size) = SceneryView.frame(w * 3, h * 3, compact, 3f).let { Triple(it[0], it[1], it[2]) }
            assertTrue("$w x $h", size in .3f..1.05f && abs(y) < .5f && x == 0f)
        }
        assertEquals(250, sceneryHeightDp(340, true)); assertEquals(340, sceneryHeightDp(340, false))
    }

    @Test
    fun savedHomes_readBothWays() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val b = DashboardBlock(id = "s", foldMode = FoldMode.COVER, tabId = "t", type = BlockType.SCENERY_CARD, weatherCity = "파리", weatherSpot = "48.8534,2.3488", scenery = Scenery.COAST)
        assertEquals(b, json.decodeFromString<DashboardBlock>(json.encodeToString(b)))
        assertEquals("파리@48.8534,2.3488", b.weatherKey)
        assertEquals("서울", DashboardBlock(id = "o", foldMode = FoldMode.COVER, tabId = "t", type = BlockType.WEATHER_CARD).weatherKey)
        assertEquals(WeatherRepository.CURRENT_LOCATION_KEY, b.copy(weatherUseCurrentLocation = true).weatherKey)
        val before = json.decodeFromString<LauncherState>("""{"companionCharacters":["CAT_BLACK"]}""")
        assertEquals(listOf(CompanionCharacter.CAT_BLACK), before.activeCompanionCharacters())
        assertEquals("the order of what is saved by name or number stays", BlockType.entries.size - 1, BlockType.SCENERY_CARD.ordinal)
    }

    // ---- the swordsman ----

    private val tuning = CompanionTuning(heightDp = 80f, activityLevel = .6f)
    private fun stage(shift: Float = 0f, cards: Boolean = true) = CompanionStage(
        1080f, 2310f, 2.625f, 90f, 2090f,
        widgets = if (!cards) emptyList() else listOf(
            WidgetSurface("a", WorldRect(42f, 110f + shift, 1038f, 420f + shift), 50f), WidgetSurface("b", WorldRect(42f, 450f + shift, 1038f, 1010f + shift), 50f),
            WidgetSurface("c", WorldRect(42f, 1040f + shift, 530f, 1500f + shift), 50f), WidgetSurface("d", WorldRect(560f, 1040f + shift, 1038f, 1500f + shift), 50f)
        )
    )

    private fun standsSomewhere(f: SamuraiFrame, s: CompanionStage) = abs(f.y - s.floorYPx) < 1f || s.widgets.any { abs(f.y - it.rect.top) < 1f && f.x in it.rect.left..it.rect.right }

    @Test
    fun swordsman_hasEveryPicture() {
        val dir = assets.resolve("samurai")
        assertEquals(SamuraiPictures.ALL.map { "$it.webp" }.toSet(), dir.listFiles()!!.map { it.name }.toSet())
        assertTrue("small enough to carry", dir.listFiles()!!.sumOf { it.length() } < 700_000)
        for (p in SamuraiPose.entries) {
            // VP8X header: width and height less one, three bytes each.
            val b = dir.resolve("${p.file}.webp").readBytes(); fun n(i: Int) = (b[i].toInt() and 255) + (b[i + 1].toInt() and 255) * 256 + 1
            assertEquals(p.name, p.w to p.h, n(24) to n(27)); assertTrue(p.ax in 0 until p.w && p.ay in 0 until p.h)
        }
    }

    @Test
    fun swordsman_livesForHoursWithoutFloatingOrLeaving() {
        val seen = HashSet<SamuraiPose>(); var hid = 0; var cuts = 0; var ledge = 0; var rested = 0
        for (seed in 1L..12L) {
            val e = SamuraiEngine(seed); val s = stage(); e.place(s, tuning)
            var was = e.frame(); var away = 0f
            repeat(20 * 60 * 8) { i ->
                val f = e.step(.05f, s, tuning); seen += f.pose
                assertTrue("$seed/$i ${f.x} ${f.y} ${f.pose}", f.x in -250f..1330f && f.y in 90f..2400f)
                if (f.grounded) assertTrue("$seed/$i floats: $f", standsSomewhere(f, s))
                // No jump from one place to another in the open.
                if (!f.hidden && !was.hidden && f.window == null && was.window == null) assertTrue("$seed/$i $was -> $f", kotlin.math.hypot(f.x - was.x, f.y - was.y) < 320f)
                away = if (f.body(1f) == null) away + .05f else 0f
                assertTrue("gone too long", away < 6f)
                if (f.hidden && !was.hidden) hid++
                f.straw?.let { b ->
                    assertTrue(b.x in 0f..1080f)
                    assertTrue("the top waits for the sword", b.fallen < 0f || b.cut)
                    if (b.cut && was.straw?.cut == false) { cuts++; assertEquals(SamuraiPose.CUT_STOP, f.pose); assertEquals("he strikes at it", SamuraiEngine.REACH * f.tall, (b.x - f.x) * f.facing, 3f) }
                }
                if (e.onLedge) ledge++
                if (e.calm) rested++
                was = f
            }
        }
        assertEquals("every pose is used", SamuraiPose.entries.toSet(), seen)
        assertTrue("$hid $cuts $ledge", hid > 60 && cuts > 60 && ledge > 5000)
        assertTrue("he rests at least a third of the time", rested > 12 * 9600 / 3)
    }

    @Test
    fun swordsman_comesDownWhenHisCardGoes() {
        for (seed in 1L..8L) {
            val e = SamuraiEngine(seed); var s = stage(); e.place(s, tuning); var n = 0
            while (!e.onLedge && n++ < 12000) e.step(.05f, s, tuning)
            assertTrue(e.onLedge)
            // A short scroll carries him along; without the card he lands on the floor.
            s = stage(-30f); repeat(3) { e.step(.016f, s, tuning) }
            s = stage(cards = false); repeat(60) { e.step(.05f, s, tuning) }
            assertFalse(e.onLedge); val f = e.frame(); if (!f.hidden && f.window == null) assertEquals(s.floorYPx, f.y, 140f)
        }
    }

    @Test
    fun swordsman_answersTouchAndTalk() {
        val s = stage(); val e = SamuraiEngine(5); e.place(s, tuning); e.step(.05f, s, tuning)
        e.tap(false, s); var cut = false
        repeat(200) { cut = cut || e.step(.05f, s, tuning).straw?.cut == true }
        assertTrue("a tap on the body brings straw", cut)
        // Carried up and let go over a card, he stands on it; over nothing, on the floor.
        e.carry(540f, 700f); assertEquals(SamuraiPose.HANG, e.step(.016f, s, tuning).pose); e.letGo(s)
        repeat(30) { e.step(.05f, s, tuning) }
        assertTrue(standsSomewhere(e.frame(), s))
        for (seed in 1L..20L) {
            val q = SamuraiEngine(seed); q.place(s, tuning); repeat(200 + (seed * 37).toInt()) { q.step(.05f, s, tuning) }
            q.setTalking(VoiceSessionState.LISTENING); repeat(80) { q.step(.05f, s, tuning) }
            val f = q.frame(); assertNotNull("in sight while talking: $f", f.body(1f)); assertTrue("$seed $f", standsSomewhere(f, s)); assertEquals(SamuraiPose.FOLD_ARMS, f.pose)
        }
    }

    @Test
    fun reducedMotion_keepsHimStill() {
        val e = SamuraiEngine(3); val s = stage(); val quiet = tuning.copy(reducedMotion = true); e.place(s, quiet)
        val at = e.frame(true).x
        repeat(4000) { val f = e.step(.05f, s, quiet); assertEquals(at, f.x, .01f); assertEquals(1f, f.stretch, 0f); assertNull(f.straw) }
    }

    @Test
    fun narrowScreenWithoutCards_isFine() {
        val s = CompanionStage(300f, 500f, 2f, 40f, 420f); val e = SamuraiEngine(9); e.place(s, tuning)
        repeat(8000) { val f = e.step(.05f, s, tuning); assertTrue(f.x.isFinite() && f.y.isFinite()) }
    }
}

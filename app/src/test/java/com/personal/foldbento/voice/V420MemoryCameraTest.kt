package com.personal.foldbento.voice

import android.graphics.Bitmap
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V420MemoryCameraTest {

    private val day = 86_400_000L
    private val t0 = 1_767_225_600_000L // 2026-01-01T09:00 KST

    // ===== Long-term memory =====

    @Test
    fun nothingIsEverDroppedAndOldTalksAreFound() {
        val store = InMemoryConversationMemoryStore()
        store.recordTurn("작년에 부산 해운대에서 먹은 밀면이 최고였어", "또 가자", t0)
        repeat(3_000) { store.recordTurn("잡담 $it", "응", t0 + (it + 1) * day / 8) }
        assertEquals(3_001, store.listMemories().size)
        assertEquals(t0, store.search("부산에서 뭐 먹었지").first().createdAtMillis)
        assertEquals(1, store.search("", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1), limit = 50).count { it.userText.contains("부산") })
        assertTrue(store.search("내가 언제 말했지").isEmpty())
        val prompt = store.buildPromptContext()
        assertTrue("prompt stays small: ${prompt.length}", prompt.length < 4_500)
        assertTrue(prompt.contains("2989건") && prompt.contains("잡담 2999"))
        assertTrue(store.buildLocalContext("부산 여행 또 갈까").length <= 140)
        assertTrue(store.buildLocalContext("부산 여행 또 갈까").contains("밀면"))
    }

    @Test
    fun factsAreRememberedOnceAndForgottenPrecisely() {
        val store = InMemoryConversationMemoryStore()
        assertTrue(store.remember("땅콩 알레르기가 있다", t0))
        assertTrue(store.remember("땅콩 알레르기가 있다", t0 + 1))
        repeat(5) { store.recordTurn("커피 얘기 $it", "좋지", t0 + 2 + it) }
        assertEquals(6, store.listMemories().size)
        assertTrue(store.buildPromptContext().contains("[기억할 것]"))
        assertEquals(ForgetResult(0, 5), store.forget("커피"))
        assertEquals(ForgetResult(0, 0), store.forget("그거"))
        assertEquals(ForgetResult(1, 1), store.forget("땅콩 알레르기"))
        store.remember("생일은 5월이다", t0 + 20)
        store.recordTurn("내 생일 5월이야", "기억할게", t0 + 21)
        assertEquals("the fact saved during the turn goes too", 2, store.clearRecent(1))
        assertEquals(5, store.listMemories().size)
    }

    @Test
    fun fileSurvivesRestartOldFormatAndDamage() {
        val dir = Files.createTempDirectory("mem").toFile()
        val file = File(dir, "m.json")
        file.writeText("""{"entries":[{"id":"mem_1_0","createdAtMillis":1,"userText":"옛 기억","assistantText":"응","pinned":true}]}""")
        FileConversationMemoryStore { file }.recordTurn("새 기억", "응", t0)
        assertEquals(listOf("옛 기억", "새 기억"), FileConversationMemoryStore { file }.listMemories().map { it.userText })

        val broken = file.readText().dropLast(20)
        file.writeText(broken)
        val store = FileConversationMemoryStore { file }
        store.recordTurn("손상 뒤", "응", t0)
        assertEquals("damaged file is kept aside", broken, File(dir, "m.json.damaged").readText())
        store.clearAll()
        assertEquals("delete everything leaves no copy", 0, dir.listFiles()!!.size)
        dir.deleteRecursively()
    }

    @Test
    fun deleteAllNeedsAWholeCommand() {
        listOf("기억 다 지워 줘", "모리야 기억 전부 지워줘", "대화 기록 삭제해 줘", "지금까지 대화한 거 전부 지워", "메모리 초기화해 줘", "기억 모두 삭제해주세요.")
            .forEach { assertTrue(it, MemoryCommands.isClearAll(it)) }
        listOf("기억 다 지워지면 어떡해", "기억 다 지워도 돼?", "기억 지우지 마", "방금 대화 기록 지워줘", "어제 기억 다 지워줘", "사진 다 지워줘", "기억 다 지웠어?", "그 사람 기억을 지워줘")
            .forEach { assertFalse(it, MemoryCommands.isClearAll(it)) }
        assertEquals("나 땅콩 알레르기 있어", MemoryCommands.factToRemember("나 땅콩 알레르기 있어 기억해 줘"))
        assertEquals("내 동생 이름은 민수", MemoryCommands.factToRemember("내 동생 이름은 민수라고 꼭 기억해줘."))
        assertNull(MemoryCommands.factToRemember("내가 뭐 먹었는지 기억해줘"))
        assertNull(MemoryCommands.factToRemember("우리 여행 간 거 기억해?"))
    }

    // ===== Camera =====

    @Test
    fun spokenCameraCommands() {
        fun look(f: CameraFacing) = CameraCommands.Intent.Look(f)
        listOf("나 봐줘", "나 좀 봐봐", "모리야 내 얼굴 봐줘", "내 얼굴 어때?", "내 옷 오늘 어때", "셀카 모드 켜줘", "전면 카메라로 봐줘")
            .forEach { assertEquals(it, look(CameraFacing.FRONT), CameraCommands.parse(it)) }
        listOf("이거 봐봐", "이거 좀 봐줘", "뒤에 봐줘", "저기 봐봐", "반대편 봐줘", "카메라 켜줘", "후면 카메라로 봐줘")
            .forEach { assertEquals(it, look(CameraFacing.BACK), CameraCommands.parse(it)) }
        listOf("카메라 꺼", "카메라 좀 꺼줘", "이제 그만 봐", "보지 마", "이거 봐줘 아니 카메라 꺼").forEach { assertEquals(it, CameraCommands.Intent.Off, CameraCommands.parse(it)) }
        listOf("날씨 봐줘", "내 일정 봐줘", "한 번만 봐줘", "이게 뭐야?", "영화 같이 보자", "어제 누나 봤어", "하나 봐줘", "메일 봐줘")
            .forEach { assertNull(it, CameraCommands.parse(it)) }
    }

    @Test
    fun framesFollowTheUsersVoice() {
        fun count(pacer: CameraFramePacer, from: Long, to: Long, turn: Boolean, level: Float): Int =
            (from until to step 50).count { pacer.shouldSend(it, turn, level) }
        val p = CameraFramePacer(onlyWhenSpeaking = false)
        assertTrue("first frame at once", p.shouldSend(0, false, 0f))
        assertEquals("silence is slow", 4, count(p, 50, 10_050, true, .01f))
        assertTrue("speech starts", p.shouldSend(10_500, true, .2f))
        assertEquals("about one per second", 4, count(p, 10_550, 14_600, true, .2f))
        assertEquals("nothing while the AI talks", 0, count(p, 14_600, 30_000, false, .2f))
        val o = CameraFramePacer(onlyWhenSpeaking = true)
        assertTrue(o.shouldSend(0, false, 0f))
        assertEquals(0, count(o, 50, 20_000, true, .01f))
        assertTrue(o.shouldSend(20_000, true, .2f))
    }

    @Test
    fun providerMessagesMatchTheOfficialSdkShapes() {
        val jpeg = byteArrayOf(1, 2, 3)
        val video = JSONObject(GeminiLiveClient.buildCameraInputJson(jpeg)).getJSONObject("realtimeInput").getJSONObject("video")
        assertEquals("image/jpeg", video.getString("mimeType"))
        assertEquals("AQID", video.getString("data"))

        fun config(camera: Boolean) = VoiceSessionConfig(
            VoiceProvider.GEMINI_LIVE, "m", "Kore", "sys", scheduleToolEnabled = false, cameraToolEnabled = camera
        )
        assertTrue(GeminiLiveClient.buildSetupJson(config(true)).let { it.contains("camera_look") && it.contains("contextWindowCompression") })
        assertFalse(GeminiLiveClient.buildSetupJson(config(false)).let { it.contains("camera_look") || it.contains("contextWindowCompression") })

        val session = JSONObject(OpenAiRealtimeClient.buildSessionUpdateJson(config(true))).getJSONObject("session")
        assertEquals("realtime", session.getString("type"))
        assertEquals("audio/pcm", session.getJSONObject("audio").getJSONObject("input").getJSONObject("format").getString("type"))
        assertEquals("Kore", session.getJSONObject("audio").getJSONObject("output").getString("voice"))
        assertTrue(session.getJSONArray("tools").toString().contains("camera_look"))
        val item = JSONObject(OpenAiRealtimeClient.buildCameraItemJson("cam_1", jpeg)).getJSONObject("item")
        assertEquals("data:image/jpeg;base64,AQID", item.getJSONArray("content").getJSONObject(0).getString("image_url"))
        assertEquals("gpt-realtime-2.1", VoiceSettings(provider = VoiceProvider.OPENAI_REALTIME, openAiModel = "gpt-realtime").activeModel())
    }

    // ===== OpenAI wire behaviour (no network) =====

    private class Wire : okhttp3.OkHttpClient(), okhttp3.WebSocket {
        val sent = mutableListOf<JSONObject>()
        lateinit var events: okhttp3.WebSocketListener
        override fun newWebSocket(request: okhttp3.Request, listener: okhttp3.WebSocketListener): okhttp3.WebSocket {
            events = listener
            return this
        }
        override fun request() = okhttp3.Request.Builder().url("https://example.com").build()
        override fun queueSize() = 0L
        override fun send(text: String) = sent.add(JSONObject(text))
        override fun send(bytes: okio.ByteString) = true
        override fun close(code: Int, reason: String?) = true
        override fun cancel() = Unit
        fun event(json: String) = events.onMessage(this, json)
        fun creates() = sent.count { it.getString("type") == "response.create" }
    }

    private fun openAi(wire: Wire): VoiceSessionController = VoiceSessionController(
        keyStore = InMemoryApiKeyStore().apply { setKey(VoiceProvider.OPENAI_REALTIME, "sk-test-key-1234567890", false) },
        scheduleEngine = ScheduleQueryEngine(NoCalendar),
        audioEngine = Audio,
        clientFactory = { OpenAiRealtimeClient(wire) },
        scope = scope,
        memoryStore = memory
    ).also {
        assertTrue(it.toggleSession(VoiceSettings(enabled = true, provider = VoiceProvider.OPENAI_REALTIME), "모리", avatarPersona = true))
        wire.event("""{"type":"session.updated"}""")
    }

    private fun call(id: String) =
        """{"type":"response.function_call_arguments.done","call_id":"$id","name":"manage_memory","arguments":"{\"action\":\"status\"}"}"""

    @Test
    fun openAiAsksForTheSpokenAnswerOnceAndOnlyAfterTheToolResponseEnds() {
        val wire = Wire()
        val talk = openAi(wire)
        wire.event("""{"type":"input_audio_buffer.speech_started"}""")
        wire.event("""{"type":"response.created"}""")
        wire.event("""{"type":"conversation.item.input_audio_transcription.completed","transcript":"기억 몇 개야"}""")
        wire.event(call("a"))
        wire.event(call("b"))
        assertEquals("a response is still open", 0, wire.creates())
        wire.event("""{"type":"response.done","response":{"status":"completed","output":[{"type":"function_call"},{"type":"function_call"}]}}""")
        assertEquals("one request for two tool calls", 1, wire.creates())
        assertTrue("half a turn is not stored", memory.listMemories().isEmpty())
        wire.event("""{"type":"response.created"}""")
        wire.event("""{"type":"response.output_audio_transcript.delta","delta":"아직 없어"}""")
        wire.event("""{"type":"response.done","response":{"status":"completed","output":[{"type":"message"}]}}""")
        assertEquals("기억 몇 개야" to "아직 없어", memory.listMemories().single().let { it.userText to it.assistantText })
        assertEquals(1, wire.creates())
        talk.stopSession("x")
    }

    @Test
    fun openAiTranscriptMayArriveAfterTheReply() {
        val wire = Wire()
        val talk = openAi(wire)
        fun reply(text: String) {
            wire.event("""{"type":"response.created"}""")
            wire.event("""{"type":"response.output_audio_transcript.delta","delta":"$text"}""")
            wire.event("""{"type":"response.done","response":{"status":"completed","output":[{"type":"message"}]}}""")
        }
        wire.event("""{"type":"input_audio_buffer.speech_started"}""")
        reply("좋은 아침")
        val state = talk.uiState.value.sessionState
        wire.event("""{"type":"conversation.item.input_audio_transcription.completed","transcript":"안녕 모리"}""")
        assertEquals("not stuck in thinking", state, talk.uiState.value.sessionState)
        assertEquals("안녕 모리" to "좋은 아침", memory.listMemories().single().let { it.userText to it.assistantText })
        wire.event("""{"type":"input_audio_buffer.speech_started"}""")
        reply("또 봐")
        talk.stopSession("x")
        assertEquals("a reply is kept even when its question never arrives", "또 봐", memory.listMemories().last().assistantText)
    }

    private class FakeCamera(var permission: Boolean = true) : LookCamera {
        override val preview = MutableStateFlow<Bitmap?>(null)
        override val canSwitchLens = MutableStateFlow(false)
        var on: CameraFacing? = null
        var starts = 0
        var wants: () -> Boolean = { false }
        var frame: (ByteArray) -> Unit = {}
        var fail: (String) -> Unit = {}
        override fun hasPermission() = permission
        override fun start(facing: CameraFacing, wantsFrame: () -> Boolean, onFrame: (ByteArray) -> Unit, onFailure: (String) -> Unit) {
            on = facing; starts++; wants = wantsFrame; frame = onFrame; fail = onFailure
        }
        fun tick() { if (wants()) frame(byteArrayOf(7)) }
        override fun switchLens() = Unit
        override fun stop() { on = null }
        override fun offFrame() = byteArrayOf(0)
    }

    private class Client : RealtimeVoiceClient {
        val frames = mutableListOf<Byte>()
        val results = java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
        lateinit var listener: RealtimeVoiceListener
        var sid = 0L
        var config: VoiceSessionConfig? = null
        override fun connect(sessionId: Long, apiKey: String, config: VoiceSessionConfig, listener: RealtimeVoiceListener) {
            sid = sessionId; this.listener = listener; this.config = config
            listener.onSessionReady(sessionId)
        }
        override fun sendAudioPcm(pcm16Bytes: ByteArray) = Unit
        override fun sendCameraFrame(jpeg: ByteArray): Boolean = frames.add(jpeg[0])
        override fun endCamera(offFrame: ByteArray?) { frames.add(-1) }
        override fun sendToolResult(callId: String, toolName: String, payloadJson: String, triggerModelResponse: Boolean) {
            results.add(JSONObject(payloadJson))
        }
        override fun cancelResponse() = Unit
        override fun close() = Unit
        fun awaitResult(n: Int): JSONObject {
            val end = System.currentTimeMillis() + 5_000
            while (results.size < n && System.currentTimeMillis() < end) Thread.sleep(10)
            return results[n - 1]
        }
    }

    private object Audio : VoiceAudioEngine {
        override fun hasRecordPermission() = true
        override fun requestAudioFocus(onFocusLost: () -> Unit) = true
        override fun startMicCapture(sampleRateHz: Int, onPcmChunk: (ByteArray) -> Unit, onAmplitude: (Float) -> Unit) = true
        override fun setMicUploadPaused(paused: Boolean) = Unit
        override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) = Unit
        override fun flushPlayback(reason: String) = Unit
        override fun speakLocalKorean(text: String, onDone: () -> Unit) = onDone()
        override fun stopAll() = Unit
    }

    private object NoCalendar : ScheduleDataSource {
        override fun hasCalendarPermission() = false
        override fun isDeviceLocked() = false
        override fun listVisibleCalendars() = emptyList<DeviceCalendarInfo>()
        override fun queryInstances(startMillis: Long, endMillis: Long, allowedCalendarIds: Set<Long>) =
            Result.success(emptyList<ScheduleInstanceRecord>())
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val camera = FakeCamera()
    private val client = Client()
    private val memory = InMemoryConversationMemoryStore()
    private val controller = VoiceSessionController(
        keyStore = InMemoryApiKeyStore().apply { setKey(VoiceProvider.GEMINI_LIVE, "AIzaTestKey1234567890", false) },
        scheduleEngine = ScheduleQueryEngine(NoCalendar),
        audioEngine = Audio,
        clientFactory = { client },
        scope = scope,
        memoryStore = memory,
        lookCamera = camera
    )

    @After
    fun tearDown() {
        controller.stopSession("test_done")
        scope.cancel()
    }

    private fun start(allowed: Boolean = true, mori: Boolean = true, who: AvatarCharacter = AvatarCharacter.MORI) =
        assertTrue(controller.toggleSession(VoiceSettings(enabled = true, cameraLookEnabled = allowed), "모리", avatarPersona = mori, character = who))

    private fun say(text: String) = client.listener.onUserTranscript(client.sid, text)
    private fun answer(text: String) {
        client.listener.onAssistantTranscriptDelta(client.sid, text)
        client.listener.onAssistantTurnComplete(client.sid)
    }
    private fun tool(id: String, name: String, args: String) = client.listener.onToolCall(client.sid, id, name, args)

    @Test
    fun aiAloneCannotOpenTheCamera() {
        start()
        say("오늘 뭐 했어")
        tool("1", "camera_look", """{"facing":"front"}""")
        assertEquals("awaiting_user_tap", client.awaitResult(1).getString("status"))
        assertNull(camera.on)
        assertEquals(CameraFacing.FRONT, controller.cameraState.value.proposal)
        assertTrue(controller.lookWithCamera(CameraFacing.FRONT))
        assertEquals(CameraFacing.FRONT, camera.on)
    }

    @Test
    fun spokenRequestOpensItAndTheAnswerWaitsForTheFirstPicture() {
        start()
        say("이거")
        assertNull(camera.on)
        say("봐줘")
        assertEquals(CameraFacing.BACK, camera.on)
        tool("1", "camera_look", """{"facing":"back"}""")
        Thread.sleep(150)
        assertEquals("no answer before a picture", 0, client.results.size)
        camera.tick()
        assertEquals("camera_on", client.awaitResult(1).getString("status"))

        controller.stopCamera()
        say("응")
        assertNull("the same sentence does not reopen it after the user's tap", camera.on)
        assertEquals(listOf<Byte>(7, -1), client.frames)

        answer("서류에 계좌번호가 보이네")
        val saved = memory.listMemories().single()
        assertTrue(saved.userText.contains("봐줘"))
        assertFalse("what the camera saw is not stored", saved.assistantText.contains("계좌"))
        say("고마워"); answer("응")
        assertEquals("응", memory.listMemories().last().assistantText)
    }

    @Test
    fun cameraAlwaysEndsWithTheTalkAndLateFramesAreDropped() {
        start()
        assertTrue(controller.lookWithCamera(CameraFacing.BACK))
        val late = camera.frame
        controller.stopSession("x")
        assertNull(camera.on)
        assertNull(controller.cameraState.value.facing)
        late(byteArrayOf(9))
        assertTrue(client.frames.isEmpty())
        assertFalse("no talk, no camera", controller.lookWithCamera(CameraFacing.BACK))

        start()
        controller.lookWithCamera(CameraFacing.FRONT)
        camera.fail("다른 앱이 사용 중")
        assertNull(camera.on)
        assertEquals("다른 앱이 사용 중", controller.cameraState.value.message)
    }

    @Test
    fun noticePermissionAndCompanionsGateTheCamera() {
        start(allowed = false)
        say("나 봐줘")
        assertFalse(controller.lookWithCamera(CameraFacing.FRONT))
        assertFalse(client.config!!.cameraToolEnabled)
        controller.allowCamera()
        camera.permission = false
        assertFalse(controller.lookWithCamera(CameraFacing.FRONT))
        assertEquals(CameraFacing.FRONT, controller.cameraState.value.permissionFor)
        controller.onCameraPermissionResult(false)
        assertNull(camera.on)
        assertTrue(controller.cameraState.value.message.contains("권한"))
        controller.lookWithCamera(CameraFacing.FRONT)
        camera.permission = true
        controller.onCameraPermissionResult(true)
        assertEquals(CameraFacing.FRONT, camera.on)
        controller.stopSession("x")

        start(mori = false)
        assertFalse("robot and cat have no camera", controller.lookWithCamera(CameraFacing.FRONT))
        assertFalse(client.config!!.cameraToolEnabled)
    }

    @Test
    fun eachTalkIsRememberedByTheCharacterWhoHadIt() {
        start()
        assertEquals(AvatarCharacter.MORI, controller.speaker.value)
        say("오늘 수영했어"); answer("멋지다")
        controller.stopSession("x")
        start(who = AvatarCharacter.DOYUN)
        assertFalse(client.config!!.systemInstruction.contains("수영"))
        say("내 동생은 민수야")
        tool("1", "manage_memory", """{"action":"search","query":"수영"}""")
        assertEquals("not_found", client.awaitResult(1).getString("status"))
        tool("2", "manage_memory", """{"action":"remember","text":"동생 이름은 민수"}""")
        answer("기억할게")
        controller.stopSession("x")
        assertEquals(AvatarCharacter.DOYUN, memory.listMemories().last().who)
        start()
        assertTrue(client.config!!.systemInstruction.contains("수영") && client.config!!.systemInstruction.contains("민수"))
        controller.stopSession("x")
        start(mori = false)
        assertNull("the robot and the cat are nobody's character", controller.speaker.value)
    }

    @Test
    fun aiNeedsALaterYesToDeleteEverything() {
        memory.recordTurn("소중한 기억", "응", t0)
        start()
        say("요즘 기억이 가물가물해")
        tool("1", "manage_memory", """{"action":"clear_all"}""")
        tool("2", "manage_memory", """{"action":"clear_all"}""")
        assertEquals(listOf("needs_confirmation", "needs_confirmation"), client.results.map { it.getString("status") })
        answer("정말 다 지울까?")
        say("응 다 지워")
        tool("3", "manage_memory", """{"action":"clear_all"}""")
        assertEquals("cleared_all", client.results.last().getString("status"))
        answer("지웠어")
        assertTrue("the deleting turn is not stored either", memory.listMemories().isEmpty())

        say("내 동생 이름은 민수야")
        tool("4", "manage_memory", """{"action":"remember","text":"동생 이름은 민수"}""")
        answer("기억할게")
        say("동생 얘기 잊어줘")
        tool("5", "manage_memory", """{"action":"forget","query":"동생"}""")
        answer("잊었어")
        assertEquals("forgotten", client.results.last().getString("status"))
        assertTrue(memory.listMemories().isEmpty())

        memory.recordTurn("또 다른 기억", "응", t0)
        say("기억 다 지워"); say("지면 어떡해"); answer("걱정 마")
        assertEquals("fragments must not delete", 2, memory.listMemories().size)
    }
}

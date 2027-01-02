package com.personal.foldbento.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.companion.CompanionPreviewThumbnail
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import com.personal.foldbento.model.on
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.voice.AndroidPhoneStatusReader
import com.personal.foldbento.voice.AvatarCharacter
import com.personal.foldbento.voice.AvatarCharacterPicker
import com.personal.foldbento.voice.ConversationMemoryEntry
import com.personal.foldbento.voice.LocalModelStorage
import com.personal.foldbento.voice.MemoryFilter
import com.personal.foldbento.voice.VoicePicker
import com.personal.foldbento.voice.VoiceProvider
import com.personal.foldbento.voice.VoiceSettings
import com.personal.foldbento.voice.VoiceTonePreset
import com.personal.foldbento.voice.avatarProfile
import kotlin.math.abs

private val tones = listOf(
    VoiceTonePreset.FRIENDLY_CASUAL to "편한 반말", VoiceTonePreset.WARM_POLITE to "다정한 존댓말",
    VoiceTonePreset.CALM_PARTNER to "차분하고 간결하게", VoiceTonePreset.CHIC_CAT to "시크하게"
)

@Composable
internal fun FriendsPage(cx: SettingsContext) {
    val s = cx.state
    val vm = cx.vm
    val cards = s.blocks.filter { it.type == BlockType.MORI_VOICE_CARD }
    if (cards.isEmpty()) {
        val tab = s.tabs.on(cx.fold).let { all -> all.firstOrNull { it.id == cx.activeTabId && !it.isAppsDrawer } ?: all.firstOrNull { !it.isAppsDrawer } }
        SettingsCard {
            SettingRow("대화 위젯이 없습니다", "위젯을 하나 놓으면 이름과 말투, 목소리를 정할 수 있습니다")
            if (tab != null) PillLine { Pill("'${tab.title}' 탭에 추가", strong = true) { vm.addBlock(cx.fold, tab.id, BlockType.MORI_VOICE_CARD) } }
        }
        return
    }
    var who by remember { mutableStateOf(cards.first().moriCharacter) }
    val profile = s.blocks.avatarProfile(who) ?: return
    AvatarCharacterPicker(selected = who, onSelect = { vm.stopVoicePreview(); who = it })
    val name = profile.name.ifBlank { who.defaultName }
    key(who) {
        SectionLabel(name)
        SettingsCard {
            // Kept here while typing, so that the field may be empty for a moment.
            var nameDraft by remember { mutableStateOf(profile.name) }
            var noteDraft by remember { mutableStateOf(profile.note) }
            Spacer(Modifier.size(4.dp))
            FieldLine {
                Field(nameDraft, { nameDraft = it.take(20); vm.updateAvatarProfile(who) { p -> p.copy(name = nameDraft) } }, "이름", Modifier.fillMaxWidth(), who.defaultName)
            }
            SegmentRow("말투", tones, profile.tone, perRow = 2) { vm.updateAvatarProfile(who) { p -> p.copy(tone = it) } }
            FieldLine {
                Field(
                    noteDraft, { noteDraft = it.take(140); vm.updateAvatarProfile(who) { p -> p.copy(note = noteDraft) } },
                    "성격 한 줄 (선택)", Modifier.fillMaxWidth(), "예: 오랜 친구처럼 농담도 해줘", maxLines = 3
                )
            }
        }
        val provider = s.voiceSettings.provider
        SectionLabel("$name 목소리")
        if (provider.isLocalOnDevice) Note("로컬 AI는 폰에 들어 있는 한국어 목소리로 말해서 따로 고를 수 없습니다.")
        else SettingsCard {
            val preview by vm.voicePreview.collectAsState()
            val own = who.defaultVoice(provider)
            Box(Modifier.padding(14.dp)) {
                VoicePicker(
                    provider = provider,
                    selected = profile.voice.takeIf { it in provider.supportedVoices }.orEmpty(),
                    preview = preview,
                    onPreview = { vm.previewVoice(provider, it) },
                    onStop = vm::stopVoicePreview,
                    onApply = { vm.updateAvatarProfile(who) { p -> p.copy(voice = it) } },
                    inheritedVoice = own.ifBlank { s.voiceSettings.activeVoice() },
                    inheritedLabel = if (own.isBlank()) "공통" else "기본"
                )
            }
        }
    }
    Note(
        if (cards.any { it.moriCharacter == who }) "여기서 바꾸면 ${name}의 모든 위젯에 적용됩니다."
        else "지금 화면에는 $name 위젯이 없습니다. 위젯 편집에서 캐릭터를 바꾸면 이 설정으로 나옵니다."
    )
}

@Composable
internal fun AiPage(cx: SettingsContext) {
    val v = cx.state.voiceSettings
    val vm = cx.vm
    val statuses by vm.voiceProviderStatuses.collectAsState()
    val keyVersion by vm.voiceKeyVersion.collectAsState()
    val hasMic by vm.hasRecordAudioPermission.collectAsState()
    val feedback by vm.voiceVerifyFeedback.collectAsState()
    val provider = v.provider
    fun set(change: (VoiceSettings) -> VoiceSettings) = vm.updateVoiceSettings(change)

    SettingsCard {
        SwitchRow("음성 대화", if (v.enabled) "캐릭터를 두 번 누르면 시작하고 끝납니다" else "꺼짐 · 마이크와 네트워크를 쓰지 않습니다", v.enabled) { on ->
            set { it.copy(enabled = on) }
            if (on && !hasMic) cx.host.requestMic()
        }
        if (v.enabled && !hasMic) {
            Line()
            SettingRow("마이크 권한이 필요합니다", "허용해야 말을 들을 수 있습니다", trailing = { Pill("허용", strong = true, onClick = cx.host.requestMic) })
        }
        if (v.enabled && !cx.state.companionEnabled && cx.state.blocks.none { it.type == BlockType.MORI_VOICE_CARD }) {
            Line()
            SettingRow("화면에 말을 걸 상대가 없습니다", "대화 위젯을 추가하거나 홈 화면 친구들을 켜세요", onClick = { cx.open(SettingsPage.FRIENDS) })
        }
    }

    SectionLabel("쓸 AI")
    Segments(VoiceProvider.entries.map { it to it.shortName }, provider) { p -> vm.clearVoiceVerifyFeedback(); set { it.copy(provider = p) } }
    if (provider.isLocalOnDevice) LocalModelCard(cx)
    else {
        val hasKey = remember(provider, keyVersion) { vm.hasVoiceKey(provider) }
        val saved = remember(provider, keyVersion) { vm.isVoiceKeyPersisted(provider) }
        var editing by remember(provider, keyVersion) { mutableStateOf(!hasKey) }
        var draft by remember(provider, keyVersion) { mutableStateOf("") }
        SettingsCard {
            SettingRow(
                "API 키",
                if (!hasKey) "${provider.shortName} 키를 붙여넣으세요" else if (saved) "등록됨 · 이 폰에 암호화 저장" else "등록됨 · 앱을 끄면 사라집니다",
                trailing = { if (hasKey) Pill(if (editing) "취소" else "교체") { editing = !editing; draft = "" } }
            )
            if (editing) {
                FieldLine {
                    Field(
                        draft, { draft = it }, if (hasKey) "새 API 키" else "API 키", Modifier.fillMaxWidth(),
                        keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password), visual = PasswordVisualTransformation()
                    )
                }
                PillLine { Pill(if (hasKey) "키 교체" else "키 적용", strong = true, enabled = draft.isNotBlank()) { vm.saveVoiceApiKey(provider, draft) } }
            }
            Line()
            SettingRow(
                "연결 확인", feedback?.ifBlank { null } ?: aiState(cx, statuses),
                trailing = { Pill("확인", enabled = draft.isNotBlank() || hasKey) { vm.verifyVoiceConnection(provider, draft) } }
            )
            Line()
            SwitchRow(
                "키를 이 폰에 저장", if (v.saveKeyOnDevice) "암호화해서 저장 · 백업 파일에는 넣지 않음" else "꺼짐 · 앱을 끄면 키가 사라집니다", v.saveKeyOnDevice
            ) { on -> set { it.copy(saveKeyOnDevice = on) } }
            if (hasKey) {
                Line()
                DangerRow("${provider.shortName} 키 삭제", "한 번 더 물어봅니다", "이 폰에서 키를 지울까요? 다시 쓰려면 새로 붙여넣어야 합니다.", "삭제", keyVersion) { vm.deleteVoiceApiKey(provider) }
            }
        }
        Note("이용료는 등록한 API 계정에 부과될 수 있습니다. 키는 AI마다 따로 저장됩니다.")
    }

    SectionLabel("소리")
    SettingsCard {
        if (provider.isLocalOnDevice) SettingRow("공통 목소리", "로컬 AI는 폰에 들어 있는 한국어 목소리로 말합니다")
        else SettingRow("공통 목소리", "${v.activeVoice()} · 들어 보고 고르기", onClick = { cx.open(SettingsPage.VOICE) })
        Line()
        val gains = listOf(1.0f to "보통", 1.25f to "선명", 1.6f to "크게")
        SegmentRow("소리 크기", gains, gains.firstOrNull { abs(it.first - v.outputGain) < 0.12f }?.first) { g -> set { it.copy(outputGain = g) } }
        Line()
        SegmentRow("말이 없으면 끝내기", listOf(10, 15, 30).map { it to "${it}초" }, v.idleTimeoutSec) { sec -> set { it.copy(idleTimeoutSec = sec) } }
        Line()
        SettingRow("스피커 시험", "짧은 소리를 들려줍니다 · 미디어 음량 확인", trailing = { Pill("듣기") { vm.testVoiceSpeaker() } })
    }

    SectionLabel("더 보기")
    SettingsCard {
        SwitchRow(
            "카메라 같이 보기",
            "\"이거 봐줘\"라고 하면 카메라가 열립니다. 보는 동안 사진이 AI 서버로 가고 폰에는 저장하지 않습니다. 로컬 AI는 쓸 수 없습니다.",
            v.cameraLookEnabled
        ) { on -> set { it.copy(cameraLookEnabled = on) } }
        Line()
        SwitchRow("빈 곳 두 번 눌러 대화", "대화 위젯이 보이는 화면의 빈 곳에서만", v.moriEmptyHomeDoubleTap) { on -> set { it.copy(moriEmptyHomeDoubleTap = on) } }
    }
}

@Composable
private fun LocalModelCard(cx: SettingsContext) {
    val v = cx.state.voiceSettings
    val colors = LocalBentoColors.current
    val context = LocalContext.current
    val progress by cx.vm.localModelImportProgress.collectAsState()
    val model = remember(v.localModelPath) { LocalModelStorage.validateModelFile(v.localModelPath) }
    SettingsCard {
        SettingRow(
            "모델 파일",
            if (model.isValid) "${v.localModelName.ifBlank { model.fileName }} · ${LocalModelStorage.formatSize(model.sizeBytes)} · ${LocalModelStorage.engineLabelForPath(v.localModelPath)}"
            else "아래에서 파일을 내려받은 뒤 한 번만 골라 주세요 (.gguf · .task · .litertlm)",
            trailing = { Pill(if (model.isValid) "바꾸기" else "고르기", strong = !model.isValid, enabled = progress == null, onClick = cx.host.pickLocalModel) }
        )
        progress?.let { p ->
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("복사하는 중 ${(p * 100f).toInt().coerceIn(0, 100)}%", color = colors.ink, fontSize = 13.sp)
                LinearProgressIndicator(progress = { p.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = colors.solid, trackColor = colors.trough)
            }
        }
        Line()
        listOf(
            Triple("EXAONE", "LG · 한국어 · .gguf", LocalModelStorage.EXAONE_4_0_1_2B_GGUF_URL),
            Triple("HyperCLOVA", "네이버 · 한국어 · .gguf", LocalModelStorage.HYPERCLOVA_X_1_5B_GGUF_URL),
            Triple("Gemma 3n", "구글 · .task", LocalModelStorage.GEMMA_3N_E2B_URL)
        ).forEach { (name, sub, url) ->
            SettingRow("$name 내려받기", sub, onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            })
        }
        Line()
        SwitchRow("맛집 · 뉴스 검색만 Gemini 사용", "끄면 무료 뉴스, 위키, 날씨만 씁니다 (0원)", v.localUseGeminiSearchAssist) { on ->
            cx.vm.updateVoiceSettings { it.copy(localUseGeminiSearchAssist = on) }
        }
        if (model.isValid) {
            Line()
            DangerRow("모델 파일 삭제", "한 번 더 물어봅니다", "앱에 복사해 둔 모델 파일을 지울까요?", "삭제", v.localModelPath) { cx.vm.deleteLocalModel() }
        }
    }
    Note("로컬 AI는 API 키 없이 0원으로 폰 안에서 돕니다.")
}

@Composable
internal fun CommonVoicePage(cx: SettingsContext) {
    val v = cx.state.voiceSettings
    val provider = v.provider
    val preview by cx.vm.voicePreview.collectAsState()
    if (provider.isLocalOnDevice) { Note("로컬 AI는 폰에 들어 있는 한국어 목소리로 말합니다."); return }
    SettingsCard {
        Box(Modifier.padding(14.dp)) {
            VoicePicker(
                provider = provider, selected = v.activeVoice(), preview = preview,
                onPreview = { cx.vm.previewVoice(provider, it) }, onStop = cx.vm::stopVoicePreview,
                onApply = { voice -> cx.vm.updateVoiceSettings { if (provider == VoiceProvider.GEMINI_LIVE) it.copy(geminiVoice = voice) else it.copy(openAiVoice = voice) } }
            )
        }
    }
    Note("로봇 · 고양이 · 사무라이, 그리고 목소리를 따로 정하지 않은 캐릭터가 이 목소리로 말합니다.")
}

@Composable
internal fun PlansPage(cx: SettingsContext) {
    val v = cx.state.voiceSettings
    val vm = cx.vm
    val colors = LocalBentoColors.current
    val allowed by vm.hasCalendarPermission.collectAsState()
    val calendars by vm.visibleDeviceCalendars.collectAsState()
    fun set(change: (VoiceSettings) -> VoiceSettings) = vm.updateVoiceSettings(change)
    LaunchedEffect(v.scheduleReadEnabled, allowed) { if (v.scheduleReadEnabled && allowed) vm.refreshVisibleDeviceCalendars() }

    SectionLabel("일정")
    SettingsCard {
        SwitchRow("일정 읽기", "대화할 때 캘린더의 일정을 봅니다", v.scheduleReadEnabled) { on ->
            set { it.copy(scheduleReadEnabled = on) }
            if (on && !allowed) cx.host.requestCalendar() else if (on) vm.refreshVisibleDeviceCalendars()
        }
        if (v.scheduleReadEnabled && !allowed) {
            Line()
            SettingRow("캘린더 권한이 필요합니다", "허용해야 일정을 볼 수 있습니다", trailing = { Pill("허용", strong = true, onClick = cx.host.requestCalendar) })
        }
        if (v.scheduleReadEnabled && allowed) {
            Line()
            SwitchRow("일정 제목까지 읽기", null, v.speakScheduleTitles) { on -> set { it.copy(speakScheduleTitles = on) } }
            Line()
            SwitchRow("말로 일정 추가 · 수정 · 삭제", "항상 화면에서 허용을 눌러야 반영됩니다", v.scheduleWriteEnabled) { on ->
                set { it.copy(scheduleWriteEnabled = on) }
                if (on) cx.host.requestCalendar()
            }
            Line()
            SwitchRow(
                "일정을 온라인 AI에 전달", if (v.shareScheduleWithCloudAi) "비공개 일정은 보내지 않습니다" else "꺼짐 · 폰의 목소리로 직접 읽습니다", v.shareScheduleWithCloudAi
            ) { on -> set { it.copy(shareScheduleWithCloudAi = on) } }
            if (v.shareScheduleWithCloudAi) {
                Line()
                SwitchRow("장소도 전달", null, v.shareLocationWithCloudAi) { on -> set { it.copy(shareLocationWithCloudAi = on) } }
            }
        }
    }
    if (v.scheduleReadEnabled && allowed && calendars.isNotEmpty()) {
        SectionLabel(if (v.selectedCalendarIds.isEmpty()) "볼 캘린더 · 전체" else "볼 캘린더 · ${v.selectedCalendarIds.size}개")
        SettingsCard {
            calendars.groupBy { it.accountName.ifBlank { "이 폰" } }.entries.forEachIndexed { i, (account, list) ->
                if (i > 0) Line()
                Text(account, color = colors.sub, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
                list.forEach { cal ->
                    val on = v.selectedCalendarIds.isEmpty() || cal.id in v.selectedCalendarIds
                    Row(
                        Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox) { pick ->
                            set { st ->
                                val now = st.selectedCalendarIds.ifEmpty { calendars.map { it.id } }
                                st.copy(selectedCalendarIds = if (pick) (now + cal.id).distinct() else now - cal.id)
                            }
                        }.heightIn(min = 50.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(11.dp).clip(CircleShape).background(Color(cal.color)))
                        Spacer(Modifier.width(11.dp))
                        Text(cal.displayName, color = colors.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Checkbox(on, null, colors = CheckboxDefaults.colors(checkedColor = colors.solid, checkmarkColor = colors.onSolid, uncheckedColor = colors.sub))
                    }
                }
            }
        }
    }

    val access by vm.phoneAccess.collectAsState()
    LaunchedEffect(Unit) { vm.refreshPhoneAccess() }
    SectionLabel("폰에서 더 알기")
    SettingsCard {
        SwitchRow("듣는 노래", if (v.nowPlayingEnabled) "폰에서 듣던 노래의 제목과 가수를 압니다" else "꺼짐 · \"이 노래 뭐야?\"에 답하려면 켜세요", v.nowPlayingEnabled) { on ->
            set { it.copy(nowPlayingEnabled = on) }
            if (on && !access.music) cx.host.requestMusicAccess()
        }
        if (v.nowPlayingEnabled && !access.music) {
            Line()
            SettingRow(
                "알림 접근 허용이 필요합니다", "노래 정보만 쓰고 알림은 읽지 않습니다. 스위치가 흐리면 폰의 앱 정보 › ⋮ › 제한된 설정 허용을 먼저 누르세요",
                trailing = { Pill("열기", strong = true, onClick = cx.host.requestMusicAccess) }
            )
        }
        Line()
        if (AndroidPhoneStatusReader.stepsSupported) SwitchRow("걸음 수", if (v.stepsEnabled) "오늘 걸음 수를 헬스 커넥트에서 읽습니다" else "꺼짐 · \"오늘 얼마나 걸었어?\"에 답하려면 켜세요", v.stepsEnabled) { on ->
            set { it.copy(stepsEnabled = on) }
            if (on && !access.steps) cx.host.requestSteps()
        } else SettingRow("걸음 수", "안드로이드 14부터 쓸 수 있습니다")
        if (v.stepsEnabled && AndroidPhoneStatusReader.stepsSupported) {
            Line()
            if (!access.steps) SettingRow("걸음 수 권한이 필요합니다", "허용해야 오늘 걸음 수를 볼 수 있습니다", trailing = { Pill("허용", strong = true, onClick = cx.host.requestSteps) })
            else SettingRow("삼성 헬스 연결", "걸음이 안 나오면 삼성 헬스 설정에서 헬스 커넥트를 켜세요")
        }
    }

    SectionLabel("검색과 날씨")
    SettingsCard {
        SwitchRow("인터넷 검색", if (v.webSearchEnabled) "최신 정보를 찾고 출처를 보여 줍니다" else "꺼짐 · 날씨는 꺼도 알려 줍니다", v.webSearchEnabled) { on ->
            set { it.copy(webSearchEnabled = on, webSearchNoticeAck = it.webSearchNoticeAck || on) }
        }
        Line()
        val cities = listOf("서울", "부산", "삼척", "제주", "대구", "인천")
        ChipRow("날씨 지역 · ${v.defaultWeatherRegion}", cities.map { it to it }, v.defaultWeatherRegion) { city -> set { it.copy(defaultWeatherRegion = city) } }
        FieldLine {
            var region by remember(v.defaultWeatherRegion) { mutableStateOf(if (v.defaultWeatherRegion in cities) "" else v.defaultWeatherRegion) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(region, { region = it }, "다른 지역", Modifier.weight(1f), "예: 강릉")
                Pill("적용", strong = true, enabled = region.isNotBlank()) { set { it.copy(defaultWeatherRegion = region.trim()) } }
            }
        }
    }
}

@Composable
internal fun MemoryPage(cx: SettingsContext) {
    val vm = cx.vm
    val v = cx.state.voiceSettings
    val entries by vm.voiceMemoryEntries.collectAsState()
    var filter by remember { mutableStateOf(MemoryFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var shown by remember(filter, query) { mutableStateOf(20) }
    var opened by remember(filter, query) { mutableStateOf<String?>(null) }
    fun nameOf(who: AvatarCharacter) = cx.state.blocks.avatarProfile(who)?.name?.ifBlank { null } ?: who.defaultName
    fun label(f: MemoryFilter) = when (f) { MemoryFilter.ALL -> "전체"; MemoryFilter.SHARED -> "함께"; else -> nameOf(f.who!!) }

    SettingsCard {
        SwitchRow("장기 기억", "이 폰에만 저장 · 직접 지울 때만 삭제", v.conversationMemoryEnabled) { on -> vm.updateVoiceSettings { it.copy(conversationMemoryEnabled = on) } }
    }
    if (entries.isEmpty()) {
        Note("아직 저장된 기억이 없습니다. 대화는 캐릭터마다 따로 기억하고, \"기억해 줘\"라고 한 것은 둘이 함께 기억합니다. 앱을 지우거나 폰을 바꾸면 사라지니 비밀번호를 건 백업으로 옮기세요.")
        return
    }
    Segments(MemoryFilter.entries.map { it to label(it) }, filter) { filter = it }
    Field(query, { query = it }, "기억 찾기", Modifier.fillMaxWidth())
    val mine = remember(entries, filter) { entries.filter(filter::accepts) }
    val found = remember(mine, query) {
        val q = query.trim()
        if (q.isEmpty()) mine else mine.filter { it.userText.contains(q, true) || it.assistantText.contains(q, true) }
    }
    if (found.isEmpty()) Note(if (query.isBlank()) "여기에는 저장된 기억이 없습니다." else "'${query.trim()}'이(가) 들어간 기억이 없습니다.")
    else SettingsCard {
        found.take(shown).forEachIndexed { i, entry ->
            if (i > 0) Line()
            key(entry.id) {
                MemoryRow(
                    entry, entry.who?.let(::nameOf).takeIf { filter == MemoryFilter.ALL && !entry.fact }, opened == entry.id,
                    onOpen = { opened = if (opened == entry.id) null else entry.id },
                    onPin = { vm.toggleVoiceMemoryPin(entry.id) }, onDelete = { vm.deleteVoiceMemoryEntry(entry.id) }
                )
            }
        }
        if (found.size > shown) {
            Line()
            SettingRow("더 보기", "${found.size - shown}개 남음", onClick = { shown += 50 })
        }
    }
    Note("'함께'는 둘 다 아는 기억입니다. \"기억해 줘\"라고 한 것과 로봇 · 고양이 · 사무라이와 나눈 대화가 들어갑니다. 폰을 바꿀 때는 비밀번호를 건 백업으로 옮기세요.")
    if (mine.isNotEmpty()) SettingsCard {
        val title = when (filter) {
            MemoryFilter.ALL -> "기억 모두 지우기"
            MemoryFilter.SHARED -> "함께 아는 기억 모두 지우기"
            else -> "${label(filter)} 대화 모두 지우기"
        }
        DangerRow(title, "${mine.size}개 · 한 번 더 물어봅니다", "고정한 것까지 ${mine.size}개가 지워지고 되돌릴 수 없습니다.", "모두 지우기", filter to mine.size) {
            vm.deleteVoiceMemories(mine.map { it.id })
        }
    }
}

@Composable
private fun MemoryRow(entry: ConversationMemoryEntry, who: String?, open: Boolean, onOpen: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalBentoColors.current
    val time = remember(entry.createdAtMillis) {
        java.time.Instant.ofEpochMilli(entry.createdAtMillis).atZone(java.time.ZoneId.of("Asia/Seoul")).let { at ->
            val year = if (at.year == java.time.LocalDate.now(at.zone).year) "" else "${at.year}년 "
            "$year${at.monthValue}월 ${at.dayOfMonth}일 ${"%02d:%02d".format(at.hour, at.minute)}"
        }
    }
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "접기" else "고정 · 삭제", role = Role.Button, onClick = onOpen)) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 11.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    listOfNotNull("고정".takeIf { entry.pinned }, "함께".takeIf { entry.fact }, who, time).joinToString(" · "),
                    color = colors.sub, fontSize = 13.sp
                )
                val lines = if (open) Int.MAX_VALUE else 2
                if (entry.userText.isNotBlank()) Text(entry.userText, color = colors.ink, fontSize = 15.sp, lineHeight = 21.sp, maxLines = lines, overflow = TextOverflow.Ellipsis)
                if (entry.assistantText.isNotBlank()) Text(entry.assistantText, color = colors.sub, fontSize = 14.sp, lineHeight = 20.sp, maxLines = if (open) lines else 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.MoreHoriz, null, tint = colors.sub, modifier = Modifier.padding(start = 8.dp).size(22.dp))
        }
        if (open) PillLine {
            Pill(if (entry.pinned) "고정 풀기" else "고정", onClick = onPin)
            Pill("이 기억 삭제", danger = true, onClick = onDelete)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PetsPage(cx: SettingsContext) {
    val s = cx.state
    val vm = cx.vm
    val colors = LocalBentoColors.current
    SettingsCard {
        SwitchRow("홈 화면 친구들", if (s.companionEnabled) "두 번 누르면 음성 대화" else "켜면 홈 화면을 돌아다닙니다", s.companionEnabled) { vm.setCompanionEnabled(it) }
    }
    if (!s.companionEnabled) return
    val roster = s.activeCompanionCharacters()
    val hasRobot = CompanionCharacter.BAUMAN_BOT in roster
    val hasCats = roster.any { it.isCat }
    val hasSamurai = CompanionCharacter.SAMURAI in roster
    val catClothes = hasCats && !hasRobot
    val onlyCats = catClothes && !hasSamurai
    val all = roster.size >= CompanionCharacter.entries.size

    Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("누구를 부를까요 · ${roster.size}", color = colors.sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Pill(if (all) "하나만" else "모두 부르기") { vm.toggleAllCompanionCharacters() }
    }
    CompanionCharacter.entries.chunked(3).forEach { line ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            line.forEach { ch ->
                val on = ch in roster
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.weight(1f).clip(shape).background(colors.sheet).border(if (on) 2.dp else 1.dp, if (on) colors.ink else colors.line, shape)
                        .toggleable(value = on, role = Role.Checkbox) { vm.toggleCompanionCharacter(ch) }.semantics { selected = on }.padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompanionPreviewThumbnail(ch, if (on) s.companionOutfit else CompanionOutfit.NATURAL, Modifier.size(50.dp, 56.dp))
                    Text(ch.label, color = colors.ink, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
            repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    SettingsCard {
        val outfits = if (catClothes) {
            val hoodie = when (roster.first { it.isCat }) {
                CompanionCharacter.CAT_BLACK -> "연보라 후드"
                CompanionCharacter.CAT_KOSHORT -> "세이지 후드"
                CompanionCharacter.CAT_CHEESE -> "하늘색 후드"
                else -> "니트 후드"
            }
            listOf(CompanionOutfit.NATURAL to "기본", CompanionOutfit.CLASSIC_SUIT to "정장", CompanionOutfit.CHIC_HOODIE to hoodie, CompanionOutfit.WARM_OUTING to "배낭 여행복")
        } else listOf(
            CompanionOutfit.NATURAL to if (hasCats) "기본 · 후드" else "니트 후드", CompanionOutfit.CLASSIC_SUIT to "차콜 정장",
            CompanionOutfit.WARM_OUTING to "배낭 여행복", CompanionOutfit.YELLOW_RAINCOAT to if (hasCats) "후드 · 우비" else "노란 우비"
        )
        val worn = if (!catClothes && s.companionOutfit == CompanionOutfit.CHIC_HOODIE) CompanionOutfit.NATURAL else s.companionOutfit
        if (hasRobot || hasCats) {
            SegmentRow("옷", outfits, worn, perRow = 2) { vm.setCompanionOutfit(it) }
            Line()
        }
        val sizes = listOf(Triple("작게", 56f, 48f), Triple("기본", 80f, 68f), Triple("크게", 96f, 84f), Triple("최대", 112f, 100f))
        val size = if (onlyCats) s.companionCatHeightDp else s.companionHeightDp
        SegmentRow("크기", sizes.map { it to it.first }, sizes.firstOrNull { abs(size - if (onlyCats) it.third else it.second) < 4f }) { (_, robot, cat) ->
            if (hasRobot || hasSamurai) vm.setCompanionHeightDp(robot)
            if (hasCats) vm.setCompanionCatHeightDp(cat)
        }
        Line()
        val levels = listOf(0.15f to "느긋", 0.25f to "차분", 0.40f to "탐험", 0.60f to "활발")
        SegmentRow("활동량", levels, levels.firstOrNull { abs(it.first - s.companionActivityLevel) < 0.06f }?.first) { vm.setCompanionActivityLevel(it) }
        Line()
        SwitchRow("끌거나 밀면 반응", "끄면 밀기는 뒤의 위젯으로 갑니다", s.companionInteractive) { vm.setCompanionInteractive(it) }
    }
    SectionLabel("대화")
    SettingsCard {
        SegmentRow("말투", tones, s.voiceSettings.companionTonePreset, perRow = 2) { tone -> vm.updateVoiceSettings { it.copy(companionTonePreset = tone) } }
        FieldLine {
            var note by remember { mutableStateOf(s.voiceSettings.companionPersonalityNote) }
            Field(note, { note = it.take(140); vm.updateVoiceSettings { v -> v.copy(companionPersonalityNote = note) } }, "성격 한 줄 (선택)", Modifier.fillMaxWidth(), "예: 유능한 비서처럼 답해줘", maxLines = 3)
        }
    }
    SectionLabel("더 보기")
    SettingsCard {
        Spacer(Modifier.size(4.dp))
        FieldLine {
            var name by remember { mutableStateOf(s.companionCustomName) }
            Field(name, { name = it; vm.setCompanionCustomName(it) }, "부르는 이름", Modifier.fillMaxWidth(), s.companionCharacter.label)
        }
        Line()
        SwitchRow("움직임 줄이기", "배터리를 아낍니다", s.companionReducedMotion) { vm.setCompanionReducedMotion(it) }
        Line()
        SettingRow("움직임 미리보기", "설정을 닫고 20초 동안 보여 줍니다", onClick = { cx.close(); cx.host.playPetDemo() })
        Line()
        SwitchRow("위치 표시 (점검용)", "발 디딜 곳을 선으로 보여 줍니다", s.companionDebugOverlay) { vm.setCompanionDebugOverlay(it) }
    }
}

package com.personal.foldbento.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.theme.LocalBentoColors

private enum class VoiceSettingsTab(val label: String) {
    AUDIO_API("연결 · 소리"),
    TOOLS("일정 · 검색"),
    MEMORY_PRIVACY("기억 · 보안")
}

/**
 * Streamlined 3-tab Bottom Sheet for Opt-In Korean Voice AI Companion, Read-Only Calendar,
 * Live Search/Weather, and 30-Day On-Device Memory.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsBottomSheet(
    settings: VoiceSettings,
    companionEnabled: Boolean,
    providerStatuses: Map<VoiceProvider, VoiceConnectionStatus>,
    hasKeyForProvider: (VoiceProvider) -> Boolean,
    isKeyPersistedForProvider: (VoiceProvider) -> Boolean,
    keyVersion: Int,
    hasMicPermission: Boolean,
    hasCalendarPermission: Boolean,
    visibleCalendars: List<DeviceCalendarInfo>,
    verifyFeedback: String?,
    memoryCount: Int = 0,
    memoryEntries: List<ConversationMemoryEntry> = emptyList(),
    localModelImportProgress: Float? = null,
    onUpdateSettings: ((VoiceSettings) -> VoiceSettings) -> Unit,
    onSaveApiKey: (VoiceProvider, String) -> Unit,
    onDeleteApiKey: (VoiceProvider) -> Unit,
    onVerifyConnection: (VoiceProvider, String) -> Unit,
    onPickLocalModelFile: () -> Unit = {},
    onDeleteLocalModel: () -> Unit = {},
    onRequestMicPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshCalendars: () -> Unit,
    onToggleMemoryPin: (String) -> Unit = {},
    onDeleteMemoryEntry: (String) -> Unit = {},
    onClearConversationMemory: () -> Unit = {},
    onTestSpeaker: () -> Unit = {},
    onEnableCompanion: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalBentoColors.current
    val sheetBg = if (colors.isDark) Color(0xFF151821) else Color(0xFFF6F7FB)
    val cardBg = if (colors.isDark) Color(0xFF1D222E) else Color.White
    val borderCol = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    var activeTab by remember { mutableStateOf(VoiceSettingsTab.AUDIO_API) }
    var apiKeyDraft by remember(settings.provider) { mutableStateOf("") }

    LaunchedEffect(settings.scheduleReadEnabled, hasCalendarPermission) {
        if (settings.scheduleReadEnabled && hasCalendarPermission) {
            onRefreshCalendars()
        }
    }

    val activeProvider = settings.provider
    val activeStatus = providerStatuses[activeProvider] ?: VoiceConnectionStatus.UNREGISTERED
    val hasActiveKey = remember(activeProvider, keyVersion) { hasKeyForProvider(activeProvider) }
    val persistedActive = remember(activeProvider, keyVersion) { isKeyPersistedForProvider(activeProvider) }

    val statusColor = when (activeStatus) {
        VoiceConnectionStatus.READY -> Color(0xFF22C55E)
        VoiceConnectionStatus.CHECKING -> Color(0xFFF59E0B)
        VoiceConnectionStatus.UNREGISTERED -> colors.muted
        VoiceConnectionStatus.AUTH_FAILED,
        VoiceConnectionStatus.QUOTA_EXCEEDED,
        VoiceConnectionStatus.NETWORK_ERROR -> Color(0xFFEF4444)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sticky Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI 음성 대화 설정", color = colors.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("캐릭터 더블탭 대화 · 선택 기능", color = colors.muted, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onDismiss) { Text("닫기", fontSize = 12.sp) }
            }

            // Sticky 3-Tab Segmented Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.surfaceAlt)
                    .border(1.dp, borderCol, RoundedCornerShape(13.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VoiceSettingsTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.darkCard else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) colors.darkCardFg else colors.muted,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Tab Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    VoiceSettingsTab.AUDIO_API -> {
                        if (!companionEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x22F59E0B))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("캐릭터가 꺼져 있어 더블탭을 쓸 수 없습니다.", color = colors.ink, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = onEnableCompanion) { Text("켜기", fontSize = 11.sp) }
                            }
                        }

                        // Master Toggle + Mic Permission
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, if (settings.enabled) colors.accent else borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("음성 대화 활성화", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (settings.enabled) "캐릭터 더블탭으로 시작/종료" else "꺼짐 · 마이크/네트워크 미사용",
                                        color = colors.muted,
                                        fontSize = 11.sp
                                    )
                                }
                                Switch(
                                    checked = settings.enabled,
                                    onCheckedChange = { enable ->
                                        onUpdateSettings { it.copy(enabled = enable) }
                                        if (enable && !hasMicPermission) onRequestMicPermission()
                                    }
                                )
                            }
                            if (settings.enabled && !hasMicPermission) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x22EF4444))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("마이크 권한 필요", color = colors.ink, fontSize = 11.sp)
                                    Button(
                                        onClick = onRequestMicPermission,
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                    ) { Text("허용", fontSize = 11.sp) }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceAlt)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("홈 빈 곳 두 번 탭으로 모리 대화 (선택)", color = colors.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text("기본 꺼짐 · 모리 위젯이 보이는 홈 페이지의 빈 공간에서만 동작", color = colors.muted, fontSize = 10.sp)
                                }
                                Switch(
                                    checked = settings.moriEmptyHomeDoubleTap,
                                    onCheckedChange = { on -> onUpdateSettings { it.copy(moriEmptyHomeDoubleTap = on) } }
                                )
                            }
                        }

                        // Provider & API Key
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("AI 제공사 · API 키", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                                    Text(activeStatus.labelKr, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            val localValidation = remember(settings.localModelPath) {
                                LocalModelStorage.validateModelFile(settings.localModelPath)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                VoiceProvider.entries.forEach { p ->
                                    val active = settings.provider == p
                                    val pReady = if (p == VoiceProvider.LOCAL_GEMMA) {
                                        localValidation.isValid
                                    } else {
                                        remember(p, keyVersion) { hasKeyForProvider(p) }
                                    }
                                    val title = when (p) {
                                        VoiceProvider.GEMINI_LIVE -> "Gemini Live"
                                        VoiceProvider.OPENAI_REALTIME -> "GPT Realtime"
                                        VoiceProvider.LOCAL_GEMMA -> "로컬 AI"
                                    }
                                    val sub = when {
                                        p == VoiceProvider.LOCAL_GEMMA && pReady -> "모델 준비됨"
                                        p == VoiceProvider.LOCAL_GEMMA -> ".gguf / .task"
                                        pReady -> "키 등록됨"
                                        else -> "미등록"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (active) colors.darkCard else colors.surfaceAlt)
                                            .border(1.dp, if (active) colors.accent else borderCol, RoundedCornerShape(11.dp))
                                            .clickable { onUpdateSettings { it.copy(provider = p) } }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = title,
                                                color = if (active) colors.darkCardFg else colors.ink,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = sub,
                                                color = if (active) colors.darkCardFg.copy(alpha = 0.72f) else colors.muted,
                                                fontSize = 9.5.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            if (activeProvider == VoiceProvider.LOCAL_GEMMA) {
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                val openUrl: (String) -> Unit = { url ->
                                    runCatching {
                                        ctx.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(url)
                                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.surfaceAlt)
                                        .border(1.dp, borderCol, RoundedCornerShape(11.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "API 키 없이 0원으로 동작 · .gguf (EXAONE / HyperCLOVA) & .task (Gemma) 지원",
                                        color = colors.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 15.sp
                                    )
                                    Text(
                                        text = if (localValidation.isValid) {
                                            val engineBadge = LocalModelStorage.engineLabelForPath(settings.localModelPath)
                                            "연결된 모델: ${settings.localModelName.ifBlank { localValidation.fileName }}\n" +
                                                "엔진: $engineBadge · 크기: ${LocalModelStorage.formatSize(localValidation.sizeBytes)}"
                                        } else {
                                            "1) 아래 링크에서 EXAONE / HyperCLOVA (.gguf) 또는 Gemma 3n (.task) 파일을 다운받은 뒤\n2) '모델 파일 선택'으로 한 번만 지정하면 됩니다."
                                        },
                                        color = colors.ink,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    )

                                    if (localModelImportProgress != null) {
                                        val pct = (localModelImportProgress * 100f).toInt().coerceIn(0, 100)
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("모델 파일 복사 중... $pct%", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            androidx.compose.material3.LinearProgressIndicator(
                                                progress = { localModelImportProgress.coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { openUrl(LocalModelStorage.EXAONE_4_0_1_2B_GGUF_URL) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) { Text("EXAONE", fontSize = 10.5.sp, maxLines = 1) }
                                        OutlinedButton(
                                            onClick = { openUrl(LocalModelStorage.HYPERCLOVA_X_1_5B_GGUF_URL) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) { Text("HyperCLOVA", fontSize = 10.5.sp, maxLines = 1) }
                                        OutlinedButton(
                                            onClick = { openUrl(LocalModelStorage.GEMMA_3N_E2B_URL) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) { Text("Gemma 3n", fontSize = 10.5.sp, maxLines = 1) }
                                    }

                                    Button(
                                        onClick = onPickLocalModelFile,
                                        enabled = localModelImportProgress == null,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                    ) { Text("모델 파일 선택 (.gguf / .task / .litertlm)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }

                                    if (localValidation.isValid) {
                                        OutlinedButton(
                                            onClick = onDeleteLocalModel,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("연결된 로컬 모델 삭제", fontSize = 11.sp) }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("맛집 · 최신 뉴스/웹검색만 Gemini 보조 (선택)", color = colors.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                            Text("끄면 무료 Google 뉴스·위키·날씨로만 동작 (API 0원)", color = colors.muted, fontSize = 10.sp)
                                        }
                                        Switch(
                                            checked = settings.localUseGeminiSearchAssist,
                                            onCheckedChange = { on -> onUpdateSettings { it.copy(localUseGeminiSearchAssist = on) } }
                                        )
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    label = { Text(if (hasActiveKey) "새 API 키 (교체 시)" else "${activeProvider.displayName} API 키", fontSize = 12.sp) },
                                    placeholder = { Text(if (hasActiveKey) "•••••••• (등록됨)" else "API 키 붙여넣기", fontSize = 12.sp) },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            if (apiKeyDraft.isNotBlank()) {
                                                onSaveApiKey(activeProvider, apiKeyDraft)
                                                apiKeyDraft = ""
                                            }
                                        },
                                        enabled = apiKeyDraft.isNotBlank(),
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                    ) { Text(if (hasActiveKey) "키 교체" else "키 적용", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        onClick = { onVerifyConnection(activeProvider, apiKeyDraft) },
                                        enabled = apiKeyDraft.isNotBlank() || hasActiveKey,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("연결 확인", fontSize = 12.sp) }
                                }

                                if (!verifyFeedback.isNullOrBlank()) {
                                    Text(verifyFeedback, color = statusColor, fontSize = 11.sp, lineHeight = 15.sp)
                                }
                            }
                        }

                        // Companion (Robot/Cat) Persona — independent from Mori widget override
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("로봇 · 고양이 말투 및 성격", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "모리 아바타의 AI(온라인/로컬)·이름·말투는 모리 위젯 편집에서 따로 설정할 수 있습니다.",
                                color = colors.muted,
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VoiceTonePreset.entries.chunked(2).forEach { pair ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        pair.forEach { preset ->
                                            val active = settings.companionTonePreset == preset
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                    .border(1.dp, if (active) colors.accent else borderCol, RoundedCornerShape(9.dp))
                                                    .clickable { onUpdateSettings { it.copy(companionTonePreset = preset) } }
                                                    .padding(vertical = 7.dp, horizontal = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = preset.label,
                                                    color = if (active) colors.darkCardFg else colors.ink,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = settings.companionPersonalityNote,
                                onValueChange = { txt -> onUpdateSettings { it.copy(companionPersonalityNote = txt.take(140)) } },
                                label = { Text("로봇 · 고양이 성격 한 줄 메모 (선택)", fontSize = 11.5.sp) },
                                placeholder = { Text("예: 깔끔하고 유능한 비서처럼 답해줘", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Voice Tone, Speaker Gain & Test
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("목소리 · 스피커 출력", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            if (activeProvider == VoiceProvider.LOCAL_GEMMA) {
                                Text(
                                    text = "로컬 AI 모드는 기기 내장 한국어 TTS 목소리로 응답합니다.",
                                    color = colors.muted,
                                    fontSize = 11.sp
                                )
                            } else {
                                val voices = if (activeProvider == VoiceProvider.GEMINI_LIVE) {
                                    listOf("Kore", "Aoede", "Puck", "Charon")
                                } else {
                                    listOf("alloy", "coral", "shimmer", "verse")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    voices.forEach { voice ->
                                        val active = settings.activeVoice() == voice
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(1.dp, if (active) colors.accent else borderCol, RoundedCornerShape(9.dp))
                                                .clickable {
                                                    onUpdateSettings {
                                                        if (activeProvider == VoiceProvider.GEMINI_LIVE) it.copy(geminiVoice = voice)
                                                        else it.copy(openAiVoice = voice)
                                                    }
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(voice, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(1.0f to "보통 1.0x", 1.25f to "선명 1.25x", 1.6f to "크게 1.6x").forEach { (gain, lbl) ->
                                    val active = kotlin.math.abs(settings.outputGain - gain) < 0.12f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (active) colors.accent else colors.surfaceAlt)
                                            .clickable { onUpdateSettings { it.copy(outputGain = gain) } }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(lbl, color = if (active) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }

                            OutlinedButton(onClick = onTestSpeaker, modifier = Modifier.fillMaxWidth()) {
                                Text("🔊 스피커 소리 테스트 (미디어 볼륨 확인)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(10, 15, 30).forEach { sec ->
                                    val active = settings.idleTimeoutSec == sec
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (active) colors.darkCard else colors.surfaceAlt)
                                            .clickable { onUpdateSettings { it.copy(idleTimeoutSec = sec) } }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text("무응답 ${sec}초", color = if (active) colors.darkCardFg else colors.ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }
                    }

                    VoiceSettingsTab.TOOLS -> {
                        // Read-Only Calendar Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, if (settings.scheduleReadEnabled) colors.accent else borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("내 일정 읽기 (읽기 전용)", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("기본 캘린더 일정 조회 · 수정/삭제 불가", color = colors.muted, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = settings.scheduleReadEnabled,
                                    onCheckedChange = { enable ->
                                        onUpdateSettings { it.copy(scheduleReadEnabled = enable) }
                                        if (enable && !hasCalendarPermission) onRequestCalendarPermission()
                                        else if (enable) onRefreshCalendars()
                                    }
                                )
                            }

                            if (settings.scheduleReadEnabled) {
                                if (!hasCalendarPermission) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x22F59E0B))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("캘린더 읽기 권한 필요", color = colors.ink, fontSize = 11.sp)
                                        Button(
                                            onClick = onRequestCalendarPermission,
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                        ) { Text("허용", fontSize = 11.sp) }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("일정 제목 읽기", color = colors.ink, fontSize = 12.sp)
                                        Switch(
                                            checked = settings.speakScheduleTitles,
                                            onCheckedChange = { v -> onUpdateSettings { it.copy(speakScheduleTitles = v) } }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("음성으로 일정 추가·수정·삭제", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "항상 화면 승인 카드([허용]/[취소]) 확인 후 구글 캘린더에 반영",
                                                color = colors.muted,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Switch(
                                            checked = settings.scheduleWriteEnabled,
                                            onCheckedChange = { v ->
                                                onUpdateSettings { it.copy(scheduleWriteEnabled = v) }
                                                if (v) onRequestCalendarPermission()
                                            }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("클라우드 AI 요약 전달", color = colors.ink, fontSize = 12.sp)
                                            Text(
                                                text = if (settings.shareScheduleWithCloudAi) "켜짐 (비공개 일정 보호)" else "꺼짐 권장 · 기기 음성으로 직접 읽기",
                                                color = colors.muted,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Switch(
                                            checked = settings.shareScheduleWithCloudAi,
                                            onCheckedChange = { v -> onUpdateSettings { it.copy(shareScheduleWithCloudAi = v) } }
                                        )
                                    }
                                    if (settings.shareScheduleWithCloudAi) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("장소 정보도 전달", color = colors.ink, fontSize = 12.sp)
                                            Switch(
                                                checked = settings.shareLocationWithCloudAi,
                                                onCheckedChange = { v -> onUpdateSettings { it.copy(shareLocationWithCloudAi = v) } }
                                            )
                                        }
                                    }

                                    if (visibleCalendars.isNotEmpty()) {
                                        Text(
                                            text = if (settings.selectedCalendarIds.isEmpty()) "조회 캘린더 (전체)" else "조회 캘린더 (${settings.selectedCalendarIds.size}개 선택)",
                                            color = colors.muted,
                                            fontSize = 11.sp
                                        )
                                        val grouped = remember(visibleCalendars) {
                                            visibleCalendars.groupBy { it.accountName.ifBlank { "기기 로컬" } }
                                        }
                                        grouped.forEach { (account, cals) ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surfaceAlt)
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(account, color = colors.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                cals.forEach { cal ->
                                                    val isSelected = settings.selectedCalendarIds.isEmpty() || cal.id in settings.selectedCalendarIds
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                onUpdateSettings { st ->
                                                                    val base = if (st.selectedCalendarIds.isEmpty()) visibleCalendars.map { it.id }.toMutableSet()
                                                                    else st.selectedCalendarIds.toMutableSet()
                                                                    if (cal.id in base) base.remove(cal.id) else base.add(cal.id)
                                                                    st.copy(selectedCalendarIds = base.toList())
                                                                }
                                                            }
                                                            .padding(vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Checkbox(
                                                            checked = isSelected,
                                                            onCheckedChange = { checked ->
                                                                onUpdateSettings { st ->
                                                                    val base = if (st.selectedCalendarIds.isEmpty()) visibleCalendars.map { it.id }.toMutableSet()
                                                                    else st.selectedCalendarIds.toMutableSet()
                                                                    if (checked) base.add(cal.id) else base.remove(cal.id)
                                                                    st.copy(selectedCalendarIds = base.toList())
                                                                }
                                                            },
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(cal.color)))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(cal.displayName, color = colors.ink, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Live Internet Search & Default Weather Region
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, if (settings.webSearchEnabled) colors.accent else borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("최신 정보 인터넷 검색", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (settings.webSearchEnabled) "켜짐 · 출처 링크 표시" else "꺼짐 · 날씨 조회는 꺼도 동작",
                                        color = colors.muted,
                                        fontSize = 11.sp
                                    )
                                }
                                Switch(
                                    checked = settings.webSearchEnabled,
                                    onCheckedChange = { enable ->
                                        onUpdateSettings { it.copy(webSearchEnabled = enable, webSearchNoticeAck = it.webSearchNoticeAck || enable) }
                                    }
                                )
                            }

                            var regionDraft by remember(settings.defaultWeatherRegion) { mutableStateOf(settings.defaultWeatherRegion) }
                            Text("기본 날씨 지역", color = colors.muted, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = regionDraft,
                                    onValueChange = { regionDraft = it },
                                    singleLine = true,
                                    placeholder = { Text("서울", fontSize = 12.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val clean = regionDraft.trim().ifBlank { "서울" }
                                        regionDraft = clean
                                        onUpdateSettings { it.copy(defaultWeatherRegion = clean) }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                ) { Text("적용", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("서울", "부산", "삼척", "제주", "대구", "인천").forEach { city ->
                                    val active = settings.defaultWeatherRegion == city
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) colors.darkCard else colors.surfaceAlt)
                                            .clickable {
                                                regionDraft = city
                                                onUpdateSettings { it.copy(defaultWeatherRegion = city) }
                                            }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) { Text(city, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp) }
                                }
                            }
                        }
                    }

                    VoiceSettingsTab.MEMORY_PRIVACY -> {
                        // Long-term On-Device Conversation Memory
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, if (settings.conversationMemoryEnabled) colors.accent else borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("장기 기억 (직접 지울 때만 삭제)", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("이 폰에만 저장 · 앱 삭제나 폰 교체 시 사라짐 · \"기억해 줘\", \"그거 잊어줘\"", color = colors.muted, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = settings.conversationMemoryEnabled,
                                    onCheckedChange = { enable -> onUpdateSettings { it.copy(conversationMemoryEnabled = enable) } }
                                )
                            }
                            var showMemoryList by remember { mutableStateOf(false) }
                            if (memoryEntries.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showMemoryList = !showMemoryList },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (showMemoryList) "저장된 기억 목록 접기" else "저장된 기억 보기 · 고정/삭제 (${memoryEntries.size}건)",
                                        fontSize = 11.sp
                                    )
                                }
                                if (showMemoryList) {
                                    var memoryQuery by remember { mutableStateOf("") }
                                    var shownCount by remember(memoryQuery) { mutableStateOf(20) }
                                    OutlinedTextField(
                                        value = memoryQuery,
                                        onValueChange = { memoryQuery = it },
                                        label = { Text("기억 찾기", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    val matches = remember(memoryEntries, memoryQuery) {
                                        val q = memoryQuery.trim()
                                        if (q.isEmpty()) memoryEntries
                                        else memoryEntries.filter { it.userText.contains(q, true) || it.assistantText.contains(q, true) }
                                    }
                                    val fmt = remember {
                                        java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
                                            .withZone(java.time.ZoneId.of("Asia/Seoul"))
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        matches.take(shownCount).forEach { entry ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surfaceAlt)
                                                    .border(1.dp, if (entry.pinned) colors.accent else borderCol, RoundedCornerShape(10.dp))
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    val ts = fmt.format(java.time.Instant.ofEpochMilli(entry.createdAtMillis))
                                                    Text(
                                                        text = if (entry.fact) "📌 기억할 것 · $ts" else if (entry.pinned) "📌 고정 · $ts" else ts,
                                                        color = if (entry.pinned) colors.accent else colors.muted,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    if (entry.userText.isNotBlank()) {
                                                        Text(if (entry.fact) entry.userText else "Q: ${entry.userText}", color = colors.ink, fontSize = 11.sp, maxLines = 2)
                                                    }
                                                    if (entry.assistantText.isNotBlank()) {
                                                        Text("A: ${entry.assistantText}", color = colors.muted, fontSize = 10.5.sp, maxLines = 2)
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { onToggleMemoryPin(entry.id) },
                                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                                                ) { Text(if (entry.pinned) "해제" else "고정", fontSize = 10.sp) }
                                                OutlinedButton(
                                                    onClick = { onDeleteMemoryEntry(entry.id) },
                                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                                                ) { Text("삭제", fontSize = 10.sp, color = Color(0xFFEF4444)) }
                                            }
                                        }
                                        if (matches.size > shownCount) {
                                            OutlinedButton(onClick = { shownCount += 50 }, modifier = Modifier.fillMaxWidth()) {
                                                Text("더 보기 (${matches.size - shownCount}건 남음)", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            var confirmClear by remember(memoryCount) { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { if (confirmClear) onClearConversationMemory() else confirmClear = true },
                                enabled = memoryCount > 0,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (confirmClear) "한 번 더 누르면 ${memoryCount}건이 영구 삭제됩니다" else if (memoryCount > 0) "저장된 대화 기억 모두 삭제 (${memoryCount}건)" else "저장된 대화 기억 없음",
                                    fontSize = 11.sp,
                                    color = if (memoryCount > 0) Color(0xFFEF4444) else colors.muted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, if (settings.cameraLookEnabled) colors.accent else borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("모리 카메라 보기", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "켜면 \"나 봐줘\", \"이거 봐줘\"로 카메라가 열리고, 보는 동안 사진이 AI 서버로 전송됩니다. 폰에는 저장하지 않습니다. 로컬 AI는 지원하지 않습니다.",
                                    color = colors.muted,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            Switch(
                                checked = settings.cameraLookEnabled,
                                onCheckedChange = { on -> onUpdateSettings { it.copy(cameraLookEnabled = on) } }
                            )
                        }

                        // Key Storage & Credential Deletion
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("API 키 기기 암호화 저장", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (settings.saveKeyOnDevice) "Keystore AES-256-GCM 저장 (백업 제외)" else "메모리만 사용 (앱 종료 시 삭제)",
                                        color = colors.muted,
                                        fontSize = 10.sp
                                    )
                                }
                                Switch(
                                    checked = settings.saveKeyOnDevice,
                                    onCheckedChange = { persist -> onUpdateSettings { it.copy(saveKeyOnDevice = persist) } }
                                )
                            }

                            if (hasActiveKey) {
                                OutlinedButton(
                                    onClick = {
                                        apiKeyDraft = ""
                                        onDeleteApiKey(activeProvider)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${activeProvider.displayName} 키 삭제" + if (persistedActive) " (저장본 포함)" else " (메모리)",
                                        fontSize = 11.sp,
                                        color = Color(0xFFEF4444)
                                    )
                                }
                            }

                            Text(
                                text = "이용료는 등록한 API 계정에 부과될 수 있으며 제공사별 키는 분리 저장됩니다.",
                                color = colors.muted,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

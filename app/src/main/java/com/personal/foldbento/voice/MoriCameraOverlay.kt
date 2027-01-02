package com.personal.foldbento.voice

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Everything the Mori card needs to show and control the camera. */
data class MoriCameraUi(
    val state: CameraLookState = CameraLookState(),
    /** Collected only inside the card, so a new picture never redraws the whole home screen. */
    val preview: StateFlow<Bitmap?> = MutableStateFlow(null),
    val canSwitchLens: Boolean = false,
    /** The user has accepted that frames go to the AI provider. */
    val accepted: Boolean = false,
    val onLook: (CameraFacing?) -> Unit = {},
    val onAccept: (CameraFacing) -> Unit = {},
    val onSwitchLens: () -> Unit = {},
    val onDismissMessage: () -> Unit = {}
)

private val Glass = Color(0xB81B2936)
private val RecordRed = Color(0xFFEF4444)

/**
 * "나 보기 / 같이 보기" buttons during a talk, and a live preview with a red dot while the camera is on.
 * The camera never outlives its indicator: when this card is no longer on screen, it turns off.
 */
@Composable
fun MoriCameraOverlay(camera: MoriCameraUi, providerName: String, cardVisible: Boolean) {
    val facing = camera.state.facing
    val look by rememberUpdatedState(camera.onLook)
    var ownsCamera by remember { mutableStateOf(false) }
    val owns by rememberUpdatedState(ownsCamera)
    var notice by remember { mutableStateOf<CameraFacing?>(null) }

    LaunchedEffect(facing, cardVisible) {
        if (facing == null) ownsCamera = false
        else if (cardVisible) ownsCamera = true
        else if (ownsCamera) {
            delay(1_200) // a short scroll that comes back is fine
            look(null)
        }
    }
    DisposableEffect(Unit) { onDispose { if (owns) look(null) } }
    LaunchedEffect(camera.state.message, camera.state.proposal) {
        if (camera.state.message.isNotBlank()) delay(5_000) else if (camera.state.proposal != null) delay(20_000) else return@LaunchedEffect
        camera.onDismissMessage()
    }

    fun tap(target: CameraFacing) {
        if (facing == target) camera.onLook(null)
        else if (camera.accepted) camera.onLook(target)
        else notice = target
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
        val cardWidth = maxWidth
        if (facing != null) {
            Column(Modifier.align(Alignment.TopStart), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.clip(CircleShape).background(Glass).clickable { camera.onLook(null) }
                        .semantics { contentDescription = "카메라로 보는 중, 누르면 꺼집니다" }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(RecordRed))
                    Label("보는 중 · 끄기")
                }
                val shot by camera.preview.collectAsState()
                shot?.takeIf { cardWidth >= 220.dp }?.let { picture ->
                    val w: Dp = cardWidth * .3f
                    Image(
                        bitmap = picture.asImageBitmap(),
                        contentDescription = "AI에게 보이는 화면",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(w, w * 1.2f).clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = .6f), RoundedCornerShape(12.dp))
                            .clickable { camera.onLook(null) }
                    )
                }
                if (camera.canSwitchLens) Pill("다른 카메라", false) { camera.onSwitchLens() }
            }
        }
        Column(
            // Above the "듣는 중" badge that MoriWidget draws at the bottom edge.
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val hint = camera.state.message.ifBlank { if (camera.state.proposal != null) "카메라로 볼까요? 아래 버튼을 눌러 주세요" else "" }
            if (hint.isNotBlank()) {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Glass).padding(horizontal = 10.dp, vertical = 5.dp)) { Label(hint) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CameraFacing.entries.forEach { f ->
                    Pill(f.labelKr, highlighted = facing == f || camera.state.proposal == f) { tap(f) }
                }
            }
        }
    }

    notice?.let { target ->
        AlertDialog(
            onDismissRequest = { notice = null },
            title = { Text("카메라로 보여 줄까요?") },
            text = {
                Text(
                    "켜져 있는 동안 말할 때 약 1초에 한 장씩 사진이 $providerName 서버로 전송됩니다. " +
                        "폰과 대화 기억에는 사진이 저장되지 않지만, 서버에서는 제공사의 보관 정책이 적용됩니다.\n\n" +
                        "음성만 쓸 때보다 API 요금과 데이터가 더 듭니다. 화면의 '보는 중 · 끄기'를 누르거나 \"카메라 꺼\"라고 말하면 꺼집니다."
                )
            },
            confirmButton = { TextButton(onClick = { notice = null; camera.onAccept(target) }) { Text("보여 주기") } },
            dismissButton = { TextButton(onClick = { notice = null }) { Text("취소") } }
        )
    }
}

@Composable
private fun Pill(text: String, highlighted: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (highlighted) Color(0xE63B82F6) else Glass).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) { Label(text, 1) }
}

@Composable
private fun Label(text: String, lines: Int = 2) = Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = lines, softWrap = lines > 1)

package com.personal.foldbento.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.data.LockedBackup
import com.personal.foldbento.theme.LocalBentoColors

@Composable
private fun PasswordField(label: String, value: String, enabled: Boolean = true, onChange: (String) -> Unit) = OutlinedTextField(
    value = value, onValueChange = onChange, label = { Text(label, fontSize = 13.sp) }, singleLine = true, enabled = enabled,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
)

/** [onSave] gets the password, or null for a plain file without memories. */
@Composable
internal fun BackupSaveDialog(onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalBentoColors.current
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val problem = when {
        first.isEmpty() -> ""
        first.length < LockedBackup.MIN_PASSWORD -> "${LockedBackup.MIN_PASSWORD}자 이상 입력하세요"
        second.isNotEmpty() && first != second -> "두 비밀번호가 다릅니다"
        else -> ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (colors.isDark) Color(0xFF242936) else Color.White,
        titleContentColor = colors.ink, textContentColor = colors.ink,
        title = { Text("백업 저장", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("위젯 배치, 메모, 아바타와 나눈 기억을 비밀번호로 잠가 저장합니다.", fontSize = 14.sp, lineHeight = 20.sp)
                PasswordField("비밀번호", first) { first = it }
                PasswordField("비밀번호 확인", second) { second = it }
                if (problem.isNotEmpty()) Text(problem, color = Color(0xFFD9534F), fontSize = 13.sp)
                Text(
                    "비밀번호를 잊으면 아무도 열 수 없습니다. API 키와 사진 파일은 담기지 않습니다.",
                    color = colors.muted, fontSize = 12.5.sp, lineHeight = 18.sp
                )
                TextButton(onClick = { onSave(null) }) { Text("비밀번호 없이, 기억은 빼고 저장", color = colors.muted, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = first.length >= LockedBackup.MIN_PASSWORD && first == second, onClick = { onSave(first) }) {
                Text("잠가서 저장", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = colors.ink) } }
    )
}

@Composable
internal fun BackupUnlockDialog(busy: Boolean, wrong: Boolean, onUnlock: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalBentoColors.current
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (colors.isDark) Color(0xFF242936) else Color.White,
        titleContentColor = colors.ink, textContentColor = colors.ink,
        title = { Text("잠긴 백업 열기", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("위젯 배치와 메모는 백업 내용으로 바뀌고, 기억은 지금 있는 것에 더해집니다.", fontSize = 14.sp, lineHeight = 20.sp)
                PasswordField("백업할 때 정한 비밀번호", password, enabled = !busy) { password = it }
                if (wrong && !busy) Text("비밀번호가 다르거나 파일이 손상되었습니다", color = Color(0xFFD9534F), fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && password.isNotEmpty(), onClick = { onUnlock(password) }) {
                Text(if (busy) "여는 중…" else "복원", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = colors.ink) } }
    )
}

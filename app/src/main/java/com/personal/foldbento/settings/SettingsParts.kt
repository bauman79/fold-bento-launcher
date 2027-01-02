package com.personal.foldbento.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.theme.BentoColors
import com.personal.foldbento.theme.LocalBentoColors

// Settings stay solid even when the cards of the home screen are glass.
internal val BentoColors.page: Color get() = if (isDark || !isMatrix) bg else Color(0xFFF3F4F6)
internal val BentoColors.sheet: Color get() = if (isDark) surface.copy(alpha = 1f) else Color.White
internal val BentoColors.trough: Color get() = surfaceAlt.copy(alpha = if (isDark) 1f else 0.72f).compositeOver(sheet)
internal val BentoColors.line: Color get() = ink.copy(alpha = if (isDark) 0.13f else 0.10f)
internal val BentoColors.sub: Color get() = ink.copy(alpha = 0.68f)
/** Only for what deletes or resets. */
internal val BentoColors.danger: Color get() = if (isDark) Color(0xFFFF7A70) else Color(0xFFC0281F)

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text, color = LocalBentoColors.current.sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp)
    )
}

@Composable
internal fun Note(text: String) {
    Text(text, color = LocalBentoColors.current.sub, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 6.dp))
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalBentoColors.current
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.sheet).border(1.dp, colors.line, shape), content = content)
}

@Composable
internal fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalBentoColors.current.line))

@Composable
private fun RowWords(title: String, sub: String?, danger: Boolean, modifier: Modifier) {
    val colors = LocalBentoColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = if (danger) colors.danger else colors.ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
        if (!sub.isNullOrBlank()) Text(sub, color = colors.sub, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** One line of settings. An arrow shows that it opens something; [trailing] replaces it. */
@Composable
internal fun SettingRow(
    title: String,
    sub: String? = null,
    icon: ImageVector? = null,
    danger: Boolean = false,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalBentoColors.current
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) colors.trough else Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 62.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.ink, modifier = Modifier.size(23.dp))
            Spacer(Modifier.width(14.dp))
        }
        RowWords(title, sub, danger, Modifier.weight(1f))
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        } else if (onClick != null && !danger) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.sub, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
internal fun SwitchRow(title: String, sub: String? = null, on: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalBentoColors.current
    Row(
        Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 62.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowWords(title, sub, false, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = on, onCheckedChange = null, thumbContent = {},
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onSolid, checkedTrackColor = colors.solid, checkedBorderColor = colors.solid,
                uncheckedThumbColor = colors.sheet, uncheckedTrackColor = colors.ink.copy(alpha = 0.30f), uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

/** Pick one of a few. The chosen one is ink, never red. */
@Composable
internal fun <T> Segments(options: List<Pair<T, String>>, selected: T?, modifier: Modifier = Modifier, perRow: Int = 4, onSelect: (T) -> Unit) {
    val colors = LocalBentoColors.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.trough).padding(4.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (value, label) ->
                    val on = value == selected
                    Box(
                        Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp))
                            .background(if (on) colors.solid else Color.Transparent)
                            .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                            .padding(horizontal = 3.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label, color = if (on) colors.onSolid else colors.ink.copy(alpha = 0.82f), fontSize = 14.sp, lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat((if (options.size > perRow) perRow else row.size) - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun <T> SegmentRow(label: String, options: List<Pair<T, String>>, selected: T?, perRow: Int = 4, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, color = LocalBentoColors.current.sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Segments(options, selected, perRow = perRow, onSelect = onSelect)
    }
}

/** Pick one of a list whose length is not known, such as tabs or cities. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipRow(label: String, options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    val colors = LocalBentoColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (label.isNotBlank()) Text(label, color = colors.sub, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, text) ->
                val on = value == selected
                Box(
                    Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(12.dp)).background(if (on) colors.solid else colors.trough)
                        .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }.padding(horizontal = 15.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) { Text(text, color = if (on) colors.onSolid else colors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
            }
        }
    }
}

@Composable
internal fun Pill(text: String, modifier: Modifier = Modifier, strong: Boolean = false, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = LocalBentoColors.current
    val back = when {
        !enabled -> colors.trough
        strong && danger -> colors.danger
        strong -> colors.solid
        else -> colors.trough
    }
    val front = when {
        !enabled -> colors.ink.copy(alpha = 0.38f)
        strong -> colors.onSolid
        danger -> colors.danger
        else -> colors.ink
    }
    Box(
        modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(12.dp)).background(back)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 15.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = front, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

/** Buttons under a row that was opened in place. */
@Composable
internal fun PillLine(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

/** Something that cannot be taken back: the row only asks, the button that appears does it. */
@Composable
internal fun DangerRow(title: String, sub: String, question: String, action: String, key: Any? = Unit, onConfirm: () -> Unit) {
    var asking by remember(key) { mutableStateOf(false) }
    SettingRow(title, if (asking) question else sub, danger = true, onClick = { asking = !asking })
    if (asking) PillLine {
        Pill("취소") { asking = false }
        Pill(action, strong = true, danger = true) { asking = false; onConfirm() }
    }
}

@Composable
internal fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    maxLines: Int = 1,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    visual: VisualTransformation = VisualTransformation.None
) {
    val colors = LocalBentoColors.current
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier,
        label = { Text(label, fontSize = 13.sp) },
        placeholder = { Text(placeholder, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        textStyle = TextStyle(fontSize = 16.sp), singleLine = maxLines == 1, maxLines = maxLines,
        keyboardOptions = keyboard, visualTransformation = visual, shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.ink, unfocusedTextColor = colors.ink, cursorColor = colors.ink,
            focusedBorderColor = colors.ink, unfocusedBorderColor = colors.ink.copy(alpha = 0.28f),
            focusedLabelColor = colors.ink, unfocusedLabelColor = colors.sub,
            focusedPlaceholderColor = colors.sub, unfocusedPlaceholderColor = colors.sub,
            focusedContainerColor = colors.sheet, unfocusedContainerColor = colors.sheet
        )
    )
}

@Composable
internal fun FieldLine(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)) { content() }

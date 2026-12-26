package com.stencilla.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.ui.theme.StencillaIcons

/** Back arrow and serif title, same look as the Profile tab header. */
@Composable
fun SubPageHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(StencillaIcons.ChevronRight, "Back", tint = SColors.G3, modifier = Modifier.size(18.dp).rotate(180f))
        }
        Text(title.uppercase(), fontFamily = FontFamily.Serif, fontSize = 18.sp, fontWeight = FontWeight.Medium,
            color = SColors.ProfileBrand, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SColors.Surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun Heading(text: String) =
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)

@Composable
fun SideBySide(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) { first() }
        Box(Modifier.weight(1f)) { second() }
    }
}

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit,
    number: Boolean = false, decimal: Boolean = false, lines: Int = 1, error: String? = null,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = lines == 1, minLines = lines,
        isError = error != null,
        supportingText = error?.let { { Text(it, fontSize = 11.sp) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else if (number) KeyboardType.Number else KeyboardType.Text),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SColors.ProfileBrand, focusedLabelColor = SColors.ProfileBrand, unfocusedBorderColor = SColors.G6, cursorColor = SColors.ProfileBrand),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Several choices in one comma-separated field. Words the user typed before chips existed stay as extra chips. */
@Composable
fun MultiChips(title: String, options: List<ChipOption>, value: String?, onChange: (String) -> Unit) {
    val chosen = value.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val extra = chosen.filter { c -> options.none { it.value.equals(c, ignoreCase = true) } }.map { ChipOption(it, it) }
    Chips(title, options + extra, { o -> chosen.any { it.equals(o, ignoreCase = true) } }) { o ->
        val rest = chosen.filterNot { it.equals(o, ignoreCase = true) }
        onChange((if (rest.size == chosen.size) chosen + o else rest).joinToString(", "))
    }
}

@Composable
fun Chips(title: String, options: List<ChipOption>, selected: String?, onSelect: (String) -> Unit) =
    Chips(title, options, { it == selected }, onSelect)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(title: String, options: List<ChipOption>, isSelected: (String) -> Boolean, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title.isNotEmpty()) Text(title, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                val sel = isSelected(o.value)
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp))
                        .background(if (sel) SColors.ProfileBrand else SColors.Surface)
                        .border(1.dp, if (sel) SColors.ProfileBrand else SColors.G6, RoundedCornerShape(999.dp))
                        .toggleable(sel) { onSelect(o.value) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    o.swatch?.let { ColorDot(it, 12.dp) }
                    Text(o.label, fontSize = 11.sp, color = if (sel) OnBrand else SColors.G1)
                }
            }
        }
    }
}

@Composable
fun SaveButton(text: String, isSaving: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = !isSaving, shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SColors.ProfileBrand, contentColor = OnBrand),
        modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
        if (isSaving) CircularProgressIndicator(Modifier.size(18.dp), color = SColors.G3, strokeWidth = 2.dp)
        else Text(text, fontSize = 14.sp)
    }
}

/** A line that opens [content] below it. */
@Composable
fun ExpandableRow(label: String, trailing: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = if (open) "Close" else "Open") { open = !open }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }.heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, fontSize = 13.sp, color = SColors.G2, modifier = Modifier.weight(1f))
            trailing()
            Icon(StencillaIcons.ChevronRight, null, tint = SColors.G4, modifier = Modifier.size(14.dp).rotate(if (open) 90f else 0f))
        }
        if (open) content()
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(SShapes.Card).background(SColors.Surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        Text(label, fontSize = 11.sp, color = SColors.G3)
    }
}

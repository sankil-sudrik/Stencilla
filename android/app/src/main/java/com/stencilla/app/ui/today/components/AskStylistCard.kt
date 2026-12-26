package com.stencilla.app.ui.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons

/** A question in the user's own words, answered with a new look. */
@Composable
fun AskStylistCard(
    query: String,
    onQueryChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val canSend = query.isNotBlank() && !isLoading
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(bottom = 9.dp),
        ) {
            Icon(StencillaIcons.Sparkle, null, tint = SColors.BrandDark, modifier = Modifier.size(18.dp))
            Text("Ask the AI stylist", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SShapes.Field)
                .background(SColors.Surface)
                .border(1.dp, SColors.G1, SShapes.Field)
                .padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PromptField(query, onQueryChange, onSend, focusRequester, Modifier.weight(1f))
            SendButton(enabled = canSend, loading = isLoading, onClick = onSend)
        }
        if (isLoading) Text("Thinking…", style = BodyText, color = SColors.G3, modifier = Modifier.padding(top = 8.dp))
            }
}

@Composable
private fun PromptField(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                focusRequester.requestFocus()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text("What can I wear to a coffee date?", style = BodyText, color = SColors.G3)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = BodyText.copy(color = SColors.G1),
            cursorBrush = SolidColor(SColors.G1),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
    }
}

@Composable
private fun SendButton(enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    val source = rememberPressSource()
    // 52dp tap target, but only the 40dp face visibly presses
    Box(
        modifier = Modifier
            .size(52.dp)
            .alpha(if (enabled || loading) 1f else 0.5f)
            .tapTarget(source, onClick, enabled = enabled),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .pressEffect(source, SShapes.Field)
                .background(SColors.G1),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = SColors.BgPage, strokeWidth = 2.dp)
            else Icon(StencillaIcons.ArrowRight, "Send", tint = SColors.BgPage, modifier = Modifier.size(20.dp))
        }
    }
}

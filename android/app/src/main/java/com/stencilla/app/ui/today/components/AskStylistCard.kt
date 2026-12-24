package com.stencilla.app.ui.today.components

import androidx.compose.foundation.background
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
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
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
import com.stencilla.app.ui.theme.StencillaIcons

/** Lavender card with a one-line prompt field and a send button. */
@Composable
fun AskStylistCard(
    query: String,
    onQueryChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean,
    error: String?,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val canSend = query.isNotBlank() && !isLoading
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH)
            .shadow(SElevation.Level1, SShapes.Card)
            .clip(SShapes.Card)
            .background(SColors.Lavender)
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(bottom = 9.dp),
        ) {
            Icon(StencillaIcons.Sparkle, null, tint = SColors.LavenderBtn, modifier = Modifier.size(16.dp))
            Text("Ask AI Stylist", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SShapes.Field)
                .background(SColors.Surface)
                .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PromptField(query, onQueryChange, onSend, focusRequester, Modifier.weight(1f))
            SendButton(enabled = canSend, loading = isLoading, onClick = onSend)
        }
        if (isLoading) StatusLine("Thinking…", SColors.G3)
        if (error != null) StatusLine(error, SColors.Error)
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
            .heightIn(min = 34.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                focusRequester.requestFocus()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text("What can I wear to a coffee date?", fontSize = 11.sp, color = SColors.G3)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 11.sp, color = SColors.G1),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
    }
}

@Composable
private fun SendButton(enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    val source = rememberPressSource()
    // 34dp tap target, but only the 28dp face visibly presses
    Box(
        modifier = Modifier
            .size(34.dp)
            .alpha(if (enabled || loading) 1f else 0.5f)
            .tapTarget(source, onClick, enabled = enabled),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .shadow(SElevation.Level1, SShapes.Field)
                .pressEffect(source, SShapes.Field)
                .background(SColors.LavenderBtn),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(14.dp), color = OnBrand, strokeWidth = 2.dp)
            else Icon(StencillaIcons.ArrowRight, "Send", tint = OnBrand, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun StatusLine(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, fontSize = 10.sp, color = color, modifier = Modifier.padding(top = 6.dp))
}

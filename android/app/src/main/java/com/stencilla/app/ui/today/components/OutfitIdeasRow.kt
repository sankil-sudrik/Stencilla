package com.stencilla.app.ui.today.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.designsystem.pressable

/** One card in the ideas row (slots 4 to 6). */
data class OutfitIdea(val image: Any?, val placeholder: Color, val label: String? = null)

/** Horizontally scrolling row of outfit idea thumbnails. */
@Composable
fun OutfitIdeasRow(
    ideas: List<OutfitIdea>,
    onIdeaClick: (OutfitIdea) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SSpace.ScreenH),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ideas.forEach { OutfitIdeaCard(it, onClick = { onIdeaClick(it) }) }
    }
}

@Composable
fun OutfitIdeaCard(idea: OutfitIdea, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.width(100.dp).height(132.dp).shadow(SElevation.Level1, SShapes.Thumb).pressable(SShapes.Thumb, onClick)) {
        RemoteImage(
            model = idea.image,
            shape = SShapes.Thumb,
            placeholder = idea.placeholder,
            modifier = Modifier.fillMaxSize(),
        )
        idea.label?.let {
            Text(
                it, fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(Color(0x66000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

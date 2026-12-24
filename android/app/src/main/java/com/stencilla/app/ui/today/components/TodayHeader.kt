package com.stencilla.app.ui.today.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.StencillaIcons

/** Greeting + name on the left; bell and weather on the right. */
@Composable
fun TodayHeader(
    greeting: String,
    name: String,
    temperature: String,
    condition: String,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column {
            Text("$greeting,", fontSize = 12.sp, color = SColors.G3, fontWeight = FontWeight.Medium)
            Text(name, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1, lineHeight = 34.sp)
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // the 36dp bell target must not make the header taller than the design
            modifier = Modifier.layout { m, c ->
                val p = m.measure(c)
                layout(p.width, p.height - 18.dp.roundToPx()) { p.place(0, 0) }
            },
        ) {
            BellButton(onBellClick)
            WeatherChip(temperature, condition, Modifier.offset(y = (-18).dp))
        }
    }
}

@Composable
private fun BellButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .offset(x = 9.dp, y = (-9).dp)
            .size(36.dp)
            .pressable(CircleShape, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Settings, "Settings", tint = SColors.G3, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun WeatherChip(temperature: String, condition: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.End, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(StencillaIcons.CloudSun, null, tint = SColors.Sun, modifier = Modifier.size(14.dp))
            Text(temperature, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        }
        Text(condition, fontSize = 9.sp, color = SColors.G4)
    }
}

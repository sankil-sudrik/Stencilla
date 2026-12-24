package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.ListRow

data class ProfileRowItem(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** White rounded card with a title and divided rows (Preferences, Settings). */
@Composable
fun SettingsGroup(title: String, rows: List<ProfileRowItem>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH)
            .shadow(SElevation.Level1, SShapes.Sheet)
            .clip(SShapes.Sheet)
            .background(SColors.Surface),
    ) {
        Text(
            title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1,
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 8.dp),
        )
        rows.forEach {
            HorizontalDivider(color = SColors.G6, thickness = 1.dp)
            ListRow(it.icon, it.label, it.onClick)
        }
    }
}

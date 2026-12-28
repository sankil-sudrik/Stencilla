package com.stencilla.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.stencilla.app.data.repository.OutfitLook
import com.stencilla.app.data.repository.OutfitRepository
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.ListSkeleton
import com.stencilla.app.ui.designsystem.components.PageMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class OutfitHistoryViewModel @Inject constructor(repo: OutfitRepository) : ViewModel() {
    val looks: Flow<List<OutfitLook>> = repo.observeLooks()
}

@Composable
fun OutfitHistoryScreen(onBack: () -> Unit, viewModel: OutfitHistoryViewModel = hiltViewModel()) {
    val looks by viewModel.looks.collectAsState(initial = null)
    val fmt = remember { SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()) }
    Column(Modifier.fillMaxSize().background(SColors.BgPage).statusBarsPadding()) {
        SubPageHeader("Outfit ideas", onBack)
        val shown = looks
        if (shown == null) ListSkeleton(5)
        else if (shown.isEmpty()) PageMessage("No outfits yet", "Every outfit made for you is kept here. Make the first one on the Today page.") { InkButton("Go back", onBack, outlined = true) }
        else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(shown, key = { it.outfit.id }) { (o, picture, pieces) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(SColors.Surface).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutfitPicture(picture, pieces, null, Modifier.size(64.dp, 84.dp).clip(RoundedCornerShape(3.dp)))
                        Column {
                            Text(o.occasion.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.SemiBold, color = SColors.G1)
                            Text(fmt.format(Date(o.createdAt)), fontSize = 11.sp, color = SColors.G4)
                            o.reasoning?.let { Text(it, fontSize = 12.sp, color = SColors.G2, maxLines = 3) }
                        }
                    }
                }
            }
        }
    }
}

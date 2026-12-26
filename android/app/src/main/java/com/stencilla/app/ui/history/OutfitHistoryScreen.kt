package com.stencilla.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.stencilla.app.data.repository.OutfitLook
import com.stencilla.app.data.repository.OutfitRepository
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.designsystem.SColors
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutfitHistoryScreen(onBack: () -> Unit, viewModel: OutfitHistoryViewModel = hiltViewModel()) {
    val looks by viewModel.looks.collectAsState(initial = emptyList())
    val fmt = remember { SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()) }
    Scaffold(
        containerColor = SColors.BgPage,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SColors.PlannerBg),
                title = { Text("Outfit ideas") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                },
            )
        },
    ) { pad ->
        if (looks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text("No outfits yet. Generate one from Today.", color = SColors.G3)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(looks, key = { it.outfit.id }) { (o, images) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(SColors.Surface).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RemoteImage(
                            model = images.firstOrNull(),
                            shape = RoundedCornerShape(3.dp),
                            placeholder = SColors.Placeholder1,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp, 84.dp),
                        )
                        Column {
                            Text(o.occasion.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.SemiBold)
                            Text(fmt.format(Date(o.createdAt)), fontSize = 11.sp, color = SColors.G4)
                            o.reasoning?.let { Text(it, fontSize = 12.sp, color = SColors.G2, maxLines = 3) }
                        }
                    }
                }
            }
        }
    }
}

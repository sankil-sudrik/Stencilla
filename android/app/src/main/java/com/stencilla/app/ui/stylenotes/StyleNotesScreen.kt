package com.stencilla.app.ui.stylenotes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.local.db.StyleNoteEntity
import com.stencilla.app.ui.components.Field
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.InkIconButton
import com.stencilla.app.ui.theme.*

@Composable
fun StyleNotesScreen(
    onBack: () -> Unit,
    viewModel: StyleNotesViewModel = hiltViewModel(),
) {
    val notes by viewModel.notes.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<StyleNoteEntity?>(null) }

    Column(Modifier.fillMaxSize().background(SColors.BgPage).statusBarsPadding()) {
        SubPageHeader("Style notes", onBack) {
            InkIconButton(StencillaIcons.Plus, "Add note", { showAddSheet = true }, Modifier.padding(end = 12.dp), filled = true)
        }
        if (notes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Outlined.StickyNote2, contentDescription = null,
                        tint = StencillaLightGray, modifier = Modifier.size(64.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("No style notes yet", style = MaterialTheme.typography.titleMedium, color = StencillaGray)
                    Text(
                        "Tap + to jot down outfit ideas, inspiration, or style rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StencillaGray,
                        modifier = Modifier.padding(top = 6.dp, start = 32.dp, end = 32.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(notes, key = { it.id }) { note ->
                    StyleNoteCard(
                        note = note,
                        onClick = { editingNote = note },
                        onDelete = { viewModel.delete(note) },
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        NoteEditorSheet(
            initial = null,
            onSave = { title, body, tags ->
                viewModel.create(title, body, tags)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false },
        )
    }

    editingNote?.let { note ->
        NoteEditorSheet(
            initial = note,
            onSave = { title, body, tags ->
                viewModel.update(note, title, body, tags)
                editingNote = null
            },
            onDismiss = { editingNote = null },
        )
    }
}

@Composable
private fun StyleNoteCard(
    note: StyleNoteEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(3.dp),
        colors = CardDefaults.cardColors(containerColor = StencillaCardWhite),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall, color = StencillaDarkGray)
                    note.body?.takeIf { it.isNotBlank() }?.let { body ->
                        Text(
                            body, style = MaterialTheme.typography.bodySmall,
                            color = StencillaGray, maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More", tint = StencillaGray)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, border = BorderStroke(1.dp, SColors.G6)) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = { showMenu = false; onClick() },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { showMenu = false; onDelete() },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        )
                    }
                }
            }
            // Tags
            note.tags?.split(",")?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let { tagList ->
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tagList.take(4).forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(StencillaTerracottaLight)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(tag.trim(), style = MaterialTheme.typography.labelSmall, color = StencillaTerracotta)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorSheet(
    initial: StyleNoteEntity?,
    onSave: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var tags by remember { mutableStateOf(initial?.tags ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SColors.Surface) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = SSpace.ScreenH).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (initial == null) "New style note" else "Edit note", style = heading(24), color = SColors.G1)
            Field("Title", title, { title = it })
            Field("Notes (optional)", body, { body = it }, lines = 4)
            Field("Tags, e.g. minimal, summer", tags, { tags = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InkButton("Cancel", onDismiss, Modifier.weight(1f), outlined = true)
                InkButton(
                    "Save",
                    { onSave(title, body.takeIf { it.isNotBlank() }, tags.takeIf { it.isNotBlank() }) },
                    Modifier.weight(1f), enabled = title.isNotBlank(),
                )
            }
        }
    }
}

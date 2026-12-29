package com.stencilla.app.ui.closet

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.WardrobeRepository
import com.stencilla.app.util.ApiErrorParser
import com.stencilla.app.util.ImageFileUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** A piece the AI found in the photo. [twin] is the piece in the closet that it seems to be. */
data class FoundPiece(val item: ClothingItemEntity, val twin: ClothingItemEntity?, val picked: Boolean = twin == null) {
    val twinLostPhoto = twin != null && !File(ImageFileUtil.originalPath(twin.localImagePath)).exists()

    /** The new photo goes into [twin]. */
    val refills get() = twinLostPhoto && !picked
}

data class AddItemUiState(
    val selectedImageUri: Uri? = null,
    val isUploading: Boolean = false,
    val errorMessage: String? = null,
    /** Only asked for when the AI could not read the photo. */
    val category: String? = null,
    /** Waiting for the user's choice; empty when there is nothing to ask. */
    val found: List<FoundPiece> = emptyList(),
    /** A watch was in the photo too, but it needs one of its own. */
    val watchLeftOut: Boolean = false,
    val savedItemId: String? = null,
    val done: Boolean = false,
)

@HiltViewModel
class AddItemViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedState: SavedStateHandle,
    private val wardrobeRepository: WardrobeRepository,
) : ViewModel() {

    /** The piece this photo is for, when the page was opened from a piece that lost its photo. */
    val photoFor: String? = savedState["itemId"]

    private val _uiState = MutableStateFlow(AddItemUiState())
    val uiState: StateFlow<AddItemUiState> = _uiState.asStateFlow()

    fun onImageSelected(uri: Uri) {
        discardPhotos()
        _uiState.value = AddItemUiState(selectedImageUri = uri)
    }

    fun clearSelection() {
        discardPhotos()
        _uiState.value = AddItemUiState()
    }

    fun onCategoryChange(value: String) = _uiState.update { it.copy(category = value.takeIf { v -> v != it.category }) }

    fun upload() {
        val current = _uiState.value
        val uri = current.selectedImageUri ?: return
        if (current.isUploading) return
        _uiState.update { it.copy(isUploading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val item = photoFor?.let { wardrobeRepository.getItem(it) }
                val photo = wardrobeRepository.findPieces(context, uri, item?.category ?: current.category)
                val found = photo.pieces
                    .map { FoundPiece(it, item ?: wardrobeRepository.twinOf(it)) }
                    .sortedBy { it.twin != null }   // the new pieces first
                _uiState.update { it.copy(isUploading = false, found = found, watchLeftOut = photo.watchLeftOut) }
                val only = found.singleOrNull()
                if (only != null && !photo.watchLeftOut && (only.twin == null || item != null && item.category == only.item.category)) add()   // nothing to ask
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploading = false, errorMessage = ApiErrorParser.messageFor(e)) }
            }
        }
    }

    fun pick(id: String, picked: Boolean) = _uiState.update { state ->
        state.copy(found = state.found.map { if (it.item.id == id) it.copy(picked = picked) else it })
    }

    fun add() {
        val current = _uiState.value
        if (current.isUploading) return
        _uiState.update { it.copy(isUploading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val (chosen, rest) = current.found.partition { it.picked }
                val (refilled, skipped) = rest.partition { it.refills }
                wardrobeRepository.checkRoom(chosen.size)
                wardrobeRepository.save(context, chosen.map { it.item })
                refilled.forEach { wardrobeRepository.refill(it.twin!!, it.item) }
                wardrobeRepository.discard(skipped.map { it.item })
                val saved = chosen.map { it.item.id } + refilled.map { it.twin!!.id }
                _uiState.update { it.copy(isUploading = false, savedItemId = saved.singleOrNull(), done = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploading = false, errorMessage = ApiErrorParser.messageFor(e)) }
            }
        }
    }

    override fun onCleared() = discardPhotos()

    /** Camera captures and the found pieces stay in the cache until removed. A gallery photo belongs to the user and is never touched. */
    private fun discardPhotos() {
        wardrobeRepository.discard(_uiState.value.found.map { it.item })
        val uri = _uiState.value.selectedImageUri ?: return
        if (uri.authority == "${context.packageName}.fileprovider") {
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
    }
}

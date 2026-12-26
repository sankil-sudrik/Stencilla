package com.stencilla.app.ui.closet

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.repository.WardrobeRepository
import com.stencilla.app.util.ApiErrorParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddItemUiState(
    val selectedImageUri: Uri? = null,
    val isUploading: Boolean = false,
    val errorMessage: String? = null,
    /** Only asked for when the AI could not read the photo. */
    val category: String? = null,
    val savedItemId: String? = null,
)

@HiltViewModel
class AddItemViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wardrobeRepository: WardrobeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddItemUiState())
    val uiState: StateFlow<AddItemUiState> = _uiState.asStateFlow()

    fun onImageSelected(uri: Uri) {
        discardCapture()
        _uiState.value = AddItemUiState(selectedImageUri = uri)
    }

    fun clearSelection() {
        discardCapture()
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
                val item = wardrobeRepository.addItem(context, uri, current.category)
                _uiState.update { it.copy(isUploading = false, savedItemId = item.id) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploading = false, errorMessage = ApiErrorParser.messageFor(e)) }
            }
        }
    }

    override fun onCleared() = discardCapture()

    /** Camera captures stay in the cache until removed. A gallery photo belongs to the user and is never touched. */
    private fun discardCapture() {
        val uri = _uiState.value.selectedImageUri ?: return
        if (uri.authority == "${context.packageName}.fileprovider") {
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
    }
}

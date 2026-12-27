package com.stencilla.app.ui.closet

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.MannequinRepository
import com.stencilla.app.data.repository.WardrobeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: WardrobeRepository,
    private val mannequins: MannequinRepository,
) : ViewModel() {

    private val _item = MutableStateFlow<ClothingItemEntity?>(null)
    val item: StateFlow<ClothingItemEntity?> = _item.asStateFlow()

    init {
        val id: String = checkNotNull(savedState["itemId"])
        viewModelScope.launch {
            // Only the photo is followed: it may be cut out while the page is open, and what is typed here must stay.
            repository.observeItems().collect { items ->
                val stored = items.firstOrNull { it.id == id } ?: return@collect
                _item.update { it?.copy(localImagePath = stored.localImagePath) ?: stored }
            }
        }
    }

    fun nextPhoto(item: ClothingItemEntity) = repository.nextPhoto(item)

    fun switchPhoto(item: ClothingItemEntity) {
        val next = nextPhoto(item) ?: return
        viewModelScope.launch { repository.setPhoto(item.id, next) }
    }

    val drawing = mannequins.state

    fun drawAgain(item: ClothingItemEntity) {
        viewModelScope.launch { withContext(NonCancellable) { mannequins.drawAgain(item) } }
    }

    /** Every change is saved at once, also when the user leaves right after making it. */
    fun edit(change: ClothingItemEntity.() -> ClothingItemEntity) {
        val changed = _item.value?.change() ?: return
        _item.value = changed
        viewModelScope.launch { withContext(NonCancellable) { repository.updateItem(changed) } }
    }

    /** A corrected detail also answers the AI's question, and the AI's own description no longer fits. */
    fun editTags(change: ClothingItemEntity.() -> ClothingItemEntity) = edit {
        val changed = change()
        changed.copy(
            needsClarification = false, clarificationQuestion = null,
            aiImageDescription = aiImageDescription.takeIf { changed.looks() == looks() },
        )
    }

    private fun ClothingItemEntity.looks() = listOf(category, subcategory, colorPrimary, colorSecondary, pattern, material, fit)

    fun delete(onDone: () -> Unit) {
        val item = _item.value ?: return
        viewModelScope.launch {
            withContext(NonCancellable) { repository.deleteItem(item) }
            onDone()
        }
    }
}

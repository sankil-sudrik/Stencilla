package com.stencilla.app.ui.closet

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.WardrobeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: WardrobeRepository,
) : ViewModel() {

    private val _item = MutableStateFlow<ClothingItemEntity?>(null)
    val item: StateFlow<ClothingItemEntity?> = _item.asStateFlow()

    init {
        viewModelScope.launch { _item.value = repository.getItem(checkNotNull(savedState["itemId"])) }
    }

    /** Every change is saved at once, also when the user leaves right after making it. */
    fun edit(change: ClothingItemEntity.() -> ClothingItemEntity) {
        val changed = _item.value?.change() ?: return
        _item.value = changed
        viewModelScope.launch { withContext(NonCancellable) { repository.updateItem(changed) } }
    }

    /** A corrected detail also answers the AI's question. */
    fun editTags(change: ClothingItemEntity.() -> ClothingItemEntity) =
        edit { change().copy(needsClarification = false, clarificationQuestion = null) }

    fun delete(onDone: () -> Unit) {
        val item = _item.value ?: return
        viewModelScope.launch {
            withContext(NonCancellable) { repository.deleteItem(item) }
            onDone()
        }
    }
}

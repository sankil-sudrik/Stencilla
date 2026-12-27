package com.stencilla.app.ui.closet

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.MannequinRepository
import com.stencilla.app.data.repository.WardrobeRepository
import com.stencilla.app.data.repository.asDescription
import com.stencilla.app.data.repository.descriptionAfter
import com.stencilla.app.data.repository.details
import com.stencilla.app.util.ApiErrorParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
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
    @ApplicationContext private val context: Context,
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

    /** Whether the AI is looking at the photo again, and what went wrong. */
    data class Reading(val busy: Boolean = false, val error: String? = null)

    private val _reading = MutableStateFlow(Reading())
    val reading: StateFlow<Reading> = _reading.asStateFlow()

    fun readDetails() {
        val item = _item.value ?: return
        if (_reading.value.busy) return
        _reading.value = Reading(busy = true)
        viewModelScope.launch {
            _reading.value = try {
                val read = repository.readDetails(context, item)
                edit { copy(aiImageDescription = read) }
                Reading()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Reading(error = ApiErrorParser.messageFor(e))
            }
        }
    }

    fun editDetail(index: Int, value: String) = edit {
        copy(aiImageDescription = details().mapIndexed { i, line -> if (i == index) line.first to value.replace('\n', ' ').take(200) else line }.asDescription())
    }

    /** A corrected tag also answers the AI's question, and drops the details that it contradicts. */
    fun editTags(change: ClothingItemEntity.() -> ClothingItemEntity) = edit {
        val changed = change()
        changed.copy(needsClarification = false, clarificationQuestion = null, aiImageDescription = changed.descriptionAfter(this))
    }

    fun delete(onDone: () -> Unit) {
        val item = _item.value ?: return
        viewModelScope.launch {
            withContext(NonCancellable) { repository.deleteItem(item) }
            onDone()
        }
    }
}

package com.stencilla.app.ui.closet

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.title
import com.stencilla.app.data.repository.MannequinRepository
import com.stencilla.app.data.repository.WardrobeRepository
import com.stencilla.app.data.repository.correctedFrom
import com.stencilla.app.data.repository.descriptionAfter
import com.stencilla.app.data.repository.goesOnMannequin
import com.stencilla.app.data.repository.pictureText
import com.stencilla.app.data.repository.withDetail
import com.stencilla.app.data.repository.withTags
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

    /** What the mannequin picture was drawn from, as far as this page knows. */
    private var drawnFrom: String? = null

    init {
        val id: String = checkNotNull(savedState["itemId"])
        viewModelScope.launch { drawnFrom = repository.getItem(id)?.pictureText(hasPhoto = true, limit = Int.MAX_VALUE) }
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
        drawnFrom = item.pictureText(hasPhoto = true, limit = Int.MAX_VALUE)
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

    /** For pieces from before version 8, which were described in one short sentence. */
    fun readDetails() = read { item ->
        val read = repository.readAgain(context, item).aiImageDescription ?: error("No details could be read from this photo.")
        edit { copy(aiImageDescription = read) }
    }

    /** The owner says the AI read this piece wrongly: reads the photo again and draws it anew. */
    fun readAgain(wrong: String, onDone: () -> Unit) = read { item ->
        val correction = "It was read as: ${item.title.take(100)}." + if (wrong.isBlank()) "" else " The owner says: ${wrong.trim()}"
        val tags = repository.readAgain(context, item, correction)
        val changed = (_item.value ?: item).withTags(tags)   // what was typed meanwhile stays
        _item.value = changed
        drawnFrom = changed.pictureText(hasPhoto = true, limit = Int.MAX_VALUE)
        withContext(NonCancellable) {
            repository.updateItem(changed)
            mannequins.drawAgain(changed)   // also removes the wrong picture when it turns out to be an accessory
        }
        onDone()
    }

    private fun read(action: suspend (ClothingItemEntity) -> Unit) {
        val item = _item.value ?: return
        if (_reading.value.busy) return
        _reading.value = Reading(busy = true)
        viewModelScope.launch {
            _reading.value = try {
                action(item)
                Reading()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Reading(error = ApiErrorParser.messageFor(e))
            }
        }
    }

    /** Confirms the piece. Its mannequin picture is drawn again only when something visible was corrected: free pictures are few. */
    fun save() {
        editTags { this }
        val item = _item.value ?: return
        if (item.goesOnMannequin && drawnFrom != null && item.pictureText(hasPhoto = true, limit = Int.MAX_VALUE) != drawnFrom) drawAgain(item)
    }

    fun editDetail(label: String, value: String) = edit { withDetail(label, value) }

    /** A corrected tag also answers the AI's question, and drops the details that it contradicts. */
    fun editTags(change: ClothingItemEntity.() -> ClothingItemEntity) = edit {
        val changed = change().correctedFrom(this)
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

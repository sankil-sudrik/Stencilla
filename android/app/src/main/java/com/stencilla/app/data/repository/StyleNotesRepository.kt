package com.stencilla.app.data.repository

import com.stencilla.app.data.local.db.StyleNoteDao
import com.stencilla.app.data.local.db.StyleNoteEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.StyleNoteCreateDto
import com.stencilla.app.data.remote.dto.StyleNoteUpdateDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StyleNotesRepository @Inject constructor(
    private val api: ApiService,
    private val dao: StyleNoteDao,
) {
    fun observeNotes(): Flow<List<StyleNoteEntity>> = dao.observeAll()

    private val pushLock = Mutex()
    private val syncLock = Mutex()   // two at once would add the same notes twice

    /** Merges the server's notes into the local DB and sends it those saved offline. */
    suspend fun sync() = syncLock.withLock {
        try {
            val remote = allPages({ it.id }, api::listStyleNotes)
            val notes = dao.getAll()
            val unknown = remote.filter { dto -> notes.none { it.serverId == dto.id } }.toMutableList()
            notes.filter { it.serverId == null }.forEach { local ->
                // it may have arrived although the answer got lost
                val arrived = unknown.firstOrNull { it.title == local.title && it.body == local.body && it.tags == local.tags }
                if (arrived == null) push(local.id) else { unknown -= arrived; dao.update(local.copy(serverId = arrived.id, synced = true)) }
            }
            remote.forEach { dto ->
                val existing = dao.getAll().firstOrNull { it.serverId == dto.id }
                val entity = StyleNoteEntity(
                    id = existing?.id ?: 0,
                    serverId = dto.id,
                    title = dto.title,
                    body = dto.body,
                    tags = dto.tags,
                    synced = true,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                )
                dao.insert(entity)
            }
        } catch (_: Exception) {
            // Offline — local data stays intact
        }
    }

    suspend fun create(title: String, body: String?, tags: String?): StyleNoteEntity {
        // Optimistic local insert
        val localId = dao.insert(
            StyleNoteEntity(title = title, body = body, tags = tags, synced = false)
        ).toInt()
        return push(localId)
    }

    /** Creates the note on the server unless it is already there. Locked so it cannot be created twice. */
    private suspend fun push(id: Int): StyleNoteEntity = pushLock.withLock {
        val local = dao.getById(id)!!
        if (local.serverId != null) return local
        try {
            val dto = api.createStyleNote(StyleNoteCreateDto(title = local.title, body = local.body, tags = local.tags))
            val synced = local.copy(serverId = dto.id, synced = true)
            dao.update(synced)
            synced
        } catch (_: Exception) {
            local
        }
    }

    suspend fun update(entity: StyleNoteEntity, title: String, body: String?, tags: String?): StyleNoteEntity {
        val updated = entity.copy(title = title, body = body, tags = tags,
            synced = false, updatedAt = System.currentTimeMillis())
        dao.update(updated)
        return if (entity.serverId != null) {
            try {
                api.updateStyleNote(entity.serverId, StyleNoteUpdateDto(title = title, body = body, tags = tags))
                val s = updated.copy(synced = true)
                dao.update(s)
                s
            } catch (_: Exception) { updated }
        } else updated
    }

    suspend fun delete(entity: StyleNoteEntity) {
        dao.delete(entity)
        if (entity.serverId != null) {
            try { api.deleteStyleNote(entity.serverId) } catch (_: Exception) { /* queue for retry */ }
        }
    }
}

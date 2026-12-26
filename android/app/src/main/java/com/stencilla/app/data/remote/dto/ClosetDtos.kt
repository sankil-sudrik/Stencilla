package com.stencilla.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One saved piece, outfit or feedback; [data] is the JSON this app sent earlier. */
@Serializable
data class ClosetRecordDto(
    val kind: String,
    val id: String,
    val data: String,
    @SerialName("has_photo") val hasPhoto: Boolean = false,
)

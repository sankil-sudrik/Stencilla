package com.stencilla.app.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "clothing_items")
data class ClothingItemEntity(
    @PrimaryKey val id: String,
    val localImagePath: String,
    val onDeviceLabel: String? = null,
    val category: String? = null,       // "shirt", "jeans", "jacket", etc.
    val subcategory: String? = null,    // "slim-fit Oxford shirt"
    val colorPrimary: String? = null,
    val colorSecondary: String? = null,
    val colorPrimaryHex: String? = null,   // exact shade, "#RRGGBB"; the names above are used for matching
    val colorSecondaryHex: String? = null,
    val pattern: String? = null,
    val formality: String? = null,
    val season: String? = null,
    // NEW v2 fields
    val material: String? = null,       // "cotton", "denim", "leather", etc.
    val fit: String? = null,            // "slim", "regular", "oversized", etc.
    val brand: String? = null,
    val size: String? = null,
    val condition: String? = null,
    val availability: String = "available",
    val laundryState: String = "clean",
    val additionalPhotoPaths: String = "",
    val repairNote: String? = null,
    val aiImageDescription: String? = null, // AI plain-bg description for display card
    val corrections: String? = null,        // what the owner changed, one "Label: value" a line
    val needsClarification: Boolean = false,
    val clarificationQuestion: String? = null,
    val aiTagged: Boolean = false,
    val wearCount: Int = 0,
    val lastWornAt: Long? = null,
    val isFavorite: Boolean = false,
    val purchasePriceCents: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Short name for screens and screen readers, such as "Navy oxford shirt". */
val ClothingItemEntity.title: String
    get() = listOfNotNull(colorPrimary, (subcategory ?: category)?.replace('_', ' ')).filter { it.isNotBlank() }
        .joinToString(" ").replaceFirstChar { it.uppercase() }.ifEmpty { "Piece" }

/** A name for an outfit from its main colours, such as "Olive over white" or "Cream and navy". */
fun lookName(pieces: List<ClothingItemEntity>, occasion: String?): String {
    fun color(category: String) = pieces.firstOrNull { it.category == category }?.colorPrimary?.trim()?.lowercase()?.ifEmpty { null }
    val outer = color("outerwear")
    val dress = color("dress")
    val body = dress ?: color("top")
    val bottom = color("bottom")
    val name = when {
        outer != null && body != null -> if (outer == body) "all $outer" else "$outer over $body"
        dress != null -> "$dress dress"
        else -> listOfNotNull(outer ?: body, bottom).distinct().let { if (it.size == 1) "all ${it[0]}" else it.joinToString(" and ") }
    }
    return name.ifEmpty { "${occasion?.replace('_', ' ')?.ifBlank { null } ?: "Your"} look" }.replaceFirstChar { it.uppercase() }
}

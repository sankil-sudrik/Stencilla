package com.stencilla.app.data.repository

import com.stencilla.app.data.local.db.ClothingItemEntity

private val WORN = setOf("top", "bottom", "dress", "outerwear")

/** Clothes are shown on the mannequin. Shoes, bags, watches and other accessories stay as photographed. */
val ClothingItemEntity.goesOnMannequin: Boolean get() = category in WORN

private val DETAIL = Regex("([A-Z][A-Za-z ]{1,24}):(.*)")

/** What the AI saw on a piece, such as "Neckline" to "ribbed crew neck". Empty for the plain sentence that older pieces have. */
fun ClothingItemEntity.details(): List<Pair<String, String>> = detailLines(aiImageDescription)

private fun detailLines(text: String?): List<Pair<String, String>> =
    text.orEmpty().lines().mapNotNull { DETAIL.matchEntire(it)?.destructured?.let { (label, value) -> label to value.removePrefix(" ") } }

internal fun List<Pair<String, String>>.asDescription() = joinToString("\n") { (label, value) -> "$label: $value" }.ifEmpty { null }

/** Sets one detail. One the AI did not see goes first: when there is no room for all in the picture request, the last ones are left out. */
internal fun ClothingItemEntity.withDetail(label: String, value: String): ClothingItemEntity {
    val text = value.replace('\n', ' ').take(200)
    val before = details()
    val after = if (before.any { it.first == label }) before.map { if (it.first == label) label to text else it } else listOf(label to text) + before
    return copy(aiImageDescription = after.asDescription()).corrected(label, text)
}

/** What the owner changed: there the photo, or what the AI saw in it, is not to be followed. */
internal fun ClothingItemEntity.ownerCorrections() = detailLines(corrections)

private fun ClothingItemEntity.corrected(label: String, value: String?) =
    copy(corrections = (ownerCorrections().filter { it.first != label } + listOfNotNull(value?.ifBlank { null }?.let { label to it })).asDescription())

private val VISIBLE_TAGS = listOf<Pair<String, (ClothingItemEntity) -> String?>>(
    "Kind" to { it.category }, "Type" to { it.subcategory }, "Main colour" to { it.colorPrimary },
    "Second colour" to { it.colorSecondary ?: "none" }, "Pattern" to { it.pattern }, "Material" to { it.material }, "Fit" to { it.fit },
)

/** Notes which visible tags the owner changed from [before]. */
internal fun ClothingItemEntity.correctedFrom(before: ClothingItemEntity) = VISIBLE_TAGS.fold(this) { item, (label, tag) ->
    if (tag(this) == tag(before)) item else item.corrected(label, tag(this)?.replace('_', ' '))
}

/** The description without what the owner's change from [before] contradicts. */
internal fun ClothingItemEntity.descriptionAfter(before: ClothingItemEntity): String? {
    fun changed(vararg tags: (ClothingItemEntity) -> String?) = tags.any { it(this) != it(before) }
    val wrong = setOfNotNull(
        "Style".takeIf { changed({ it.category }, { it.subcategory }, { it.fit }) },
        "Leg".takeIf { changed({ it.category }, { it.fit }) },
        "Colours".takeIf { changed({ it.colorPrimary }, { it.colorSecondary }) },
        "Pattern".takeIf { changed({ it.pattern }) },
        "Fabric".takeIf { changed({ it.material }) },
    )
    return if (wrong.isEmpty()) aiImageDescription else details().filter { it.first !in wrong }.asDescription()
}

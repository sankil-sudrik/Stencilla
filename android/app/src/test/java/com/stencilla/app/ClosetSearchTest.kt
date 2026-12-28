package com.stencilla.app

import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.closet.closetSearch
import org.junit.Assert.assertEquals
import org.junit.Test

class ClosetSearchTest {
    private val closet = listOf(
        ClothingItemEntity("shirt", "", category = "top", subcategory = "oxford shirt", colorPrimary = "White"),
        ClothingItemEntity("jeans", "", category = "bottom", subcategory = "bootcut jeans", colorPrimary = "blue", brand = "Levi's"),
        ClothingItemEntity("watch", "", category = "watch", colorPrimary = "blue"),
        ClothingItemEntity("untagged", ""),
    )

    private fun find(filter: String = "All", query: String = "", smart: List<String>? = null) = closetSearch(closet, filter, smart, query).map { it.id }

    @Test fun `everything without a filter or words`() = assertEquals(closet.map { it.id }, find())

    @Test fun `every word has to match, in any order and case`() {
        assertEquals(listOf("jeans"), find(query = " JEANS  blue "))
        assertEquals(listOf("jeans", "watch"), find(query = "blue"))
        assertEquals(emptyList<String>(), find(query = "white jeans"))
    }

    @Test fun `filter and words together`() {
        assertEquals(listOf("watch"), find("Accessories", "blue"))
        assertEquals(emptyList<String>(), find("Tops", "blue"))
    }

    @Test fun `a smart category shows its own pieces, and nothing before they are known`() {
        assertEquals(listOf("shirt", "jeans"), find("Workwear", smart = listOf("shirt", "jeans")))
        assertEquals(emptyList<String>(), find("Workwear"))
    }
}

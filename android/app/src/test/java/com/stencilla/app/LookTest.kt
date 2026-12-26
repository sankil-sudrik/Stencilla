package com.stencilla.app

import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.lookName
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.ui.planner.components.DayLook
import com.stencilla.app.ui.profile.colorShares
import com.stencilla.app.ui.profile.colorsAnswer
import com.stencilla.app.ui.profile.occasionsAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LookTest {
    private fun piece(category: String, color: String?, wears: Int = 0) =
        ClothingItemEntity(id = "$category-$color-$wears", localImagePath = "", category = category, colorPrimary = color, wearCount = wears)

    @Test
    fun `a look is named after its colours`() {
        val white = piece("top", "White")
        assertEquals("Olive over white", lookName(listOf(piece("outerwear", "olive"), white), null))
        assertEquals("White and blue", lookName(listOf(white, piece("bottom", "blue")), null))
        assertEquals("All white", lookName(listOf(white, piece("bottom", "white")), null))
        assertEquals("Red dress", lookName(listOf(piece("dress", "red")), null))
        assertEquals("Smart casual look", lookName(listOf(piece("shoes", "black")), "smart_casual"))
        assertEquals("Your look", lookName(emptyList(), null))
    }

    @Test
    fun `colours are sized by wears, or by pieces before anything was worn`() {
        val worn = colorShares(listOf(piece("top", "White", 3), piece("bottom", "white ", 1), piece("shoes", "black", 6), piece("bag", "red"), piece("top", null, 9)))
        assertEquals(listOf("black" to 6, "white" to 4), worn.map { it.name to it.weight })
        assertEquals(listOf("red" to 2, "blue" to 1), colorShares(listOf(piece("top", "blue"), piece("bag", "red"), piece("top", "Red"))).map { it.name to it.weight })
        assertEquals(emptyList<Any>(), colorShares(emptyList()))
    }

    @Test
    fun `profile rows say what is set`() {
        assertEquals("Navy, avoids red", ProfileDto(preferredColors = "navy", avoidColors = "red").colorsAnswer())
        assertEquals("Smart casual, Mon, Tue", ProfileDto(formalityPreference = "smart_casual", workDays = "mon,tue").occasionsAnswer())
        assertEquals("", ProfileDto().occasionsAnswer())
    }

    @Test
    fun `a planner day says the look once`() {
        val day = LocalDate.of(2026, 1, 2)
        val pieces = listOf(piece("top", "white"))
        assertEquals("Nothing planned", DayLook(day, "Friday").summary)
        assertEquals("Tap to choose the clothes", DayLook(day, "Friday", plan = "Dinner").detail)
        assertNull(DayLook(day, "Friday", look = "All white", plan = "All white", pieces = pieces).detail)
        assertEquals("Dinner", DayLook(day, "Friday", look = "All white", plan = "Dinner", pieces = pieces).run { detail.also { assertEquals("All white", title) } })
    }
}

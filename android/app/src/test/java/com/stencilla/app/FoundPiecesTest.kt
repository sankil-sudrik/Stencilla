package com.stencilla.app

import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.looksLikeSame
import com.stencilla.app.util.ImageFileUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoundPiecesTest {
    private val tee = ClothingItemEntity(
        id = "a", localImagePath = "", category = "top", subcategory = "Crew neck T-shirt", colorPrimary = "navy", colorPrimaryHex = "#1F2A44", pattern = "solid",
    )

    @Test fun `asks only about pieces that look the same`() {
        assertTrue(looksLikeSame(tee, tee.copy(subcategory = "t-shirt", colorPrimary = "dark blue", colorPrimaryHex = "#222D4A")))
        assertTrue(looksLikeSame(tee, tee.copy(colorPrimary = "Navy", colorPrimaryHex = null)))
        assertFalse(looksLikeSame(tee, tee.copy(colorPrimary = "white", colorPrimaryHex = "#FFFFFF")))
        assertFalse(looksLikeSame(tee, tee.copy(pattern = "striped")))
        assertFalse(looksLikeSame(tee, tee.copy(subcategory = "polo")))
        assertFalse(looksLikeSame(tee, tee.copy(category = "dress")))
        assertFalse(looksLikeSame(tee.copy(colorPrimary = null, colorPrimaryHex = null), tee.copy(colorPrimary = null, colorPrimaryHex = null)))
    }

    @Test fun `a piece is cut from the photo with a small margin`() {
        assertEquals(listOf(180, 50, 620, 1150), ImageFileUtil.cropEdges(listOf(200, 50, 600, 550), 1000, 2000))
        assertEquals(listOf(0, 0, 1000, 2000), ImageFileUtil.cropEdges(listOf(0, 0, 1000, 1000), 1000, 2000))
    }

    @Test fun `every version of a picture leads back to its photo`() {
        listOf("", ImageFileUtil.CUT, ImageFileUtil.WORN).forEach { assertEquals("x/1.jpg", ImageFileUtil.originalPath("x/1.jpg$it")) }
    }
}

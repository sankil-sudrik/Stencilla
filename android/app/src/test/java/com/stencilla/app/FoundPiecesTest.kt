package com.stencilla.app

import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.dto.ClothingTagResponse
import com.stencilla.app.data.repository.looksLikeSame
import com.stencilla.app.data.repository.withTags
import com.stencilla.app.ui.closet.FoundPiece
import com.stencilla.app.util.ImageFileUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test fun `reading a photo again replaces what the AI saw and nothing else`() {
        val worn = tee.copy(brand = "Acme", size = "M", wearCount = 4, isFavorite = true, laundryState = "dirty", aiImageDescription = "Neckline: crew neck", fit = "slim")
        val read = worn.withTags(ClothingTagResponse(category = "dress", subcategory = "shirt dress", colorPrimary = "green"))
        assertEquals(
            worn.copy(
                category = "dress", subcategory = "shirt dress", colorPrimary = "green", colorPrimaryHex = null, pattern = null, fit = null,
                aiImageDescription = null, needsClarification = true,
            ),
            read,
        )
        assertEquals("top", worn.withTags(ClothingTagResponse()).category)
    }

    @Test fun `a new photo goes into the piece that lost its own`() {
        val photo = File.createTempFile("piece", ".jpg").apply { deleteOnExit() }
        val kept = tee.copy(localImagePath = photo.path + ImageFileUtil.WORN)
        val lost = tee.copy(localImagePath = photo.path + "gone.jpg")
        assertTrue(FoundPiece(tee, lost).refills)
        assertFalse(FoundPiece(tee, lost).copy(picked = true).refills)   // the user said it is another piece
        assertFalse(FoundPiece(tee, kept).refills)
        assertFalse(FoundPiece(tee, null).refills)
    }

    @Test fun `a piece is cut from the photo with a small margin`() {
        assertEquals(listOf(180, 50, 620, 1150), ImageFileUtil.cropEdges(listOf(200, 50, 600, 550), 1000, 2000))
        assertEquals(listOf(0, 0, 1000, 2000), ImageFileUtil.cropEdges(listOf(0, 0, 1000, 1000), 1000, 2000))
    }

    @Test fun `every version of a picture leads back to its photo`() {
        listOf("", ImageFileUtil.CUT, ImageFileUtil.WORN).forEach { assertEquals("x/1.jpg", ImageFileUtil.originalPath("x/1.jpg$it")) }
    }
}

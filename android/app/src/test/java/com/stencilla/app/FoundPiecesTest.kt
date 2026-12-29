package com.stencilla.app

import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.dto.ClothingTagResponse
import com.stencilla.app.data.repository.looksLikeSame
import com.stencilla.app.data.repository.noRoom
import com.stencilla.app.data.repository.withTags
import com.stencilla.app.data.repository.withoutSmallWatches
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
        assertFalse(looksLikeSame(tee, tee.copy(subcategory = "crew neck sweater")))
        assertFalse(looksLikeSame(tee.copy(pattern = null), tee.copy(pattern = null)))
        assertFalse(looksLikeSame(tee.copy(colorPrimary = "blue", colorPrimaryHex = "#1F2A84"), tee.copy(colorPrimary = "blue", colorPrimaryHex = "#A9C4EB")))
        assertFalse(looksLikeSame(tee.copy(colorPrimary = null, colorPrimaryHex = null), tee.copy(colorPrimary = null, colorPrimaryHex = null)))
    }

    @Test fun `a white shirt is never taken for black joggers`() {
        val shirt = tee.copy(subcategory = "t-shirt", colorPrimary = "white", colorPrimaryHex = null)
        val joggers = tee.copy(category = "bottom", subcategory = "joggers", colorPrimary = "black", colorPrimaryHex = "#1A1A1A")
        assertFalse(looksLikeSame(joggers, shirt))
        assertFalse(looksLikeSame(joggers, shirt.copy(category = "bottom")))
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

    @Test fun `a watch is only taken when the photo is about it`() {
        fun piece(category: String, vararg box: Int) = ClothingTagResponse(category = category, box = box.toList())
        val shirt = piece("top", 100, 100, 900, 700)
        val small = piece("watch", 850, 500, 900, 560)
        val closeUp = piece("watch", 200, 200, 800, 800)
        assertEquals(listOf(shirt), withoutSmallWatches(listOf(shirt, small)))
        assertEquals(listOf(shirt), withoutSmallWatches(listOf(small, shirt)))
        assertEquals(listOf(closeUp, shirt), withoutSmallWatches(listOf(closeUp, shirt)))
        assertEquals(listOf(small), withoutSmallWatches(listOf(small)))
    }

    @Test fun `the place of a piece is known in its crop too`() {
        assertEquals(listOf(142, 142, 857, 857), ImageFileUtil.boxInCrop(listOf(400, 400, 600, 600), 20))
        assertEquals(listOf(0, 142, 833, 857), ImageFileUtil.boxInCrop(listOf(0, 400, 200, 600), 20))   // at the edge of the photo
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

    @Test fun `shoes get more room beside and below them, not above`() {
        val box = listOf(300, 800, 700, 900)
        assertEquals(listOf(280, 795, 720, 905), ImageFileUtil.pieceEdges(box, 1000, 1000, shoes = false))
        assertEquals(listOf(220, 795, 780, 920), ImageFileUtil.pieceEdges(box, 1000, 1000, shoes = true))
    }

    @Test fun `every version of a picture leads back to its photo`() {
        listOf("", ImageFileUtil.CUT, ImageFileUtil.WORN).forEach { assertEquals("x/1.jpg", ImageFileUtil.originalPath("x/1.jpg$it")) }
    }

    @Test fun `a full plan refuses new pieces and says how many still fit`() {
        assertEquals(null, noRoom("Free", 40, have = 38, adding = 2))
        assertEquals(null, noRoom("Plus", null, have = 900, adding = 5))
        assertEquals(null, noRoom("Free", 40, have = 45, adding = 0))   // only photos of pieces that are already there
        assertTrue("Choose only 2 of these" in noRoom("Free", 40, have = 38, adding = 3)!!)
        assertTrue("closet is full" in noRoom("Free", 40, have = 45, adding = 1)!!)   // filled before there were plans
    }
}

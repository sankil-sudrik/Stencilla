package com.stencilla.app

import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.backupJson
import com.stencilla.app.data.repository.correctedFrom
import com.stencilla.app.data.repository.descriptionAfter
import com.stencilla.app.data.repository.details
import com.stencilla.app.data.repository.goesOnMannequin
import com.stencilla.app.data.repository.mainPiecesFirst
import com.stencilla.app.data.repository.pictureText
import com.stencilla.app.data.repository.sharePhotos
import com.stencilla.app.data.repository.photoKey
import com.stencilla.app.data.repository.toBackup
import com.stencilla.app.data.repository.withDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureTest {
    private fun piece(category: String?) = ClothingItemEntity(id = "id-$category", localImagePath = "/phone/photo.jpg", category = category)

    @Test
    fun `every piece gets a photo and the most important ones their own`() {
        assertEquals(emptyList<IntRange>(), sharePhotos(0, 4))
        assertEquals(listOf(0..0, 1..1), sharePhotos(2, 4))
        assertEquals(listOf(0..0, 1..1, 2..2, 3..4), sharePhotos(5, 4))
        assertEquals((0..12).toList(), sharePhotos(13, 4).flatten())
        assertEquals(listOf("dress", "shoes", "bag", "watch", null), listOf(piece("watch"), piece(null), piece("bag"), piece("dress"), piece("shoes"))
            .mainPiecesFirst().map { it.category })
    }

    @Test
    fun `the colour code is only used without a photo`() {
        val tee = piece("top").copy(colorPrimary = "navy", colorPrimaryHex = "#1F2A44", fit = "relaxed", subcategory = "t-shirt", aiImageDescription = "Crew neck.")
        assertEquals("navy, relaxed fit, t-shirt. Crew neck.", tee.pictureText(hasPhoto = true))
        assertEquals("navy in color #1F2A44, relaxed fit, t-shirt. Crew neck.", tee.pictureText(hasPhoto = false))
        assertEquals("clothing item", piece(null).pictureText(true))
        assertEquals(300, tee.copy(aiImageDescription = "x".repeat(900)).pictureText(true).length)
    }

    @Test
    fun `the picture is drawn from whole details, as many as fit`() {
        val shirt = piece("top").copy(colorPrimary = "white", aiImageDescription = "Style: oxford shirt\nNeckline: button-down collar\nHem: \nClosure: 7 white buttons")
        assertEquals("white, top. Style: oxford shirt; Neckline: button-down collar; Closure: 7 white buttons", shirt.pictureText(true))
        assertEquals("white, top. Style: oxford shirt", shirt.pictureText(true, limit = 40))
        assertEquals("white, top", shirt.pictureText(true, limit = 5))
        assertEquals("Style: oxford shirt", shirt.copy(colorPrimary = null, category = "", aiImageDescription = "Style: oxford shirt").pictureText(true))
    }

    @Test
    fun `a correction drops only the details it contradicts`() {
        val shirt = piece("top").copy(colorPrimary = "white", material = "cotton", aiImageDescription = "Style: oxford shirt\nColours: white\nFabric: oxford weave\nSleeves: long")
        assertEquals("Style: oxford shirt\nColours: white\nSleeves: long", shirt.copy(material = "linen").descriptionAfter(shirt))
        assertEquals("Style: oxford shirt\nFabric: oxford weave\nSleeves: long", shirt.copy(colorPrimary = "cream").descriptionAfter(shirt))
        assertEquals(shirt.aiImageDescription, shirt.copy(season = "summer").descriptionAfter(shirt))
        val old = shirt.copy(aiImageDescription = "White oxford shirt with a button-down collar.")
        assertEquals(emptyList<Any>(), old.details())
        assertEquals(null, old.copy(material = "linen").descriptionAfter(old))
    }

    @Test
    fun `a picked detail replaces what the AI saw or is added first`() {
        val jeans = piece("bottom").copy(fit = "straight", aiImageDescription = "Style: straight jeans\nLeg: straight\nWash: mid blue")
        assertEquals("Style: straight jeans\nLeg: straight\nWash: dark wash", jeans.withDetail("Wash", "dark wash").aiImageDescription)
        assertEquals("Waist: high rise\n" + jeans.aiImageDescription, jeans.withDetail("Waist", "high rise").aiImageDescription)
        assertEquals("Wash: mid blue", jeans.copy(fit = "bootcut").descriptionAfter(jeans))
        StyleOptions.itemCategories.map { it.value }.forEach { category ->
            assertTrue(category, StyleOptions.itemTypes(category).isNotEmpty())
            StyleOptions.itemDetails(category).forEach { (label, options) ->
                options.forEach { assertEquals(listOf(label to it.value), piece(category).withDetail(label, it.value).details()) }
            }
        }
    }

    @Test
    fun `what the owner corrected comes first in the picture request`() {
        val shirt = piece("top").copy(colorPrimary = "white", colorPrimaryHex = "#FFFFFF", pattern = "solid", aiImageDescription = "Neckline: crew neck\nSleeves: long")
        val red = shirt.copy(colorPrimary = "red", colorPrimaryHex = null).correctedFrom(shirt).withDetail("Neckline", "v-neck")
        assertEquals("Corrected by the owner: main colour red, neckline v-neck. red, solid, top. Sleeves: long", red.pictureText(true))
        assertEquals("Main colour: red", red.withDetail("Neckline", "").corrections)
        assertEquals("Main colour: navy", red.withDetail("Neckline", "").let { it.copy(colorPrimary = "navy").correctedFrom(it) }.corrections)
        assertEquals(null, shirt.copy(season = "summer").correctedFrom(shirt).corrections)
        assertTrue(red.withDetail("Neckline", "x".repeat(200)).withDetail("Hem", "y".repeat(200)).pictureText(true).length <= 300)
    }

    @Test
    fun `only clothes go on the mannequin`() {
        assertEquals(listOf("top", "bottom", "dress", "outerwear"),
            listOf("top", "shoes", "bottom", "watch", "dress", "bag", "outerwear", "jewelry", null).filter { piece(it).goesOnMannequin })
    }

    @Test
    fun `a backed up piece keeps its details but not the path on this phone`() {
        val saved = piece("top").copy(brand = "Uniqlo", wearCount = 3).toBackup(showsOriginal = false).toString()
        assertFalse(saved.contains("/phone/"))
        val back = backupJson.decodeFromString<ClothingItemEntity>(saved)
        assertEquals("Uniqlo" to 3, back.brand to back.wearCount)
    }

    @Test fun `a copy of a photo is found again under the name Android gave it`() {
        listOf("item-a1-b2.jpg", "item-a1-b2 (1).jpg", "item-a1-b2").forEach { assertEquals("item-a1-b2", photoKey(it)) }
    }
}

package com.stencilla.app

import com.stencilla.app.ml.Box
import com.stencilla.app.ml.pieceBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PieceBoundsTest {
    private val solid = 0xFF336699.toInt()

    @Test fun `keeps only the part with the piece`() {
        val picture = IntArray(10 * 10)
        for (y in 2..7) for (x in 3..5) picture[y * 10 + x] = solid
        assertEquals(Box(left = 3, top = 2, width = 3, height = 6), pieceBounds(picture, 10))
    }

    @Test fun `a full picture stays whole`() =
        assertEquals(Box(0, 0, 10, 10), pieceBounds(IntArray(100) { solid }, 10))

    @Test fun `an empty picture or a speck has no piece`() {
        assertNull(pieceBounds(IntArray(100), 10))
        assertNull(pieceBounds(IntArray(100).also { it[55] = solid }, 10))
    }
}

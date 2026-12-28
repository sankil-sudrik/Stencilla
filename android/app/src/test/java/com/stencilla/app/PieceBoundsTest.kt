package com.stencilla.app

import com.stencilla.app.ml.Box
import com.stencilla.app.ml.isNeighbour
import com.stencilla.app.ml.patched
import com.stencilla.app.ml.pieceBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun `notches and small holes are patched, a bag handle stays open`() {
        val size = 200
        val piece = BooleanArray(size * size) { val x = it % size; val y = it / size; x in 20..179 && y in 20..179 }
        fun set(xs: IntRange, ys: IntRange) { for (y in ys) for (x in xs) piece[y * size + x] = false }
        set(100..102, 20..60)       // a thin notch from the top edge
        set(50..64, 100..114)       // a print the model took for background
        set(110..160, 100..150)     // the opening of a handle
        val result = patched(piece, size)
        fun at(x: Int, y: Int) = result[y * size + x]
        assertTrue(at(101, 30) && at(57, 107))
        assertFalse(at(135, 125) || at(10, 10) || at(19, 100) || at(180, 100))
        assertTrue(at(20, 100) && at(179, 179))
        assertTrue(patched(BooleanArray(100 * 100) { true }, 100).all { it })
    }

    @Test fun `only a piece reaching in from the side is a neighbour`() {
        assertTrue(isNeighbour(Box(0, 300, 100, 400), 1000, 1000))
        assertFalse(isNeighbour(Box(0, 100, 900, 900), 1000, 1000))    // the piece itself fills the picture
        assertFalse(isNeighbour(Box(20, 400, 200, 200), 1000, 1000))   // one shoe of a pair, whole
    }

    @Test fun `an empty picture or a speck has no piece`() {
        assertNull(pieceBounds(IntArray(100), 10))
        assertNull(pieceBounds(IntArray(100).also { it[55] = solid }, 10))
    }
}

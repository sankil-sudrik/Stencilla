package com.stencilla.app

import com.stencilla.app.data.repository.allPages
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PagesTest {
    private val ids = (1..450).toList()

    @Test
    fun `all pages come together`() = runBlocking {
        val asked = mutableListOf<Int>()
        assertEquals(ids, allPages({ it }) { limit, after -> asked += after; ids.filter { it > after }.take(limit) })
        assertEquals(listOf(0, 200, 400), asked)
    }

    @Test
    fun `it ends with a server that always sends everything`() = runBlocking {
        val everything = ids.take(200)
        assertEquals(everything, allPages({ it }) { _, _ -> everything })
    }
}

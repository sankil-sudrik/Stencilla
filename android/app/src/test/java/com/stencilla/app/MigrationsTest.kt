package com.stencilla.app

import com.stencilla.app.data.local.db.MIGRATIONS
import com.stencilla.app.data.local.db.StencillaDatabase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MigrationsTest {
    /** The build writes the layout of the current version to app/schemas. */
    @Test fun `every version of the closet can be updated to the current one`() {
        val current = File("schemas/${StencillaDatabase::class.java.name}").listFiles()!!.maxOf { it.nameWithoutExtension.toInt() }
        assertEquals((1 until current).map { it to it + 1 }, MIGRATIONS.map { it.startVersion to it.endVersion })
    }
}

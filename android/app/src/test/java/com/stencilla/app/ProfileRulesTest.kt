package com.stencilla.app

import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.ui.components.shade
import com.stencilla.app.ui.components.swatch
import com.stencilla.app.ui.onboarding.measuredShape
import com.stencilla.app.ui.profile.figuresFor
import com.stencilla.app.ui.today.isWorkDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ProfileRulesTest {
    @Test fun `body shape needs all three measurements`() {
        assertNull(measuredShape(null, 80, 95))
        assertNull(measuredShape(95, 0, 95))
    }

    @Test fun `body shape follows the measurements and is one of the options`() {
        val shapes = mapOf(
            measuredShape(95, 68, 96) to "hourglass",
            measuredShape(90, 78, 104) to "triangle",
            measuredShape(108, 86, 96) to "inverted_triangle",
            measuredShape(96, 104, 100) to "oval",
            measuredShape(96, 84, 98) to "rectangle",
        )
        shapes.forEach { (actual, expected) -> assertEquals(expected, actual) }
        assertTrue(StyleOptions.bodyShapes.map { it.value }.containsAll(shapes.values))
    }

    @Test fun `figures follow the gender and never hide the chosen shape`() {
        val male = figuresFor("male", null).map { it.shape }
        assertFalse("hourglass" in male)
        assertTrue("hourglass" in figuresFor("male", "hourglass").map { it.shape })
        assertFalse("trapezoid" in figuresFor("female", null).map { it.shape })
        assertEquals(StyleOptions.bodyShapes.map { it.value }.toSet(), figuresFor("", null).map { it.shape }.toSet())
    }

    @Test fun `work days are read from the saved list`() {
        val profile = ProfileDto(workDays = "mon, tue,fri")
        assertTrue(profile.isWorkDay(DayOfWeek.TUESDAY))
        assertTrue(profile.isWorkDay(DayOfWeek.FRIDAY))
        assertFalse(profile.isWorkDay(DayOfWeek.SUNDAY))
        assertFalse(ProfileDto().isWorkDay(DayOfWeek.MONDAY))
    }

    @Test fun `exact shade wins and a broken one falls back to the name`() {
        assertEquals(0xFF7C8B6F.toInt(), shade("#7C8B6F", "green")!!.value.shr(32).toInt())
        assertEquals(swatch("green"), shade("sage", "green"))
        assertEquals(swatch("blue"), shade(null, "light blue"))
        assertNull(shade(null, null))
    }
}

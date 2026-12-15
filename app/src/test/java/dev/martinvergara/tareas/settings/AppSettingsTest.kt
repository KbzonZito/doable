package dev.martinvergara.tareas.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test
    fun knownNameIsRead() {
        assertEquals(Hand.Left, "Left".toEnum(Hand.Right))
        assertEquals(Accent.Berry, "Berry".toEnum(Accent.Leaf))
    }

    @Test
    fun missingOrUnknownNameFallsBackToDefault() {
        assertEquals(ThemeMode.System, (null as String?).toEnum(ThemeMode.System))
        assertEquals(Density.Comfortable, "Spacious".toEnum(Density.Comfortable))
        assertEquals(Accent.Leaf, "left".toEnum(Accent.Leaf))
    }
}

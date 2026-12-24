package dev.hyperkit.screens

import org.junit.Assert.*
import org.junit.Test
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class ScreenModelsTest {
    @Test fun settingsRoundTripAndRecover() {
        val settings = HyperAppearance(HyperMode.Dark, true, HyperAccent.Teal, ThemePaletteStyle.Vibrant, true, false, 110)
        assertEquals(settings, HyperAppearance.decode(settings.encode()))
        assertEquals(HyperAppearance(), HyperAppearance.decode(null))
        assertEquals(HyperAppearance(), HyperAppearance.decode("unknown|true"))
        assertEquals(80, HyperAppearance.decode(settings.encode().replace("|110", "|20")).scale)
    }

    @Test fun searchUsesAllTermsAcrossTitlesSectionsAndAliases() {
        val sample = listOf(
            HyperSetting("screen", "Screen", "Appearance", listOf("Scale")),
            HyperSetting("scale", "Scale", "Appearance"),
            HyperSetting("sound", "Sound", "Preferences"),
        )
        assertEquals(sample, sample.searchSettings("  "))
        assertEquals(listOf("scale", "screen"), sample.searchSettings("sCaLe").map { it.id })
        assertEquals(sample.take(1), sample.searchSettings("SCReen  app scale"))
        assertTrue(sample.searchSettings("sound appearance").isEmpty())
    }
}

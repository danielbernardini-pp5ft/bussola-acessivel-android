package br.org.bussolaacessivel.ui

import br.org.bussolaacessivel.storage.AccentPreset
import br.org.bussolaacessivel.ui.theme.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica contrastes WCAG 2.1 das paletas (normal, alto contraste, cor personalizada). */
class ThemePaletteTest {

    @Test
    fun normalPalettesMeetWcagAa() {
        for (dark in listOf(false, true)) {
            for (preset in AccentPreset.values()) {
                val p = ThemePalette.palette(dark, highContrast = false, accentHex = preset.hex.ifEmpty { null })
                checkPairs(p, "$dark/$preset", textMin = 4.5, outlineMin = 3.0)
            }
        }
    }

    @Test
    fun highContrastPalettesMeetWcagAaa() {
        for (dark in listOf(false, true)) {
            val p = ThemePalette.palette(dark, highContrast = true, accentHex = "#00A0A0")
            assertTrue(p.highContrast)
            assertFalse("Cor personalizada deve ser ignorada no alto contraste", p.accentApplied)
            checkPairs(p, "HC-dark=$dark", textMin = 7.0, outlineMin = 4.5)
        }
    }

    @Test
    fun customAccentKeepsSufficientContrast() {
        val samples = listOf("#0B4F8A", "#777777", "#FFD400", "#00A0A0", "#7A00CC", "#E00000", "#FFFFFF", "#000000")
        for (hex in samples) {
            assertTrue(ThemePalette.isValidAccentHex(hex))
            for (dark in listOf(false, true)) {
                val p = ThemePalette.palette(dark, highContrast = false, accentHex = hex)
                assertTrue(p.accentApplied)
                assertTrue(
                    "onPrimary/primary insuficiente em $hex dark=$dark",
                    ThemePalette.contrastRatio(p.onPrimary, p.primary) >= 4.5
                )
                assertTrue(
                    "onPrimaryContainer/primaryContainer insuficiente em $hex dark=$dark",
                    ThemePalette.contrastRatio(p.onPrimaryContainer, p.primaryContainer) >= 4.5
                )
            }
        }
    }

    @Test
    fun invalidAccentFallsBackToDefault() {
        for (hex in listOf("", "#12345", "#GGGGGG", "azul", "#1234567")) {
            assertFalse(ThemePalette.isValidAccentHex(hex))
            val p = ThemePalette.palette(false, highContrast = false, accentHex = hex)
            assertFalse(p.accentApplied)
            assertEquals(ThemePalette.DEFAULT_ACCENT, p.primary)
        }
        assertNull(ThemePalette.normalizeHex("#12"))
    }

    @Test
    fun hexNormalizationAndContrastMath() {
        assertEquals("#0B4F8A", ThemePalette.normalizeHex("0b4f8a"))
        assertEquals("#0B4F8A", ThemePalette.normalizeHex(" #0B4F8A "))
        assertEquals(21.0, ThemePalette.contrastRatio(ThemePalette.WHITE, ThemePalette.BLACK), 0.01)
        assertEquals(1.0, ThemePalette.contrastRatio(0xFF123456, 0xFF123456), 0.001)
        assertEquals(ThemePalette.BLACK, ThemePalette.onColorFor(0xFFFFFF00))
        assertEquals(ThemePalette.WHITE, ThemePalette.onColorFor(0xFF000000))
    }

    private fun checkPairs(p: ThemePalette.Palette, label: String, textMin: Double, outlineMin: Double) {
        for ((name, pair) in ThemePalette.contrastPairs(p)) {
            val ratio = ThemePalette.contrastRatio(pair.first, pair.second)
            val min = if (name.startsWith("outline")) outlineMin else textMin
            assertTrue("$label $name contraste=$ratio (mínimo $min)", ratio >= min)
        }
    }
}

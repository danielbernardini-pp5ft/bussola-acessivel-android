package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.storage.FontScaleLevel
import br.org.bussolaacessivel.storage.ReaderUpdateMode
import br.org.bussolaacessivel.storage.SpacingLevel
import br.org.bussolaacessivel.storage.ThemeMode
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class AccessibilitySettingsTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var app: BussolaApp
    private lateinit var fake: FakeCompassDataSource
    private var scenario: MainActivityHandle? = null

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        app = context as BussolaApp
        fake = FakeCompassDataSource()
        app.container.compassDataSource = fake
        runBlocking {
            app.container.database.clearAllTables()
            app.container.settingsRepository.clearAllForTests()
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun appearanceAndHapticSettingsPersist() {
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("accessibility")
        composeRule.waitForNode(TestTags.ACCESSIBILITY_SCREEN)

        // Tema escuro.
        composeRule.clickTag(TestTags.THEME_PREFIX + ThemeMode.DARK.name)
        composeRule.onNodeWithTag(TestTags.THEME_PREFIX + ThemeMode.DARK.name).assertIsSelected()

        // Alto contraste.
        composeRule.onNodeWithTag(TestTags.HIGH_CONTRAST_TOGGLE).performScrollTo().assertIsOff().performClick()
        composeRule.waitUntil(5_000) {
            runCatching { composeRule.onNodeWithTag(TestTags.HIGH_CONTRAST_TOGGLE).assertIsOn() }.isSuccess
        }
        composeRule.waitForText("A cor personalizada não é usada enquanto o alto contraste estiver ativo.")

        // Tamanho do texto, espaçamento, indicadores e interface simplificada.
        composeRule.clickTag(TestTags.FONT_SCALE_PREFIX + FontScaleLevel.EXTRA_LARGE.name)
        composeRule.onNodeWithTag(TestTags.FONT_SCALE_PREFIX + FontScaleLevel.EXTRA_LARGE.name).assertIsSelected()
        composeRule.clickTag(TestTags.SPACING_PREFIX + SpacingLevel.WIDE.name)
        composeRule.onNodeWithTag(TestTags.SPACING_PREFIX + SpacingLevel.WIDE.name).assertIsSelected()
        composeRule.onNodeWithTag(TestTags.LARGE_INDICATORS_TOGGLE).performScrollTo().performClick()
        composeRule.onNodeWithTag(TestTags.SIMPLIFIED_UI_TOGGLE).performScrollTo().performClick()

        // Leitor de tela: intervalo de 30 segundos.
        composeRule.clickTag(TestTags.READER_UPDATE_PREFIX + ReaderUpdateMode.THIRTY_SECONDS.name)
        composeRule.onNodeWithTag(TestTags.READER_UPDATE_PREFIX + ReaderUpdateMode.THIRTY_SECONDS.name).assertIsSelected()

        // Feedback tátil: alvo (1°) ligado, cardeal desligado.
        composeRule.onNodeWithTag(TestTags.HAPTIC_TARGET_TOGGLE).performScrollTo().performClick()
        composeRule.onNodeWithTag(TestTags.HAPTIC_CARDINAL_TOGGLE).performScrollTo().performClick()
        composeRule.onNodeWithTag(TestTags.HAPTIC_ALIGNED_TOGGLE).performScrollTo().assertIsOn()

        // Cor personalizada: validação e aplicação.
        composeRule.onNodeWithTag(TestTags.ACCENT_CUSTOM_FIELD).performScrollTo().performTextInput("azul")
        composeRule.clickTag(TestTags.ACCENT_APPLY_BUTTON)
        composeRule.waitForText("Formato inválido. Use #RRGGBB, por exemplo #0B4F8A.")
        composeRule.onNodeWithTag(TestTags.ACCENT_CUSTOM_FIELD).performScrollTo().performTextReplacement("#1B5E20")
        composeRule.clickTag(TestTags.ACCENT_APPLY_BUTTON)
        composeRule.waitForText("Cor de destaque aplicada: #1B5E20.")

        // Pré-visualização do texto sempre visível.
        composeRule.onNodeWithTag(TestTags.FONT_PREVIEW).performScrollTo().assertExists()

        composeRule.waitUntil(8_000) {
            val s = runBlocking { app.container.settingsRepository.current() }
            s.highContrast && s.fontScale == FontScaleLevel.EXTRA_LARGE && s.spacing == SpacingLevel.WIDE &&
                s.largeIndicators && s.simplifiedUi && s.readerUpdate == ReaderUpdateMode.THIRTY_SECONDS &&
                s.hapticTarget && !s.hapticCardinal && s.accentColorHex == "#1B5E20" && s.theme == ThemeMode.DARK
        }
        val settings = runBlocking { app.container.settingsRepository.current() }
        assertEquals(FontScaleLevel.EXTRA_LARGE, settings.fontScale)
        assertEquals(SpacingLevel.WIDE, settings.spacing)
        assertEquals(ThemeMode.DARK, settings.theme)
        assertTrue(settings.largeIndicators)
        assertTrue(settings.simplifiedUi)

        // As preferências continuam após reabrir o aplicativo.
        scenario?.close()
        scenario = null
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("accessibility")
        composeRule.waitForNode(TestTags.ACCESSIBILITY_SCREEN)
        composeRule.onNodeWithTag(TestTags.HIGH_CONTRAST_TOGGLE).performScrollTo().assertIsOn()
        composeRule.clickTag(TestTags.FONT_SCALE_PREFIX + FontScaleLevel.EXTRA_LARGE.name)
        composeRule.onNodeWithTag(TestTags.FONT_SCALE_PREFIX + FontScaleLevel.EXTRA_LARGE.name).assertIsSelected()
    }
}

package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.storage.RepeaterEntity
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class RepeaterTest {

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
    fun repeaterOffsetCalculationPointingAndDeletion() {
        // Observador em São Paulo (latitude/longitude reais informadas pelo usuário).
        runBlocking { app.container.settingsRepository.setObserverLocation(-23.55, -46.63, 760.0) }
        fake.emitAzimuth(30.0)
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("repeaters")
        composeRule.waitForNode(TestTags.REPEATERS_SCREEN)
        composeRule.waitForText("Origem dos cálculos", substring = true)

        composeRule.clickTag(TestTags.NEW_REPEATER_BUTTON)
        composeRule.waitForNode(TestTags.SAVE_REPEATER_BUTTON)
        // Validação: campos obrigatórios.
        composeRule.clickTag(TestTags.SAVE_REPEATER_BUTTON)
        composeRule.waitForText("Informe o indicativo da repetidora.")
        composeRule.waitForText("Informe a frequência de entrada em MHz (ex.: 146,500).")
        composeRule.waitForText("Informe a frequência de saída em MHz (ex.: 146,900).")

        composeRule.onNodeWithTag(TestTags.REPEATER_CALLSIGN_FIELD).performScrollTo().performTextInput("PP5ABC")
        composeRule.onNodeWithTag(TestTags.REPEATER_INPUT_FIELD).performScrollTo().performTextInput("146,500")
        composeRule.onNodeWithTag(TestTags.REPEATER_OUTPUT_FIELD).performScrollTo().performTextInput("146,900")
        // Offset calculado automaticamente e exibido em tempo real.
        composeRule.waitForText("+0,4 MHz", substring = true)
        composeRule.onNodeWithTag(TestTags.REPEATER_TONE_FIELD).performScrollTo().performTextInput("88,5")
        composeRule.onNodeWithTag(TestTags.REPEATER_LOCATOR_FIELD).performScrollTo().performTextInput("GG66qk")
        composeRule.clickTag(TestTags.SAVE_REPEATER_BUTTON)

        composeRule.waitForNode(TestTags.REPEATERS_SCREEN)
        composeRule.waitForText("PP5ABC")
        composeRule.waitForText("Entrada: 146,5 MHz", substring = true)
        composeRule.waitForText("Saída: 146,9 MHz", substring = true)
        composeRule.waitForText("Offset: +0,4 MHz", substring = true)
        composeRule.waitForText("Subtom: 88,5 Hz", substring = true)
        composeRule.waitForText("Azimute inicial:", substring = true)
        composeRule.waitForText("Azimute inverso:", substring = true)
        composeRule.waitForText("Distância:", substring = true)

        val stored: List<RepeaterEntity> = runBlocking { app.container.repeaterRepository.repeaters.first() }
        assertEquals(1, stored.size)
        assertEquals(0.4, stored.first().offsetMhz ?: 0.0, 1e-6)
        assertEquals("GG66qk", stored.first().locator)

        // Apontamento guiado a partir da repetidora.
        composeRule.onNodeWithContentDescription("Apontar para a repetidora PP5ABC").performScrollTo().performClick()
        composeRule.waitForNode(TestTags.POINTING_SCREEN)
        composeRule.waitForTextContains(TestTags.TARGET_POINT_LABEL, "Repetidora PP5ABC")
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Girar no sentido horário")

        // Volta e exclui.
        composeRule.clickTag(TestTags.BACK_BUTTON)
        composeRule.waitForNode(TestTags.REPEATERS_SCREEN)
        composeRule.onNodeWithContentDescription("Excluir repetidora PP5ABC").performScrollTo().performClick()
        composeRule.clickTag(TestTags.CONFIRM_DELETE_BUTTON)
        composeRule.waitForNode(TestTags.LIST_EMPTY)
    }
}

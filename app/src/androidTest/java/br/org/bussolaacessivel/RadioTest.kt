package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class RadioTest {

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

    private fun launch() {
        scenario = MainActivityLauncher.launch()
    }

    private fun createStation(callsign: String, name: String, locator: String) {
        composeRule.clickTag(TestTags.NEW_STATION_BUTTON)
        composeRule.waitForNode(TestTags.SAVE_STATION_BUTTON)
        composeRule.onNodeWithTag(TestTags.STATION_CALLSIGN_FIELD).performScrollTo().performTextInput(callsign)
        composeRule.onNodeWithTag(TestTags.STATION_NAME_FIELD).performScrollTo().performTextInput(name)
        composeRule.onNodeWithTag(TestTags.STATION_LOCATOR_FIELD).performScrollTo().performTextInput(locator)
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
    }

    @Test
    fun stationCrudValidationCalculationDeletion() {
        fake.emitAzimuth(45.0)
        launch()
        composeRule.openFromHome("radio")
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.waitForNode(TestTags.LIST_EMPTY)

        // Validação: indicativo obrigatório.
        composeRule.clickTag(TestTags.NEW_STATION_BUTTON)
        composeRule.waitForNode(TestTags.SAVE_STATION_BUTTON)
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)
        composeRule.waitForText("Informe o indicativo da estação.")
        // Validação: nem locator nem coordenadas.
        composeRule.onNodeWithTag(TestTags.STATION_CALLSIGN_FIELD).performScrollTo().performTextInput("PP5FT")
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)
        composeRule.waitForNode(TestTags.FORM_ERROR)
        assertTrue(composeRule.textOf(TestTags.FORM_ERROR).contains("Informe o locator Maidenhead ou a latitude e a longitude"))
        // Locator inválido.
        composeRule.onNodeWithTag(TestTags.STATION_LOCATOR_FIELD).performScrollTo().performTextInput("ZZ99zz")
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)
        composeRule.waitForText("Locator inválido. Use 4, 6 ou 8 caracteres, por exemplo GG66qk.")
        // Locator válido em minúsculas (vira forma canônica GG52rj) + nome.
        composeRule.onNodeWithTag(TestTags.STATION_LOCATOR_FIELD).performScrollTo().performTextReplacement("gg52rj")
        composeRule.onNodeWithTag(TestTags.STATION_NAME_FIELD).performScrollTo().performTextInput("Estação de teste")
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)

        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.waitForText("PP5FT")
        composeRule.waitForText("Locator GG52rj", substring = true)

        // Definir como ativa.
        composeRule.onNodeWithContentDescription("Definir PP5FT como estação ativa").performScrollTo().performClick()
        composeRule.waitForText("Estação ativa")

        // Locator de destino inválido.
        composeRule.onNodeWithTag(TestTags.TARGET_LOCATOR_FIELD).performScrollTo().performTextInput("123")
        composeRule.clickTag(TestTags.CALCULATE_BUTTON)
        composeRule.waitForText("Locator inválido. Use 4, 6 ou 8 caracteres, por exemplo GG66qk.")

        // Cálculo com locator válido.
        composeRule.onNodeWithTag(TestTags.TARGET_LOCATOR_FIELD).performScrollTo().performTextReplacement("GG66qk")
        composeRule.clickTag(TestTags.CALCULATE_BUTTON)
        composeRule.waitForNode(TestTags.CALC_RESULT)
        composeRule.waitForText("Azimute inicial")
        composeRule.waitForText("Azimute inverso")
        composeRule.waitForText("Distância geodésica")
        composeRule.waitForText("GG66qk")
        composeRule.waitForText("km", substring = true)

        // Apontamento guiado a partir do cálculo.
        composeRule.clickTag(TestTags.CALC_POINT_BUTTON)
        composeRule.waitForNode(TestTags.POINTING_SCREEN)
        composeRule.waitForTextContains(TestTags.TARGET_POINT_LABEL, "Destino GG66qk")
        composeRule.waitForNode(TestTags.POINTING_STATE)
        assertTrue(composeRule.textOf(TestTags.POINTING_STATE).isNotEmpty())
        composeRule.clickTag(TestTags.BACK_BUTTON)

        // Edição.
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.onNodeWithContentDescription("Editar estação PP5FT").performScrollTo().performClick()
        composeRule.waitForNode(TestTags.SAVE_STATION_BUTTON)
        composeRule.onNodeWithTag(TestTags.STATION_NAME_FIELD).performScrollTo().performTextReplacement("Estação editada")
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.waitForText("Estação editada")

        // Exclusão com confirmação.
        composeRule.onNodeWithContentDescription("Excluir estação PP5FT").performScrollTo().performClick()
        composeRule.onNodeWithText("Excluir a estação PP5FT? Esta ação não pode ser desfeita.").assertExists()
        composeRule.clickTag(TestTags.CONFIRM_DELETE_BUTTON)
        composeRule.waitForNode(TestTags.LIST_EMPTY)
        composeRule.waitForText("Nenhuma estação ativa. Cadastre uma estação e toque em Definir como ativa.")
    }

    @Test
    fun coordinatesDeriveLocatorAndBlankLocatorIsRejected() {
        launch()
        composeRule.openFromHome("radio")
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.clickTag(TestTags.NEW_STATION_BUTTON)
        composeRule.waitForNode(TestTags.SAVE_STATION_BUTTON)
        composeRule.onNodeWithTag(TestTags.STATION_CALLSIGN_FIELD).performScrollTo().performTextInput("PY2ABC")
        composeRule.onNodeWithTag(TestTags.STATION_LAT_FIELD).performScrollTo().performTextInput("-23,55")
        composeRule.onNodeWithTag(TestTags.STATION_LON_FIELD).performScrollTo().performTextInput("-46,63")
        composeRule.onNodeWithTag(TestTags.STATION_ALT_FIELD).performScrollTo().performTextInput("760")
        composeRule.clickTag(TestTags.SAVE_STATION_BUTTON)
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.waitForText("PY2ABC")
        composeRule.waitForText("Locator GG66", substring = true)
    }

    @Test
    fun stationPersistsAfterAppRestart() {
        launch()
        composeRule.openFromHome("radio")
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        createStation("PP5XYZ", "Persistente", "GG52rj")
        composeRule.waitForText("PP5XYZ")

        scenario?.close()
        scenario = null

        launch()
        composeRule.openFromHome("radio")
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        composeRule.waitForText("PP5XYZ")
        composeRule.waitForText("Locator GG52rj", substring = true)
    }
}

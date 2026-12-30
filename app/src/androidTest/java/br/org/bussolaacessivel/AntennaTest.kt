package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.storage.AntennaEntity
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.flow.first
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
class AntennaTest {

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

    @Test
    fun antennaCrudAndPointingWithFrontOffsetAndTilt() {
        // Telefone apontando para 270° (magnético), inclinação 10°.
        fake.emitAzimuth(270.0, tiltDeg = 10.0)
        launch()
        composeRule.openFromHome("antennas")
        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        composeRule.waitForNode(TestTags.LIST_EMPTY)

        // Validação: nome obrigatório.
        composeRule.clickTag(TestTags.NEW_ANTENNA_BUTTON)
        composeRule.waitForNode(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.waitForText("Informe o nome da antena.")

        composeRule.onNodeWithTag(TestTags.ANTENNA_NAME_FIELD).performScrollTo().performTextInput("Yagi 20m")
        // Tipo "Outras" exige tipo personalizado.
        composeRule.clickTag(TestTags.ANTENNA_TYPE_OPTION_PREFIX + "6")
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.waitForText("Informe o tipo personalizado da antena.")
        composeRule.clickTag(TestTags.ANTENNA_TYPE_OPTION_PREFIX + "0")
        composeRule.onNodeWithTag(TestTags.ANTENNA_BAND_FIELD).performScrollTo().performTextInput("20 m")
        composeRule.onNodeWithTag(TestTags.ANTENNA_FREQ_FIELD).performScrollTo().performTextInput("14,150")
        composeRule.onNodeWithTag(TestTags.ANTENNA_GAIN_FIELD).performScrollTo().performTextInput("11,2")
        composeRule.onNodeWithTag(TestTags.ANTENNA_POL_FIELD).performScrollTo().performTextInput("horizontal")
        composeRule.onNodeWithTag(TestTags.ANTENNA_HEIGHT_FIELD).performScrollTo().performTextInput("12")
        composeRule.onNodeWithTag(TestTags.ANTENNA_REF_AZ_FIELD).performScrollTo().performTextInput("90")
        // Frente oposta à marca de referência (180°).
        composeRule.clickTag(TestTags.ANTENNA_OFFSET_PREFIX + "180")
        composeRule.onNodeWithTag(TestTags.ANTENNA_ELEV_FIELD).performScrollTo().performTextInput("10")
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)

        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        composeRule.waitForText("Yagi 20m")
        composeRule.waitForText("Frente oposta à marca de referência (180°)", substring = true)
        composeRule.waitForText("Ganho: 11,2 dBi", substring = true)
        composeRule.waitForText("Azimute de referência: 90,0°", substring = true)

        // Abre o apontamento: alvo pré-preenchido com o azimute de referência (90°).
        // Frente atual = azimute do telefone (270°) + offset (180°) = 90° → alinhada.
        composeRule.onNodeWithContentDescription("Apontar antena Yagi 20m").performScrollTo().performClick()
        composeRule.waitForNode(TestTags.ANTENNA_FRONT_INFO)
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Direção alinhada")
        assertTrue(composeRule.textOf(TestTags.ANTENNA_POINT_RESULT).contains("Direção alinhada."))
        composeRule.waitForTextContains(TestTags.TILT_GUIDANCE, "Inclinação alinhada.")
        composeRule.waitForText("270°", substring = false)
        composeRule.waitForText("Atenção: componentes metálicos", substring = true)
        composeRule.waitForText("Numa Yagi, a frente é o lado dos diretores", substring = true)

        // Muda o alvo para 100°: frente atual 90°, faltam 10° no sentido horário.
        composeRule.onNodeWithTag(TestTags.ANTENNA_TARGET_FIELD).performScrollTo().performTextReplacement("100")
        composeRule.clickTag(TestTags.ANTENNA_APPLY_BUTTON)
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Girar no sentido horário")
        assertTrue(composeRule.textOf(TestTags.ANTENNA_POINT_RESULT).contains("Faltam 10 graus no sentido horário."))
        // Telefone deve indicar 100 - 180 = 280°.
        composeRule.waitForText("280°", substring = false)

        // Inclinação desejada 25° com atual 10°: aumentar 15°.
        composeRule.onNodeWithTag(TestTags.ANTENNA_TILT_TARGET_FIELD).performScrollTo().performTextReplacement("25")
        composeRule.clickTag(TestTags.ANTENNA_APPLY_TILT_BUTTON)
        composeRule.waitForTextContains(TestTags.TILT_GUIDANCE, "Aumente a inclinação em 15 graus.")
        composeRule.clickTag(TestTags.POINTING_QUERY_BUTTON)

        // Volta e edita o nome.
        composeRule.clickTag(TestTags.BACK_BUTTON)
        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        composeRule.onNodeWithContentDescription("Editar antena Yagi 20m").performScrollTo().performClick()
        composeRule.waitForNode(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.onNodeWithTag(TestTags.ANTENNA_NAME_FIELD).performScrollTo().performTextReplacement("Yagi editada")
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        composeRule.waitForText("Yagi editada")

        // Exclui com confirmação.
        composeRule.onNodeWithContentDescription("Excluir antena Yagi editada").performScrollTo().performClick()
        composeRule.clickTag(TestTags.CONFIRM_DELETE_BUTTON)
        composeRule.waitForNode(TestTags.LIST_EMPTY)
    }

    @Test
    fun customOffsetAndInvalidValuesAreValidated() {
        launch()
        composeRule.openFromHome("antennas")
        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        composeRule.clickTag(TestTags.NEW_ANTENNA_BUTTON)
        composeRule.waitForNode(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.onNodeWithTag(TestTags.ANTENNA_NAME_FIELD).performScrollTo().performTextInput("Vertical 2m")
        composeRule.onNodeWithTag(TestTags.ANTENNA_FREQ_FIELD).performScrollTo().performTextInput("abc")
        composeRule.onNodeWithTag(TestTags.ANTENNA_GAIN_FIELD).performScrollTo().performTextInput("999")
        composeRule.onNodeWithTag(TestTags.ANTENNA_ELEV_FIELD).performScrollTo().performTextInput("120")
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.waitForText("Frequência inválida", substring = true)
        composeRule.waitForText("Ganho inválido", substring = true)
        composeRule.waitForText("Inclinação inválida", substring = true)

        composeRule.onNodeWithTag(TestTags.ANTENNA_FREQ_FIELD).performScrollTo().performTextReplacement("144,300")
        composeRule.onNodeWithTag(TestTags.ANTENNA_GAIN_FIELD).performScrollTo().performTextReplacement("2,15")
        composeRule.onNodeWithTag(TestTags.ANTENNA_ELEV_FIELD).performScrollTo().performTextReplacement("0")
        composeRule.clickTag(TestTags.ANTENNA_OFFSET_PREFIX + "custom")
        composeRule.onNodeWithTag(TestTags.ANTENNA_CUSTOM_OFFSET_FIELD).performScrollTo().performTextInput("400")
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.waitForText("Informe o giro da frente em relação à marca, entre 0 e 359,9 graus.")
        composeRule.onNodeWithTag(TestTags.ANTENNA_CUSTOM_OFFSET_FIELD).performScrollTo().performTextReplacement("45")
        composeRule.clickTag(TestTags.SAVE_ANTENNA_BUTTON)
        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        composeRule.waitForText("Vertical 2m")
        composeRule.waitForText("Frente 45° no sentido horário em relação à marca", substring = true)

        val stored: List<AntennaEntity> = runBlocking { app.container.antennaRepository.antennas.first() }
        assertEquals(1, stored.size)
        assertEquals(45.0, stored.first().frontOffsetDeg, 0.001)
        assertEquals("Vertical 2m", stored.first().name)
    }
}

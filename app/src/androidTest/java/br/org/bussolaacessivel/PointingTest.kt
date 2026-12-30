package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.SensorStability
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
class PointingTest {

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

    private fun openPointing() {
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("pointing")
        composeRule.waitForNode(TestTags.POINTING_SCREEN)
    }

    @Test
    fun guidedPointingShowsTurnInstructionThenAligned() {
        fake.emitAzimuth(115.0)
        openPointing()
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("135")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)

        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Girar no sentido horário")
        assertTrue(composeRule.textOf(TestTags.POINTING_MESSAGE).contains("Faltam 20 graus no sentido horário."))
        assertTrue(composeRule.textOf(TestTags.POINTING_DIFFERENCE).contains("20°"))
        assertTrue(composeRule.textOf(TestTags.REFERENCE_LABEL).contains("Norte magnético"))

        fake.emitAzimuth(135.0)
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Direção alinhada")
        assertTrue(composeRule.textOf(TestTags.POINTING_MESSAGE).contains("Direção alinhada."))
        assertTrue(composeRule.textOf(TestTags.POINTING_DIFFERENCE).contains("0°"))

        composeRule.clickTag(TestTags.POINTING_QUERY_BUTTON)
    }

    @Test
    fun counterclockwiseTurnIsIndicated() {
        fake.emitAzimuth(155.0)
        openPointing()
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("135")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Girar no sentido anti-horário")
        assertTrue(composeRule.textOf(TestTags.POINTING_MESSAGE).contains("Faltam 20 graus no sentido anti-horário."))
    }

    @Test
    fun unstableOrUncalibratedReadingNeverDeclaresAlignment() {
        fake.emitAzimuth(135.0, stability = SensorStability.UNSTABLE)
        openPointing()
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("135")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)
        composeRule.waitForTextContains(TestTags.POINTING_STATE, "alinhamento não confirmado")
        assertTrue(composeRule.textOf(TestTags.POINTING_MESSAGE).contains("Leitura instável"))
        assertTrue(composeRule.textOf(TestTags.POINTING_MESSAGE).contains("Não é possível confirmar o alinhamento."))

        fake.emitAzimuth(135.0, accuracy = AccuracyLevel.LOW, stability = SensorStability.STABLE)
        composeRule.waitForTextContains(TestTags.POINTING_MESSAGE, "Calibração insuficiente")
        assertTrue(composeRule.textOf(TestTags.POINTING_STATE).contains("alinhamento não confirmado"))
    }

    @Test
    fun toleranceIsConfigurable() {
        fake.emitAzimuth(125.0)
        openPointing()
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("135")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Girar no sentido horário")

        composeRule.clickTag(TestTags.tolerancia(15))
        composeRule.waitForTextEquals(TestTags.POINTING_STATE, "Direção alinhada")
    }

    @Test
    fun invalidTargetAzimuthShowsAccessibleError() {
        openPointing()
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("400")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)
        composeRule.onNodeWithText("O azimute deve estar entre 0 e 360 graus.").assertExists()
        composeRule.onNodeWithText("Girar", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun sensorsUnavailableIsReportedInPointing() {
        fake.emitUnavailable("Sensores necessários indisponíveis.")
        openPointing()
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("90")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)
        composeRule.waitForTextContains(TestTags.POINTING_STATE, "Sensores indisponíveis")
        assertTrue(composeRule.textOf(TestTags.POINTING_MESSAGE).contains("Sensores indisponíveis"))
    }
}

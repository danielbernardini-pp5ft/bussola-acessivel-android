package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.compass.SensorAvailability
import br.org.bussolaacessivel.storage.ReaderUpdateMode
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertTrue

@RunWith(AndroidJUnit4::class)
@LargeTest
class CompassFlowTest {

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
    fun homeShowsAllModules() {
        launch()
        composeRule.waitForNode(TestTags.HOME_SCREEN)
        listOf("compass", "pointing", "radio", "antennas", "repeaters", "satellites", "accessibility", "settings")
            .forEach { key -> composeRule.onNodeWithTag(TestTags.HOME_PREFIX + key).assertExists() }
        // Navegação previsível: abre a Bússola e volta pelo botão Voltar.
        composeRule.openFromHome("compass")
        composeRule.waitForNode(TestTags.COMPASS_SCREEN)
        composeRule.clickTag(TestTags.BACK_BUTTON)
        composeRule.waitForNode(TestTags.HOME_SCREEN)
    }

    @Test
    fun compassShowsAzimuthDirectionReferenceAndStatus() {
        fake.emitAzimuth(45.0)
        launch()
        composeRule.openFromHome("compass")
        composeRule.waitForNode(TestTags.COMPASS_SCREEN)
        composeRule.waitForTextContains(TestTags.AZIMUTH_DISPLAY, "45°")
        assertTrue(composeRule.textOf(TestTags.AZIMUTH_DISPLAY).contains("Nordeste"))
        assertTrue(composeRule.contentDescriptionOf(TestTags.AZIMUTH_DISPLAY).contains("quarenta e cinco graus"))
        assertTrue(composeRule.textOf(TestTags.REFERENCE_LABEL).contains("Norte magnético"))
        assertTrue(composeRule.textOf(TestTags.CALIBRATION_STATUS).contains("Calibração alta"))
        assertTrue(composeRule.textOf(TestTags.STABILITY_STATUS).contains("estável"))
        composeRule.onNodeWithTag(TestTags.READER_LIVE_REGION).assertDoesNotExist()

        // O controle de consulta existe e pode ser acionado.
        composeRule.clickTag(TestTags.QUERY_DIRECTION_BUTTON)
        // Ajuda de calibração acessível em diálogo.
        composeRule.clickTag(TestTags.CALIBRATION_HELP_BUTTON)
        composeRule.onNodeWithText("Calibração da bússola").assertExists()
        composeRule.onNodeWithText("Fechar").performClick()
        composeRule.onNodeWithText("Calibração da bússola").assertDoesNotExist()

        // Atualiza a cada leitura: o texto acompanha a nova direção.
        fake.emitAzimuth(157.5)
        composeRule.waitForTextContains(TestTags.AZIMUTH_DISPLAY, "Sul-sudeste")
    }

    @Test
    fun unavailableSensorsShowAccessibleMessage() {
        val unavailable = FakeCompassDataSource(SensorAvailability())
        app.container.compassDataSource = unavailable
        unavailable.emitUnavailable("Este aparelho não tem magnetômetro, acelerômetro nem vetor de rotação. A bússola não pode funcionar.")
        launch()
        composeRule.openFromHome("compass")
        composeRule.waitForNode(TestTags.SENSOR_UNAVAILABLE)
        assertTrue(composeRule.textOf(TestTags.SENSOR_UNAVAILABLE).contains("não pode funcionar"))
        assertTrue(composeRule.textOf(TestTags.SENSOR_LIST).contains("Magnetômetro: indisponível"))
    }

    @Test
    fun trueNorthReferenceUsesDeclinationAndKeepsMagneticWithoutLocation() {
        runBlocking {
            app.container.settingsRepository.setAzimuthReference(br.org.bussolaacessivel.geo.AzimuthReference.TRUE)
        }
        fake.emitAzimuth(90.0)
        launch()
        composeRule.openFromHome("compass")
        composeRule.waitForNode(TestTags.COMPASS_SCREEN)
        // Sem localização: mantém norte magnético e informa claramente.
        composeRule.waitForTextContains(TestTags.REFERENCE_LABEL, "Localização não definida")
        composeRule.waitForTextContains(TestTags.REFERENCE_LABEL, "Norte magnético")
        scenario?.close()

        // Com localização: converte para norte geográfico.
        runBlocking {
            app.container.settingsRepository.setObserverLocation(-23.55, -46.63, 760.0)
        }
        launch()
        composeRule.openFromHome("compass")
        composeRule.waitForTextContains(TestTags.REFERENCE_LABEL, "Norte geográfico")
        composeRule.waitForTextContains(TestTags.REFERENCE_LABEL, "Declinação magnética")
    }

    @Test
    fun readerLiveRegionUpdatesAtConfiguredInterval() {
        runBlocking { app.container.settingsRepository.setReaderUpdate(ReaderUpdateMode.FIVE_SECONDS) }
        fake.emitAzimuth(90.0)
        launch()
        composeRule.openFromHome("compass")
        composeRule.waitForNode(TestTags.READER_LIVE_REGION)
        composeRule.waitForTextContains(TestTags.READER_LIVE_REGION, "Aguardando leitura")
        composeRule.waitForTextContains(TestTags.READER_LIVE_REGION, "noventa graus", timeoutMillis = 9_000)
    }

    @Test
    fun directionSystemAndDecimalSettingChangeDisplayedText() {
        runBlocking {
            app.container.settingsRepository.setDirectionSystem(br.org.bussolaacessivel.compass.DirectionSystem.EIGHT)
            app.container.settingsRepository.setAzimuthDecimals(1)
        }
        fake.emitAzimuth(45.3)
        launch()
        composeRule.openFromHome("compass")
        composeRule.waitForTextContains(TestTags.AZIMUTH_DISPLAY, "45,3°")
        assertTrue(composeRule.textOf(TestTags.AZIMUTH_DISPLAY).contains("Nordeste"))
    }
}

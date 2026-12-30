package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class SettingsTest {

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
    fun observerLocationReferenceAndTolerance() {
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("settings")
        composeRule.waitForNode(TestTags.SETTINGS_SCREEN)

        // Localização inválida.
        composeRule.onNodeWithTag(TestTags.OBSERVER_LAT_FIELD).performScrollTo().performTextInput("200")
        composeRule.onNodeWithTag(TestTags.OBSERVER_LON_FIELD).performScrollTo().performTextInput("-46,63")
        composeRule.clickTag(TestTags.OBSERVER_SAVE_BUTTON)
        composeRule.waitForTextContains(TestTags.OBSERVER_MESSAGE, "Latitude inválida")

        // Localização válida.
        composeRule.onNodeWithTag(TestTags.OBSERVER_LAT_FIELD).performScrollTo().performTextReplacement("-23,55")
        composeRule.onNodeWithTag(TestTags.OBSERVER_ALT_FIELD).performScrollTo().performTextInput("760")
        composeRule.clickTag(TestTags.OBSERVER_SAVE_BUTTON)
        composeRule.waitForTextContains(TestTags.OBSERVER_MESSAGE, "Localização do observador salva")
        composeRule.waitForText("Localização salva", substring = true)
        composeRule.waitUntil(5_000) {
            val s = runBlocking { app.container.settingsRepository.current() }
            s.hasObserverLocation && s.observerLatitude == -23.55 && s.observerLongitude == -46.63 && s.observerAltitudeM == 760.0
        }

        // Referencial: norte geográfico passa a usar a declinação calculada.
        composeRule.clickTag(TestTags.REFERENCE_PREFIX + AzimuthReference.TRUE.name)
        composeRule.waitForText("Declinação magnética atual no local", substring = true)
        composeRule.waitUntil(5_000) { runBlocking { app.container.settingsRepository.current().azimuthReference == AzimuthReference.TRUE } }

        // Tolerância de apontamento.
        composeRule.clickTag(TestTags.tolerancia(10))
        composeRule.waitUntil(5_000) { runBlocking { app.container.settingsRepository.current().pointingToleranceDeg == 10.0 } }

        // Limpar localização.
        composeRule.clickTag(TestTags.OBSERVER_CLEAR_BUTTON)
        composeRule.waitForTextContains(TestTags.OBSERVER_MESSAGE, "removida")
        composeRule.waitUntil(5_000) { runBlocking { !app.container.settingsRepository.current().hasObserverLocation } }
    }

    @Test
    fun openPropagationUrlValidationAndStatus() {
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("settings")
        composeRule.waitForNode(TestTags.SETTINGS_SCREEN)

        // URL não HTTPS é recusada.
        composeRule.onNodeWithTag(TestTags.PROPAGATION_URL_FIELD).performScrollTo().performTextInput("http://exemplo.org")
        composeRule.clickTag(TestTags.PROPAGATION_SAVE_BUTTON)
        composeRule.waitForText("Informe um endereço HTTPS válido", substring = true)
        composeRule.waitUntil(3_000) { runBlocking { app.container.settingsRepository.current().openPropagationBaseUrl.isEmpty() } }

        // Sem endereço, o teste informa que a camada está desativada.
        composeRule.onNodeWithTag(TestTags.PROPAGATION_URL_FIELD).performScrollTo().performTextReplacement("")
        composeRule.clickTag(TestTags.PROPAGATION_TEST_BUTTON)
        composeRule.waitForTextContains(TestTags.PROPAGATION_STATUS, "Nenhum endereço configurado")

        // Endereço HTTPS salvo (não é feita conexão ao salvar).
        composeRule.onNodeWithTag(TestTags.PROPAGATION_URL_FIELD).performScrollTo().performTextInput("https://127.0.0.1:9/openpropagation")
        composeRule.clickTag(TestTags.PROPAGATION_SAVE_BUTTON)
        composeRule.waitForTextContains(TestTags.PROPAGATION_STATUS, "Endereço salvo")
        composeRule.waitUntil(5_000) {
            runBlocking { app.container.settingsRepository.current().openPropagationBaseUrl == "https://127.0.0.1:9/openpropagation" }
        }
        // Teste contra porta fechada: falha tratada, sem travar o aplicativo.
        composeRule.clickTag(TestTags.PROPAGATION_TEST_BUTTON)
        composeRule.waitForTextContains(TestTags.PROPAGATION_STATUS, "Sem resposta do serviço OpenPropagation", timeoutMillis = 15_000)
    }

    @Test
    fun updateSettingsAndManualCheckReportStatus() {
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("settings")
        composeRule.waitForNode(TestTags.SETTINGS_SCREEN)

        composeRule.waitForText("Versão instalada", substring = true)
        composeRule.waitForText("1.0.0", substring = false)

        // Desliga e religa a verificação automática.
        composeRule.onNodeWithTag(TestTags.UPDATE_AUTO_TOGGLE).performScrollTo().performClick()
        composeRule.waitUntil(5_000) { runBlocking { !app.container.settingsRepository.current().updateAutoCheck } }
        composeRule.onNodeWithTag(TestTags.UPDATE_AUTO_TOGGLE).performScrollTo().performClick()
        composeRule.waitUntil(5_000) { runBlocking { app.container.settingsRepository.current().updateAutoCheck } }

        // Intervalo de 6 horas.
        composeRule.clickTag(TestTags.updateInterval(6))
        composeRule.waitUntil(5_000) { runBlocking { app.container.settingsRepository.current().updateIntervalHours == 6 } }

        // Verificação manual: sem release publicada (ou sem rede), o estado é informado de forma acessível.
        composeRule.clickTag(TestTags.CHECK_UPDATES_BUTTON)
        composeRule.waitUntil(35_000) {
            val text = composeRule.textOf(TestTags.UPDATE_STATUS)
            text.isNotEmpty() && !text.startsWith("Consultando")
        }
        val status = composeRule.textOf(TestTags.UPDATE_STATUS)
        assertTrue(
            "Status inesperado da verificação: $status",
            status.contains("Não foi possível verificar atualizações") ||
                status.contains("versão mais recente") ||
                status.contains("Nova versão disponível")
        )
        // Sem release, nenhum diálogo de atualização aparece.
        assertFalse(composeRule.textOf(TestTags.UPDATE_DIALOG).contains("Atualização disponível"))

        val settings = runBlocking { app.container.settingsRepository.current() }
        assertNotNull(settings.lastUpdateCheckMillis)
        assertTrue(settings.updateAutoCheck)
        assertEquals(6, settings.updateIntervalHours)
    }
}

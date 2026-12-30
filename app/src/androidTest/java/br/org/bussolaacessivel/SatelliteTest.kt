package br.org.bussolaacessivel

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import br.org.bussolaacessivel.satellites.Tle
import br.org.bussolaacessivel.satellites.TleParser
import br.org.bussolaacessivel.storage.SatelliteEntity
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
class SatelliteTest {

    companion object {
        const val ISS_LINE1 = "1 25544U 98067A   26364.21564957  .00009385  00000+0  17180-3 0  9994"
        const val ISS_LINE2 = "2 25544  51.6326  49.8177 0006427 183.1613 176.9336 15.50060364602141"
    }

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
    fun lookAnglesPassesAndPointingFromStoredTle() {
        runBlocking {
            app.container.settingsRepository.setObserverLocation(-23.55, -46.63, 760.0)
            val elements = TleParser.parseElements(Tle("ISS (ZARYA)", 25544, ISS_LINE1, ISS_LINE2))!!
            app.container.database.satelliteDao().upsertAll(
                listOf(
                    SatelliteEntity(
                        noradId = 25544,
                        name = "ISS (ZARYA)",
                        line1 = ISS_LINE1,
                        line2 = ISS_LINE2,
                        epochMillis = elements.epochMillis,
                        fetchedAtMillis = System.currentTimeMillis(),
                        source = "Teste"
                    )
                )
            )
        }
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("satellites")
        composeRule.waitForNode(TestTags.SATELLITES_SCREEN)
        composeRule.waitForText("ISS (ZARYA)")
        composeRule.waitForText("Idade:", substring = true)
        composeRule.waitForText("Observador", substring = true)

        composeRule.clickTag(TestTags.satelliteSelect(25544))
        composeRule.waitForNode(TestTags.SATELLITE_LOOK_PANEL)
        composeRule.waitForTextContains(TestTags.SATELLITE_LOOK_PANEL, "Azimute", timeoutMillis = 10_000)
        assertTrue(composeRule.textOf(TestTags.SATELLITE_LOOK_PANEL).contains("Elevação"))
        assertTrue(composeRule.textOf(TestTags.SATELLITE_LOOK_PANEL).contains("Distância"))
        assertTrue(composeRule.textOf(TestTags.SATELLITE_LOOK_PANEL).contains("Deslocamento"))
        assertTrue(composeRule.textOf(TestTags.SATELLITE_AGE).contains("idade"))
        assertTrue(composeRule.textOf(TestTags.SATELLITE_AGE).contains("fonte"))

        // Passagens: aguarda o cálculo terminar (lista com "Início" ou aviso de nenhuma passagem).
        composeRule.waitUntil(25_000) {
            val text = composeRule.textOf(TestTags.SATELLITE_PASSES)
            text.contains("Início") || text.contains("Nenhuma passagem") || text.contains("Não foi possível")
        }
        assertTrue(!composeRule.textOf(TestTags.SATELLITE_PASSES).contains("Calculando passagens"))

        composeRule.clickTag(TestTags.SATELLITE_LOOK_QUERY_BUTTON)
        composeRule.clickTag("satellite_point_25544")
        composeRule.waitForNode(TestTags.POINTING_SCREEN)
        composeRule.waitForTextContains(TestTags.TARGET_POINT_LABEL, "Satélite ISS (ZARYA)")
    }

    @Test
    fun invalidManualTleIsRejected() {
        scenario = MainActivityLauncher.launch()
        composeRule.openFromHome("satellites")
        composeRule.waitForNode(TestTags.ADD_SATELLITE_BUTTON)
        composeRule.clickTag(TestTags.ADD_SATELLITE_BUTTON)
        composeRule.waitForNode(TestTags.SATELLITE_SAVE_TLE_BUTTON)

        // Sem linhas.
        composeRule.clickTag(TestTags.SATELLITE_SAVE_TLE_BUTTON)
        composeRule.waitForTextContains(TestTags.SATELLITE_STATUS, "Informe a linha 1 e a linha 2 do TLE.")

        // Checksum inválido na linha 1.
        composeRule.onNodeWithTag(TestTags.SATELLITE_TLE_NAME_FIELD).performScrollTo().performTextInput("ISS teste")
        composeRule.onNodeWithTag(TestTags.SATELLITE_TLE_LINE1_FIELD).performScrollTo()
            .performTextInput(ISS_LINE1.dropLast(1) + "0")
        composeRule.onNodeWithTag(TestTags.SATELLITE_TLE_LINE2_FIELD).performScrollTo().performTextInput(ISS_LINE2)
        composeRule.clickTag(TestTags.SATELLITE_SAVE_TLE_BUTTON)
        composeRule.waitForTextContains(TestTags.SATELLITE_STATUS, "TLE inválido", timeoutMillis = 6_000)

        // Número NORAD inválido.
        composeRule.onNodeWithTag(TestTags.SATELLITE_NORAD_FIELD).performScrollTo()
        composeRule.clickTag(TestTags.SATELLITE_FETCH_BUTTON)
        composeRule.waitForTextContains(TestTags.SATELLITE_STATUS, "número NORAD válido")
    }
}

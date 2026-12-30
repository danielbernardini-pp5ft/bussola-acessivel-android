package br.org.bussolaacessivel

import android.content.Context
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verificações automatizadas de acessibilidade com o Accessibility Test Framework (ATF)
 * sobre a árvore de acessibilidade real da janela (UiAutomation).
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class AccessibilityAtfTest {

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
        fake.emitAzimuth(45.0)
        app.container.compassDataSource = fake
        runBlocking {
            app.container.database.clearAllTables()
            app.container.settingsRepository.clearAllForTests()
        }
        scenario = MainActivityLauncher.launch()
        composeRule.waitForNode(TestTags.HOME_SCREEN, 8_000)
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    private fun checkCurrentScreen(name: String) {
        composeRule.waitForIdle()
        Thread.sleep(400)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Roda duas vezes: a segunda passada pega nós criados após o layout estabilizar.
        var issues = AtfRunner.runOnActiveWindow(instrumentation)
        if (issues.any { it.type == "ERROR" }) {
            Thread.sleep(300)
            issues = AtfRunner.runOnActiveWindow(instrumentation)
        }
        val errors = issues.filter { it.type == "ERROR" }
        val warnings = issues.filter { it.type == "WARNING" }
        Log.i(TAG, "Tela $name: ${errors.size} erros, ${warnings.size} avisos")
        issues.forEach { Log.i(TAG, "  [${it.type}] ${it.check}: ${it.message}") }
        assertTrue(
            "Tela $name tem erros do ATF: " + errors.joinToString(" | ") { "${it.check}: ${it.message}" },
            errors.isEmpty()
        )
    }

    @Test
    fun homePassesAtf() = checkCurrentScreen("Início")

    @Test
    fun compassPassesAtf() {
        composeRule.openFromHome("compass")
        composeRule.waitForNode(TestTags.COMPASS_SCREEN)
        checkCurrentScreen("Bússola")
    }

    @Test
    fun pointingPassesAtf() {
        composeRule.openFromHome("pointing")
        composeRule.waitForNode(TestTags.POINTING_SCREEN)
        composeRule.onNodeWithTag(TestTags.POINTING_TARGET_FIELD).performScrollTo().performTextInput("135")
        composeRule.clickTag(TestTags.POINTING_APPLY_BUTTON)
        composeRule.waitForTextContains(TestTags.POINTING_STATE, "Girar")
        checkCurrentScreen("Apontamento")
    }

    @Test
    fun radioPassesAtf() {
        composeRule.openFromHome("radio")
        composeRule.waitForNode(TestTags.RADIO_SCREEN)
        checkCurrentScreen("Radioamador")
    }

    @Test
    fun antennasPassesAtf() {
        composeRule.openFromHome("antennas")
        composeRule.waitForNode(TestTags.ANTENNAS_SCREEN)
        checkCurrentScreen("Antenas")
    }

    @Test
    fun repeatersPassesAtf() {
        composeRule.openFromHome("repeaters")
        composeRule.waitForNode(TestTags.REPEATERS_SCREEN)
        checkCurrentScreen("Repetidoras")
    }

    @Test
    fun satellitesPassesAtf() {
        composeRule.openFromHome("satellites")
        composeRule.waitForNode(TestTags.SATELLITES_SCREEN)
        checkCurrentScreen("Satélites")
    }

    @Test
    fun accessibilitySettingsPassesAtf() {
        composeRule.openFromHome("accessibility")
        composeRule.waitForNode(TestTags.ACCESSIBILITY_SCREEN)
        checkCurrentScreen("Acessibilidade e aparência")
    }

    @Test
    fun settingsPassesAtf() {
        composeRule.openFromHome("settings")
        composeRule.waitForNode(TestTags.SETTINGS_SCREEN)
        checkCurrentScreen("Configurações")
    }

    companion object {
        private const val TAG = "AtfTest"
    }
}

package br.org.bussolaacessivel

import android.app.Instrumentation
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.CompassState
import br.org.bussolaacessivel.compass.ProcessedReading
import br.org.bussolaacessivel.compass.SensorAvailability
import br.org.bussolaacessivel.compass.SensorSource
import br.org.bussolaacessivel.compass.SensorStability
import br.org.bussolaacessivel.sensors.CompassDataSource
import br.org.bussolaacessivel.ui.TestTags
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Fonte simulada de leituras da bússola para os testes instrumentados. */
class FakeCompassDataSource(
    private val availabilityState: SensorAvailability =
        SensorAvailability(rotationVector = true, magnetometer = true, accelerometer = true, gyroscope = true)
) : CompassDataSource {

    private val flow = MutableStateFlow<CompassState>(
        CompassState.Active(reading(45.0))
    )

    override fun availability(): SensorAvailability = availabilityState

    override fun readings(): Flow<CompassState> = flow

    fun emitAzimuth(
        azimuthDeg: Double,
        accuracy: AccuracyLevel = AccuracyLevel.HIGH,
        stability: SensorStability = SensorStability.STABLE,
        tiltDeg: Double = 0.0,
        interference: Boolean = false
    ) {
        flow.value = CompassState.Active(reading(azimuthDeg, accuracy, stability, tiltDeg, interference))
    }

    fun emitUnavailable(message: String) {
        flow.value = CompassState.Unavailable(availabilityState, message)
    }

    companion object {
        fun reading(
            azimuthDeg: Double,
            accuracy: AccuracyLevel = AccuracyLevel.HIGH,
            stability: SensorStability = SensorStability.STABLE,
            tiltDeg: Double = 0.0,
            interference: Boolean = false
        ): ProcessedReading = ProcessedReading(
            azimuthMagneticDeg = azimuthDeg,
            tiltDeg = tiltDeg,
            accuracy = accuracy,
            magneticMagnitudeUt = 45.0,
            stability = stability,
            magneticInterference = interference,
            source = SensorSource.ROTATION_VECTOR,
            timestampNanos = 0L
        )
    }
}

/**
 * Abre e fecha a MainActivity durante os testes instrumentados.
 *
 * Em aparelhos Xiaomi/MIUI, a restrição de "iniciar atividade em segundo plano" nega o
 * startActivity feito pelo processo de instrumentação quando outro app está em primeiro plano
 * (log "MIUILOG- Permission Denied Activity"). Por isso a activity é aberta pelo shell
 * (am start, uid shell é permitido pelo sistema) e fechada com finish() na thread principal.
 */
class MainActivityHandle internal constructor(private val instrumentation: Instrumentation) : AutoCloseable {
    override fun close() {
        MainActivityLauncher.finishAll(instrumentation)
    }
}

object MainActivityLauncher {
    fun launch(): MainActivityHandle {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        finishAll(instrumentation)
        val pkg = instrumentation.targetContext.packageName
        val command = "am start -W -n $pkg/br.org.bussolaacessivel.MainActivity"
        val output = instrumentation.uiAutomation.executeShellCommand(command).use { pfd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).readBytes().toString(Charsets.UTF_8)
        }
        val deadline = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < deadline) {
            if (resumedMain(instrumentation)) return MainActivityHandle(instrumentation)
            Thread.sleep(100)
        }
        throw AssertionError("A MainActivity não abriu em 15 s. Saída do am start: $output")
    }

    private fun resumedMain(instrumentation: Instrumentation): Boolean {
        var resumed = false
        instrumentation.runOnMainSync {
            resumed = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).any { it is MainActivity }
        }
        return resumed
    }

    fun finishAll(instrumentation: Instrumentation) {
        instrumentation.runOnMainSync {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            (monitor.getActivitiesInStage(Stage.RESUMED) + monitor.getActivitiesInStage(Stage.STARTED) +
                monitor.getActivitiesInStage(Stage.PAUSED)).distinct().forEach { runCatching { it.finish() } }
        }
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            var remaining = false
            instrumentation.runOnMainSync {
                val monitor = ActivityLifecycleMonitorRegistry.getInstance()
                remaining = monitor.getActivitiesInStage(Stage.RESUMED).isNotEmpty() ||
                    monitor.getActivitiesInStage(Stage.STARTED).isNotEmpty() ||
                    monitor.getActivitiesInStage(Stage.PAUSED).isNotEmpty()
            }
            if (!remaining) break
            Thread.sleep(50)
        }
        Thread.sleep(250)
    }
}

/**
 * Textos disponibilizados no nó com a tag indicada.
 * Usa a árvore mesclada quando o nó tem texto próprio; caso contrário, coleta os textos
 * de todos os descendentes do nó (árvore sem mesclagem), inclusive em contêineres aninhados.
 */
fun ComposeTestRule.textOf(tag: String): String {
    val nodes = onAllNodesWithTag(tag).fetchSemanticsNodes()
    val direct = nodes.firstOrNull()?.config?.getOrNull(SemanticsProperties.Text)
        ?.joinToString(" ") { it.text }.orEmpty()
    if (direct.isNotEmpty()) return direct
    val unmerged = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    if (unmerged.isEmpty()) return ""
    val parts = mutableListOf<String>()
    fun collect(node: SemanticsNode) {
        node.config.getOrNull(SemanticsProperties.Text)?.forEach { parts += it.text }
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.let { parts += it }
        node.children.forEach { collect(it) }
    }
    collect(unmerged.first())
    return parts.joinToString(" ")
}

fun ComposeTestRule.contentDescriptionOf(tag: String): String {
    val nodes = onAllNodesWithTag(tag).fetchSemanticsNodes()
        .ifEmpty { onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes() }
    if (nodes.isEmpty()) return ""
    val list = nodes.first().config.getOrNull(SemanticsProperties.ContentDescription) ?: return ""
    return list.joinToString(" ")
}

fun ComposeTestRule.waitForNode(tag: String, timeoutMillis: Long = 5_000) {
    waitUntil(timeoutMillis) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
}

fun ComposeTestRule.waitForTextContains(tag: String, expected: String, timeoutMillis: Long = 5_000) {
    waitUntil(timeoutMillis) { textOf(tag).contains(expected) }
}

fun ComposeTestRule.waitForTextEquals(tag: String, expected: String, timeoutMillis: Long = 5_000) {
    waitUntil(timeoutMillis) { textOf(tag) == expected }
}

fun ComposeTestRule.waitForText(text: String, substring: Boolean = false, timeoutMillis: Long = 5_000) {
    waitUntil(timeoutMillis) { onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
}

fun ComposeTestRule.clickTag(tag: String) {
    val node = onNodeWithTag(tag)
    runCatching { node.performScrollTo() }
    node.performClick()
}

/** Navega pela tela inicial até a tela desejada. */
fun ComposeTestRule.openFromHome(key: String) {
    waitForNode(TestTags.HOME_SCREEN)
    clickTag(TestTags.HOME_PREFIX + key)
}

/** Roda as verificações do Accessibility Test Framework (ATF) sobre a janela ativa. */
object AtfRunner {
    data class Issue(val type: String, val check: String, val message: String)

    fun runOnActiveWindow(instrumentation: Instrumentation): List<Issue> {
        instrumentation.waitForIdleSync()
        val node = instrumentation.uiAutomation.rootInActiveWindow ?: return emptyList()
        val context: Context = instrumentation.targetContext
        val hierarchy = com.google.android.apps.common.testing.accessibility.framework.uielement.AccessibilityHierarchyAndroid
            .newBuilder(node, context).build()
        val params = com.google.android.apps.common.testing.accessibility.framework.Parameters()
        runCatching {
            val bitmap: Bitmap? = instrumentation.uiAutomation.takeScreenshot()
            if (bitmap != null) {
                params.putScreenCapture(BitmapImage(bitmap))
            }
        }
        val checks = com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
            .getAccessibilityHierarchyChecksForPreset(com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset.LATEST)
        val issues = mutableListOf<Issue>()
        for (check in checks) {
            val results = runCatching {
                check.runCheckOnHierarchy(hierarchy, null, params)
            }.getOrElse { emptyList() }
            for (result in results) {
                val type = result.type.name
                if (type == "ERROR" || type == "WARNING") {
                    issues += Issue(type, check.javaClass.simpleName, result.getMessage(java.util.Locale("pt", "BR")).toString())
                }
            }
        }
        return issues
    }

    private class BitmapImage(private val bitmap: Bitmap) :
        com.google.android.apps.common.testing.accessibility.framework.utils.contrast.Image {
        override fun getHeight(): Int = bitmap.height
        override fun getWidth(): Int = bitmap.width
        override fun getPixels(): IntArray {
            val array = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(array, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            return array
        }

        override fun crop(left: Int, top: Int, right: Int, bottom: Int):
            com.google.android.apps.common.testing.accessibility.framework.utils.contrast.Image =
            BitmapImage(Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top))
    }
}

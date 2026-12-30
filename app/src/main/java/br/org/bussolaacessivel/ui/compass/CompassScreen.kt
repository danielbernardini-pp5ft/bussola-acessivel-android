package br.org.bussolaacessivel.ui.compass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.CompassState
import br.org.bussolaacessivel.compass.CompassTexts
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.compass.SensorStability
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.ActionButton
import br.org.bussolaacessivel.ui.components.InfoCard
import br.org.bussolaacessivel.ui.components.ScreenScaffold
import br.org.bussolaacessivel.ui.components.SectionTitle
import br.org.bussolaacessivel.ui.components.StatusBanner
import br.org.bussolaacessivel.ui.components.ValueRow
import br.org.bussolaacessivel.ui.containerViewModelFactory
import br.org.bussolaacessivel.ui.haptics.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun CompassScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: CompassViewModel = viewModel(factory = containerViewModelFactory(container) { CompassViewModel(it) })
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = remember { Haptics(context) }
    val settings = state.settings
    var showHelp by remember { mutableStateOf(false) }

    // Região "live" educada: o texto só muda no intervalo escolhido; o foco nunca é movido.
    val mode = settings.readerUpdate
    val latestSpoken by rememberUpdatedState(state.spoken)
    var liveText by remember { mutableStateOf("") }
    LaunchedEffect(mode) {
        liveText = ""
        if (mode.seconds <= 0) return@LaunchedEffect
        while (isActive) {
            delay(mode.seconds * 1000L)
            if (latestSpoken.isNotEmpty()) liveText = latestSpoken
        }
    }

    // Feedback tátil: vibração curta ao entrar em nova direção cardeal (8 pontos).
    val reading = state.reading
    val cardinalIndex = state.displayedAzimuthDeg?.let { DirectionClassifier.classify(it, DirectionSystem.EIGHT).index }
    var lastCardinal by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(cardinalIndex, settings.hapticCardinal) {
        val idx = cardinalIndex ?: return@LaunchedEffect
        if (settings.hapticCardinal) {
            val prev = lastCardinal
            if (prev != null && prev != idx) haptics.cardinal()
        }
        lastCardinal = idx
    }

    // Feedback tátil: alerta quando a leitura fica instável (limitado a um alerta a cada 5 s).
    var lastStability by remember { mutableStateOf<SensorStability?>(null) }
    var lastAlertAt by remember { mutableStateOf(0L) }
    LaunchedEffect(reading?.stability, settings.hapticSensorAlert) {
        val stability = reading?.stability ?: return@LaunchedEffect
        val prev = lastStability
        val now = System.currentTimeMillis()
        if (settings.hapticSensorAlert && stability == SensorStability.UNSTABLE &&
            prev != null && prev != SensorStability.UNSTABLE && now - lastAlertAt > 5_000L
        ) {
            haptics.sensorAlert()
            lastAlertAt = now
        }
        lastStability = stability
    }

    ScreenScaffold(title = "Bússola", testTag = TestTags.COMPASS_SCREEN, onBack = onBack) {
        StatusBanner(
            text = CompassTexts.referenceSummary(state.reference.label, state.reference.note),
            tag = TestTags.REFERENCE_LABEL
        )

        when (val compass = state.compass) {
            is CompassState.Unavailable -> {
                StatusBanner(text = compass.message, isError = true, tag = TestTags.SENSOR_UNAVAILABLE)
                ValueRow("Precisão", "Indisponível", tag = TestTags.CALIBRATION_STATUS)
                ValueRow("Estabilidade", "Indisponível", tag = TestTags.STABILITY_STATUS)
            }
            else -> {
                val azimuth = state.displayedAzimuthDeg
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag(TestTags.AZIMUTH_DISPLAY)
                        .semantics(mergeDescendants = true) {
                            if (state.spoken.isNotEmpty()) contentDescription = state.spoken
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = azimuth?.let { AngleMath.formatAzimuth(it, settings.azimuthDecimals) } ?: "—",
                        fontSize = if (settings.largeIndicators) 96.sp else 68.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(TestTags.AZIMUTH_VALUE)
                    )
                    Text(
                        text = state.directionName ?: "Aguardando leitura dos sensores…",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(TestTags.DIRECTION_NAME)
                    )
                    Text(
                        text = state.reference.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                if (!settings.simplifiedUi) {
                    CompassRose(azimuthDeg = azimuth)
                }
                ActionButton(
                    text = "Consultar direção",
                    onClick = { view.announceForAccessibility(vm.queryMessage(state)) },
                    tag = TestTags.QUERY_DIRECTION_BUTTON
                )
                if (mode.seconds > 0) {
                    ValueRow(
                        label = "Atualização para leitor de tela: ${mode.label.lowercase()}",
                        value = liveText.ifEmpty { "Aguardando leitura dos sensores." },
                        tag = TestTags.READER_LIVE_REGION,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (reading != null) {
                    ValueRow("Precisão", CompassTexts.calibrationText(reading.accuracy), tag = TestTags.CALIBRATION_STATUS)
                    ValueRow("Estabilidade", CompassTexts.stabilityText(reading.stability), tag = TestTags.STABILITY_STATUS)
                    if (reading.magneticInterference) {
                        StatusBanner(text = CompassTexts.interferenceText(true), isError = true)
                    }
                } else {
                    InfoCard("Aguardando a primeira leitura dos sensores. Segure o telefone na horizontal, com a tela para cima.")
                    ValueRow("Precisão", "Aguardando leitura", tag = TestTags.CALIBRATION_STATUS)
                    ValueRow("Estabilidade", CompassTexts.stabilityText(SensorStability.UNKNOWN), tag = TestTags.STABILITY_STATUS)
                }
            }
        }

        SectionTitle("Calibração e interferência")
        InfoCard(
            "Posição de referência: telefone na horizontal, tela para cima, borda superior apontando para frente. " +
                "O azimute indicado é o da borda superior do telefone."
        )
        if (reading != null) {
            ValueRow("Campo magnético medido", CompassTexts.fieldStrengthText(reading.magneticMagnitudeUt))
            InfoCard(CompassTexts.interferenceText(reading.magneticInterference))
        }
        ActionButton(
            text = "Como calibrar a bússola",
            onClick = { showHelp = true },
            tag = TestTags.CALIBRATION_HELP_BUTTON,
            secondary = true
        )
        SectionTitle("Sensores")
        InfoCard(
            text = CompassTexts.sensorsSummary(state.availability, state.availability.selectedSource),
            tag = TestTags.SENSOR_LIST
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Calibração da bússola") },
            text = { Text(CompassTexts.CALIBRATION_HELP_TEXT) },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun CompassRose(azimuthDeg: Double?) {
    val lineColor = MaterialTheme.colorScheme.outline
    val needleColor = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .padding(8.dp)
            .semantics {
                contentDescription = "Rosa dos ventos ilustrativa. O Norte fica no topo. A direção atual está descrita em texto."
            }
    ) {
        val radius = min(size.width, size.height) / 2f - 6f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = background, radius = radius, center = center)
        drawCircle(color = lineColor, radius = radius, center = center, style = Stroke(width = 4f))
        for (i in 0 until 16) {
            val angle = Math.toRadians(i * 22.5 - 90.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val inner = when {
                i % 4 == 0 -> radius * 0.82f
                i % 2 == 0 -> radius * 0.86f
                else -> radius * 0.9f
            }
            drawLine(
                color = lineColor,
                start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                end = Offset(center.x + cosA * radius, center.y + sinA * radius),
                strokeWidth = if (i % 4 == 0) 6f else 3f
            )
        }
        if (azimuthDeg != null) {
            val rad = Math.toRadians(azimuthDeg - 90.0)
            val tip = Offset(
                center.x + cos(rad).toFloat() * radius * 0.72f,
                center.y + sin(rad).toFloat() * radius * 0.72f
            )
            drawLine(color = needleColor, start = center, end = tip, strokeWidth = 12f, cap = StrokeCap.Round)
            drawCircle(color = lineColor, radius = 10f, center = center)
        }
    }
}

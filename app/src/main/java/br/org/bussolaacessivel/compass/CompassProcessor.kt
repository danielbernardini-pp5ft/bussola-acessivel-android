package br.org.bussolaacessivel.compass

import br.org.bussolaacessivel.core.AngleMath
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Parâmetros do filtro e da detecção de estabilidade/interferência. */
data class FilterConfig(
    val headingTimeConstantSec: Double = 0.35,
    val tiltTimeConstantSec: Double = 0.35,
    val stabilityWindowSec: Double = 1.5,
    val maxSamplesWindow: Int = 64,
    val minStableDurationSec: Double = 0.5,
    val unstableRateDegPerSec: Double = 30.0,
    val moderateRateDegPerSec: Double = 12.0,
    val unstableSpreadDeg: Double = 6.0,
    val moderateSpreadDeg: Double = 2.5,
    val minFieldUt: Double = 15.0,
    val maxFieldUt: Double = 90.0,
    val baselineTimeConstantSec: Double = 30.0,
    val disturbanceFraction: Double = 0.25,
    val maxMagAgeSec: Double = 2.0,
    val maxGapSec: Double = 2.0
)

/**
 * Processador de leituras da bússola, em Kotlin puro e testável sem hardware.
 *
 * - Aceita vetor de rotação (fonte preferida) ou acelerômetro + magnetômetro.
 * - Rejeita dados inválidos sem interromper o fluxo.
 * - Filtra o azimute com média exponencial circular (sem saltos em 0°/360°).
 * - Estima estabilidade por velocidade angular e dispersão em uma janela recente.
 * - Sinaliza interferência magnética por magnitude de campo fora da faixa
 *   terrestre ou desvio em relação a uma linha de base adaptativa lenta.
 */
class CompassProcessor(
    private val config: FilterConfig = FilterConfig()
) {
    private data class Sample(val timestampNanos: Long, val azimuthDeg: Double)

    private var accuracy: AccuracyLevel = AccuracyLevel.UNKNOWN
    private val window = ArrayDeque<Sample>()

    private var lastTimestampNanos: Long = Long.MIN_VALUE
    private var hasHeading = false
    private var headingX = 0.0
    private var headingY = 0.0
    private var hasTilt = false
    private var tilt = 0.0

    private var magBaseline: Double? = null
    private var magBaselineTimestampNanos: Long = 0L
    private var lastMagUt: Double? = null
    private var lastMagTimestampNanos: Long = 0L

    /** Atualiza o nível de precisão informado pelo Android (onAccuracyChanged). */
    fun setAccuracy(level: AccuracyLevel) {
        accuracy = level
    }

    /** Limpa todo o estado (filtro, janela e linha de base magnética). */
    fun reset() {
        window.clear()
        hasHeading = false
        headingX = 0.0
        headingY = 0.0
        hasTilt = false
        tilt = 0.0
        lastTimestampNanos = Long.MIN_VALUE
        magBaseline = null
        magBaselineTimestampNanos = 0L
        lastMagUt = null
        lastMagTimestampNanos = 0L
        accuracy = AccuracyLevel.UNKNOWN
    }

    /**
     * Alimenta uma leitura do magnetômetro usada apenas para diagnóstico
     * (magnitude do campo e detecção de interferência) quando a fonte
     * principal é o vetor de rotação.
     */
    fun onMagnetometer(values: FloatArray, timestampNanos: Long) {
        if (values.size < 3 || !values.all { it.isFinite() }) return
        val magnitude = sqrt(
            values[0].toDouble() * values[0] + values[1].toDouble() * values[1] + values[2].toDouble() * values[2]
        )
        if (!magnitude.isFinite() || magnitude < OrientationMath.MIN_MAG_UT || magnitude > OrientationMath.MAX_MAG_UT) {
            // Leitura fora de qualquer campo terrestre plausível: não atualiza a linha de base,
            // mas mantém o valor para que a leitura seja marcada como interferida.
            lastMagUt = magnitude.takeIf { it.isFinite() }
            lastMagTimestampNanos = timestampNanos
            return
        }
        lastMagUt = magnitude
        lastMagTimestampNanos = timestampNanos
        updateBaseline(magnitude, timestampNanos)
    }

    /**
     * Processa uma amostra do vetor de rotação.
     * @return leitura filtrada, ou null se os dados forem inválidos/fora de ordem.
     */
    fun processRotationVector(values: FloatArray, timestampNanos: Long): ProcessedReading? {
        val r = FloatArray(9)
        if (!OrientationMath.rotationMatrixFromRotationVector(values, r)) return null
        val mag = lastMagUt.takeIf {
            it != null && lastMagTimestampNanos > 0 &&
                abs(timestampNanos - lastMagTimestampNanos) / 1e9 <= config.maxMagAgeSec
        }
        return processMatrix(r, timestampNanos, mag, SensorSource.ROTATION_VECTOR)
    }

    /**
     * Processa uma amostra combinada de acelerômetro e magnetômetro.
     * @return leitura filtrada, ou null se os dados forem inválidos.
     */
    fun processAccelMag(
        accel: FloatArray,
        mag: FloatArray,
        timestampNanos: Long
    ): ProcessedReading? {
        val r = FloatArray(9)
        if (!OrientationMath.rotationMatrixFromAccelMag(accel, mag, r)) return null
        val magnitude = sqrt(
            mag[0].toDouble() * mag[0] + mag[1].toDouble() * mag[1] + mag[2].toDouble() * mag[2]
        )
        if (magnitude.isFinite()) {
            lastMagUt = magnitude
            lastMagTimestampNanos = timestampNanos
            updateBaseline(magnitude, timestampNanos)
        }
        return processMatrix(r, timestampNanos, lastMagUt, SensorSource.ACCEL_MAG)
    }

    private fun processMatrix(
        r: FloatArray,
        timestampNanos: Long,
        magUt: Double?,
        source: SensorSource
    ): ProcessedReading? {
        val previousTs = lastTimestampNanos
        if (previousTs != Long.MIN_VALUE) {
            if (timestampNanos <= previousTs) return null // amostra repetida ou fora de ordem
            val gapSec = (timestampNanos - previousTs) / 1e9
            if (gapSec > config.maxGapSec) {
                hasHeading = false
                hasTilt = false
                window.clear()
            }
        }
        val rawAzimuth = OrientationMath.azimuthDegrees(r)
        val rawTilt = OrientationMath.tiltDegrees(r)
        if (!rawAzimuth.isFinite() || !rawTilt.isFinite()) return null

        val dt = if (previousTs == Long.MIN_VALUE) 0.0 else ((timestampNanos - previousTs) / 1e9).coerceIn(0.0, 1.0)
        lastTimestampNanos = timestampNanos

        // Filtro exponencial circular do azimute.
        val rad = Math.toRadians(rawAzimuth)
        val cx = cos(rad)
        val cy = sin(rad)
        if (!hasHeading) {
            headingX = cx
            headingY = cy
            hasHeading = true
        } else {
            val alpha = 1.0 - exp(-dt / config.headingTimeConstantSec)
            headingX += alpha * (cx - headingX)
            headingY += alpha * (cy - headingY)
        }
        if (hypot(headingX, headingY) < 1e-9) {
            headingX = cx
            headingY = cy
        }
        val filteredAzimuth = AngleMath.normalize360(Math.toDegrees(atan2(headingY, headingX)))

        // Filtro exponencial da inclinação.
        tilt = if (!hasTilt) {
            hasTilt = true
            rawTilt
        } else {
            val alpha = 1.0 - exp(-dt / config.tiltTimeConstantSec)
            tilt + alpha * (rawTilt - tilt)
        }

        // Janela de estabilidade (usa o azimute bruto, sem filtro, para detectar movimento real).
        val windowNanos = (config.stabilityWindowSec * 1e9).toLong()
        window.addLast(Sample(timestampNanos, rawAzimuth))
        while (window.isNotEmpty() && timestampNanos - window.first().timestampNanos > windowNanos) {
            window.removeFirst()
        }
        while (window.size > config.maxSamplesWindow) window.removeFirst()

        val rawStability = computeStability()
        val interference = isMagneticInterference(magUt)
        val stability = if (interference) SensorStability.UNSTABLE else rawStability

        return ProcessedReading(
            azimuthMagneticDeg = filteredAzimuth,
            tiltDeg = tilt.coerceIn(-90.0, 90.0),
            accuracy = accuracy,
            magneticMagnitudeUt = magUt?.takeIf { it.isFinite() },
            stability = stability,
            magneticInterference = interference,
            source = source,
            timestampNanos = timestampNanos
        )
    }

    private fun updateBaseline(magnitude: Double, timestampNanos: Long) {
        val baseline = magBaseline
        if (baseline == null) {
            magBaseline = magnitude
            magBaselineTimestampNanos = timestampNanos
            return
        }
        val deviation = abs(magnitude - baseline) / baseline
        if (deviation > 0.10) {
            // Campo desviado: congela a linha de base para não "aprender" a interferência.
            return
        }
        val dt = if (timestampNanos > magBaselineTimestampNanos) {
            ((timestampNanos - magBaselineTimestampNanos) / 1e9).coerceIn(0.0, 5.0)
        } else 0.0
        val alpha = 1.0 - exp(-dt / config.baselineTimeConstantSec)
        magBaseline = baseline + alpha * (magnitude - baseline)
        magBaselineTimestampNanos = timestampNanos
    }

    private fun isMagneticInterference(magUt: Double?): Boolean {
        if (magUt == null || !magUt.isFinite()) return false
        if (magUt < config.minFieldUt || magUt > config.maxFieldUt) return true
        val baseline = magBaseline ?: return false
        if (baseline <= 0.0) return false
        return abs(magUt - baseline) / baseline > config.disturbanceFraction
    }

    private fun computeStability(): SensorStability {
        if (window.size < 3) return SensorStability.UNKNOWN
        val first = window.first()
        val last = window.last()
        val durationSec = (last.timestampNanos - first.timestampNanos) / 1e9
        if (durationSec < config.minStableDurationSec) return SensorStability.UNKNOWN

        // Dispersão em torno da direção média.
        var sumX = 0.0
        var sumY = 0.0
        for (s in window) {
            val rad = Math.toRadians(s.azimuthDeg)
            sumX += cos(rad)
            sumY += sin(rad)
        }
        val spread: Double
        if (hypot(sumX, sumY) < 1e-9) {
            spread = 180.0
        } else {
            val mean = Math.toDegrees(atan2(sumY, sumX))
            var maxSpread = 0.0
            for (s in window) {
                maxSpread = max(maxSpread, AngleMath.angularDistance(s.azimuthDeg, mean))
            }
            spread = maxSpread
        }

        // Velocidade angular máxima entre amostras consecutivas.
        var maxRate = 0.0
        var previous: Sample? = null
        for (s in window) {
            val p = previous
            if (p != null) {
                val dt = (s.timestampNanos - p.timestampNanos) / 1e9
                if (dt > 1e-6) {
                    maxRate = max(maxRate, AngleMath.angularDistance(s.azimuthDeg, p.azimuthDeg) / dt)
                }
            }
            previous = s
        }

        return when {
            maxRate > config.unstableRateDegPerSec || spread > config.unstableSpreadDeg ->
                SensorStability.UNSTABLE
            maxRate > config.moderateRateDegPerSec || spread > config.moderateSpreadDeg ->
                SensorStability.MODERATE
            else -> SensorStability.STABLE
        }
    }
}

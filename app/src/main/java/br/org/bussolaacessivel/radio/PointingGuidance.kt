package br.org.bussolaacessivel.radio

import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.AzimuthSpeech
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.compass.SensorStability
import br.org.bussolaacessivel.core.AngleMath
import kotlin.math.abs

/** Estado do apontamento guiado. */
enum class GuidanceState {
    SENSOR_UNAVAILABLE,
    SENSOR_UNSTABLE,
    TURN_CLOCKWISE,
    TURN_COUNTERCLOCKWISE,
    ALIGNED
}

/** Resultado da comparação entre a direção atual e a direção desejada. */
data class GuidanceResult(
    val desiredAzimuthDeg: Double,
    val currentAzimuthDeg: Double?,
    /** Alvo - atual, em (-180, 180]; positivo = sentido horário. */
    val signedDifferenceDeg: Double?,
    val absDifferenceDeg: Double?,
    val toleranceDeg: Double,
    val state: GuidanceState,
    val withinTolerance: Boolean,
    val message: String,
    val spokenMessage: String
)

/**
 * Lógica pura do apontamento guiado.
 *
 * Regra de segurança: o alinhamento (ALIGNED) só é declarado quando a leitura
 * está ESTÁVEL e a precisão do sensor não é baixa nem não confiável.
 * Com leitura instável ou sem calibração, o estado é SENSOR_UNSTABLE e
 * o aplicativo NUNCA afirma que a direção está alinhada.
 */
object PointingGuidance {

    fun evaluate(
        desiredAzimuthDeg: Double,
        currentAzimuthDeg: Double?,
        toleranceDeg: Double,
        stability: SensorStability,
        accuracy: AccuracyLevel,
        decimals: Int = 0,
        directionSystem: DirectionSystem = DirectionSystem.SIXTEEN
    ): GuidanceResult {
        require(desiredAzimuthDeg.isFinite()) { "Azimute desejado inválido" }
        require(toleranceDeg.isFinite() && toleranceDeg > 0.0) { "Tolerância inválida" }
        val target = AngleMath.normalize360(desiredAzimuthDeg)
        val safeDecimals = decimals.coerceIn(0, 1)

        if (currentAzimuthDeg == null || !currentAzimuthDeg.isFinite()) {
            return GuidanceResult(
                desiredAzimuthDeg = target,
                currentAzimuthDeg = null,
                signedDifferenceDeg = null,
                absDifferenceDeg = null,
                toleranceDeg = toleranceDeg,
                state = GuidanceState.SENSOR_UNAVAILABLE,
                withinTolerance = false,
                message = "Sensores indisponíveis. Não é possível orientar o apontamento.",
                spokenMessage = "Sensores indisponíveis. Não é possível orientar o apontamento."
            )
        }

        val current = AngleMath.normalize360(currentAzimuthDeg)
        val diff = AngleMath.signedDifference(target, current)
        val absDiff = abs(diff)
        val sensorTrustworthy = stability == SensorStability.STABLE &&
            accuracy != AccuracyLevel.UNRELIABLE && accuracy != AccuracyLevel.LOW

        if (sensorTrustworthy) {
            if (absDiff <= toleranceDeg) {
                val spoken = "Direção alinhada. ${AzimuthSpeech.spokenAzimuth(current, directionSystem, safeDecimals)}"
                return GuidanceResult(
                    desiredAzimuthDeg = target,
                    currentAzimuthDeg = current,
                    signedDifferenceDeg = diff,
                    absDifferenceDeg = absDiff,
                    toleranceDeg = toleranceDeg,
                    state = GuidanceState.ALIGNED,
                    withinTolerance = true,
                    message = "Direção alinhada.",
                    spokenMessage = spoken
                )
            }
            val turnText = AzimuthSpeech.turnInstructionText(diff, safeDecimals)
            val turnSpoken = AzimuthSpeech.spokenTurnInstruction(diff, safeDecimals)
            val state = if (diff > 0) GuidanceState.TURN_CLOCKWISE else GuidanceState.TURN_COUNTERCLOCKWISE
            return GuidanceResult(
                desiredAzimuthDeg = target,
                currentAzimuthDeg = current,
                signedDifferenceDeg = diff,
                absDifferenceDeg = absDiff,
                toleranceDeg = toleranceDeg,
                state = state,
                withinTolerance = false,
                message = turnText,
                spokenMessage = turnSpoken
            )
        }

        // Sensores não confiáveis: nunca declarar alinhamento.
        val reason = when {
            accuracy == AccuracyLevel.UNRELIABLE || accuracy == AccuracyLevel.LOW ->
                "Calibração insuficiente. Calibre a bússola e mantenha o aparelho firme."
            else -> "Leitura instável. Mantenha o aparelho firme."
        }
        val message = if (absDiff <= toleranceDeg) {
            "$reason Não é possível confirmar o alinhamento."
        } else {
            "$reason ${AzimuthSpeech.turnInstructionText(diff, safeDecimals)}"
        }
        return GuidanceResult(
            desiredAzimuthDeg = target,
            currentAzimuthDeg = current,
            signedDifferenceDeg = diff,
            absDifferenceDeg = absDiff,
            toleranceDeg = toleranceDeg,
            state = GuidanceState.SENSOR_UNSTABLE,
            withinTolerance = false,
            message = message,
            spokenMessage = message
        )
    }
}

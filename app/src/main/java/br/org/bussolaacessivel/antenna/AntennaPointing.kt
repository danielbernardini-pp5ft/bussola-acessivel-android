package br.org.bussolaacessivel.antenna

import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.core.PortugueseNumbers
import kotlin.math.abs

/** Estado da orientação de inclinação. */
enum class TiltState { UNKNOWN, ALIGNED, RAISE, LOWER }

/** Resultado da comparação de inclinação. */
data class TiltGuidance(
    val currentTiltDeg: Double?,
    val desiredTiltDeg: Double,
    val differenceDeg: Double?,
    val toleranceDeg: Double,
    val state: TiltState,
    val message: String
)

/**
 * Cálculos de apontamento de antenas.
 *
 * Modelo físico adotado (documentado em docs/ANTENNAS.md):
 * - A "marca de referência" da antena é o eixo físico usado para encostar a
 *   borda superior do telefone (por exemplo, o cano/boom).
 * - `frontOffsetDeg` é o giro, no sentido horário, da FRENTE da antena
 *   (direção de máxima irradiação) em relação a essa marca.
 *   Ex.: Yagi com a marca apontando para o refletor: frente = marca + 180°.
 * - Portanto: azimuteDaFrente = azimuteDoTelefone + frontOffsetDeg
 *   e o telefone deve indicar: azimuteDesejado - frontOffsetDeg.
 */
object AntennaPointing {

    const val MIN_FRONT_OFFSET = 0.0
    const val MAX_FRONT_OFFSET = 359.9
    const val MIN_TILT = -90.0
    const val MAX_TILT = 90.0

    /** Normaliza o deslocamento da frente para [0, 360). */
    fun normalizeFrontOffset(offsetDeg: Double): Double =
        if (!offsetDeg.isFinite()) 0.0 else AngleMath.normalize360(offsetDeg)

    /** Azimute que o telefone deve indicar para que a frente aponte para o alvo. */
    fun requiredPhoneAzimuth(desiredFrontAzimuthDeg: Double, frontOffsetDeg: Double): Double =
        AngleMath.normalize360(desiredFrontAzimuthDeg - normalizeFrontOffset(frontOffsetDeg))

    /** Azimute da frente da antena a partir do azimute indicado pelo telefone. */
    fun frontAzimuthFromPhone(phoneAzimuthDeg: Double, frontOffsetDeg: Double): Double =
        AngleMath.normalize360(phoneAzimuthDeg + normalizeFrontOffset(frontOffsetDeg))

    /** Diferença assinada entre o alvo e a frente atual (positivo = girar no sentido horário). */
    fun frontDifference(desiredFrontAzimuthDeg: Double, phoneAzimuthDeg: Double, frontOffsetDeg: Double): Double =
        AngleMath.signedDifference(desiredFrontAzimuthDeg, frontAzimuthFromPhone(phoneAzimuthDeg, frontOffsetDeg))

    /**
     * Compara a inclinação atual do telefone (borda superior em relação ao horizonte)
     * com a inclinação desejada. Não confundir com elevação geográfica de satélites.
     */
    fun evaluateTilt(
        desiredTiltDeg: Double,
        currentTiltDeg: Double?,
        toleranceDeg: Double
    ): TiltGuidance {
        require(desiredTiltDeg.isFinite()) { "Inclinação desejada inválida" }
        val desired = desiredTiltDeg.coerceIn(MIN_TILT, MAX_TILT)
        val tol = if (toleranceDeg.isFinite() && toleranceDeg > 0.0) toleranceDeg else 3.0
        if (currentTiltDeg == null || !currentTiltDeg.isFinite()) {
            return TiltGuidance(
                currentTiltDeg = null,
                desiredTiltDeg = desired,
                differenceDeg = null,
                toleranceDeg = tol,
                state = TiltState.UNKNOWN,
                message = "Inclinação indisponível: sensores sem leitura."
            )
        }
        val current = currentTiltDeg.coerceIn(MIN_TILT, MAX_TILT)
        val diff = desired - current
        val absDiff = abs(diff)
        return if (absDiff <= tol) {
            TiltGuidance(
                currentTiltDeg = current,
                desiredTiltDeg = desired,
                differenceDeg = diff,
                toleranceDeg = tol,
                state = TiltState.ALIGNED,
                message = "Inclinação alinhada."
            )
        } else {
            val degrees = PortugueseNumbers.degreeText(diff, 0)
            val message = if (diff > 0) {
                "Aumente a inclinação em $degrees."
            } else {
                "Diminua a inclinação em $degrees."
            }
            TiltGuidance(
                currentTiltDeg = current,
                desiredTiltDeg = desired,
                differenceDeg = diff,
                toleranceDeg = tol,
                state = if (diff > 0) TiltState.RAISE else TiltState.LOWER,
                message = message
            )
        }
    }

    /** Orientações de identificação da frente usadas no formulário de cadastro. */
    fun describeFrontOffset(offsetDeg: Double): String {
        val offset = normalizeFrontOffset(offsetDeg)
        return when {
            abs(offset) < 0.05 -> "Frente na mesma direção da marca de referência (0°)"
            abs(offset - 180.0) < 0.05 -> "Frente oposta à marca de referência (180°)"
            abs(offset - 90.0) < 0.05 -> "Frente 90° no sentido horário em relação à marca"
            abs(offset - 270.0) < 0.05 -> "Frente 90° no sentido anti-horário em relação à marca"
            else -> "Frente ${AngleMath.formatAzimuth(offset, 0)} no sentido horário em relação à marca"
        }
    }
}

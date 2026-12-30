package br.org.bussolaacessivel.core

import kotlin.math.abs

/**
 * Operações angulares usadas em todas as telas e módulos.
 * Convenção: azimute em graus, 0 = Norte, aumentando no sentido horário (90 = Leste).
 */
object AngleMath {

    /** Normaliza qualquer ângulo para o intervalo [0, 360). */
    fun normalize360(degrees: Double): Double {
        if (!degrees.isFinite()) return 0.0
        var d = degrees % 360.0
        if (d < 0.0) d += 360.0
        if (d >= 360.0) d = 0.0
        return if (d == -0.0) 0.0 else d
    }

    /** Normaliza para o intervalo [-180, 180). */
    fun normalize180(degrees: Double): Double {
        if (!degrees.isFinite()) return 0.0
        val d = normalize360(degrees + 180.0) - 180.0
        return if (d == -0.0) 0.0 else d
    }

    /**
     * Diferença assinada alvo - atual, no intervalo (-180, 180].
     * Valor positivo significa girar no sentido horário (para a direita).
     */
    fun signedDifference(targetDeg: Double, currentDeg: Double): Double {
        if (!targetDeg.isFinite() || !currentDeg.isFinite()) return 0.0
        var d = normalize360(targetDeg - currentDeg)
        if (d > 180.0) d -= 360.0
        return if (d == -0.0) 0.0 else d
    }

    /** Menor distância angular entre dois azimutes, em [0, 180]. */
    fun angularDistance(a: Double, b: Double): Double = abs(signedDifference(a, b))

    /** Arredonda para o número de casas decimais indicado. */
    fun roundTo(value: Double, decimals: Int): Double {
        if (!value.isFinite()) return 0.0
        var factor = 1.0
        repeat(decimals.coerceIn(0, 6)) { factor *= 10.0 }
        return kotlin.math.round(value * factor) / factor
    }

    /** Formata um azimute normalizado para exibição (ex.: "45,3°"). */
    fun formatAzimuth(degrees: Double, decimals: Int): String {
        val normalized = normalize360(degrees)
        val safeDecimals = decimals.coerceIn(0, 2)
        var rounded = roundTo(normalized, safeDecimals)
        if (rounded >= 360.0) rounded = 0.0
        val grouped = if (safeDecimals == 0) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.ROOT, "%.${safeDecimals}f", rounded).replace('.', ',')
        }
        return "$grouped°"
    }

    /** Formata um ângulo simples (sem normalizar), ex.: diferença ou inclinação. */
    fun formatAngle(degrees: Double, decimals: Int): String {
        if (!degrees.isFinite()) return "—"
        val safeDecimals = decimals.coerceIn(0, 2)
        val rounded = roundTo(degrees, safeDecimals)
        val grouped = if (safeDecimals == 0) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.ROOT, "%.${safeDecimals}f", rounded).replace('.', ',')
        }
        return "$grouped°"
    }
}

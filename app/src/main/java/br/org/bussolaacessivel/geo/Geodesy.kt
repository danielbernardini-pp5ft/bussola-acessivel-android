package br.org.bussolaacessivel.geo

import br.org.bussolaacessivel.core.AngleMath
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Cálculos geodésicos no elipsoide WGS84.
 * Azimute inicial: direção no ponto de origem apontando para o destino.
 * Azimute inverso: direção no destino apontando de volta para a origem
 * (azimute inicial + 180°, normalizado).
 */
object Geodesy {

    const val WGS84_A = 6378137.0
    const val WGS84_F = 1.0 / 298.257223563

    data class GeodesicResult(
        val distanceKm: Double,
        val initialAzimuthDeg: Double,
        val finalAzimuthDeg: Double,
        val inverseAzimuthDeg: Double
    )

    /**
     * Solução inversa de Vincenty (precisão milimétrica para pontos não antipodais).
     * Usa fallback esférico (haversine) se não houver convergência.
     * Retorna null para coordenadas inválidas.
     */
    fun inverse(from: GeoPoint, to: GeoPoint): GeodesicResult? {
        if (!from.isValid || !to.isValid) return null
        val a = WGS84_A
        val f = WGS84_F
        val b = a * (1.0 - f)

        val phi1 = Math.toRadians(from.latitude)
        val phi2 = Math.toRadians(to.latitude)
        val l = Math.toRadians(to.longitude - from.longitude)

        val u1 = atan((1.0 - f) * tan(phi1))
        val u2 = atan((1.0 - f) * tan(phi2))
        val sinU1 = sin(u1); val cosU1 = cos(u1)
        val sinU2 = sin(u2); val cosU2 = cos(u2)

        var lambda = l
        var sinLambda = 0.0
        var cosLambda = 0.0
        var sinSigma = 0.0
        var cosSigma = 0.0
        var sigma = 0.0
        var sinAlpha = 0.0
        var cosSqAlpha = 0.0
        var cos2SigmaM = 0.0
        var converged = false

        for (iteration in 0 until 200) {
            sinLambda = sin(lambda)
            cosLambda = cos(lambda)
            val t1 = cosU2 * sinLambda
            val t2 = cosU1 * sinU2 - sinU1 * cosU2 * cosLambda
            sinSigma = sqrt(t1 * t1 + t2 * t2)
            if (sinSigma == 0.0) {
                // Pontos coincidentes.
                return GeodesicResult(0.0, 0.0, 0.0, 180.0)
            }
            cosSigma = sinU1 * sinU2 + cosU1 * cosU2 * cosLambda
            sigma = atan2(sinSigma, cosSigma)
            sinAlpha = cosU1 * cosU2 * sinLambda / sinSigma
            cosSqAlpha = 1.0 - sinAlpha * sinAlpha
            cos2SigmaM = if (cosSqAlpha != 0.0) cosSigma - 2.0 * sinU1 * sinU2 / cosSqAlpha else 0.0
            val c = f / 16.0 * cosSqAlpha * (4.0 + f * (4.0 - 3.0 * cosSqAlpha))
            val previous = lambda
            lambda = l + (1.0 - c) * f * sinAlpha * (
                sigma + c * sinSigma * (
                    cos2SigmaM + c * cosSigma * (-1.0 + 2.0 * cos2SigmaM * cos2SigmaM)
                    )
                )
            if (abs(lambda - previous) < 1e-12) {
                converged = true
                break
            }
        }

        if (!converged) return inverseSpherical(from, to)

        val uSq = cosSqAlpha * (a * a - b * b) / (b * b)
        val bigA = 1.0 + uSq / 16384.0 * (4096.0 + uSq * (-768.0 + uSq * (320.0 - 175.0 * uSq)))
        val bigB = uSq / 1024.0 * (256.0 + uSq * (-128.0 + uSq * (74.0 - 47.0 * uSq)))
        val deltaSigma = bigB * sinSigma * (
            cos2SigmaM + bigB / 4.0 * (
                cosSigma * (-1.0 + 2.0 * cos2SigmaM * cos2SigmaM) -
                    bigB / 6.0 * cos2SigmaM * (-3.0 + 4.0 * sinSigma * sinSigma) *
                    (-3.0 + 4.0 * cos2SigmaM * cos2SigmaM)
                )
            )
        val distance = b * bigA * (sigma - deltaSigma)

        val az1 = atan2(cosU2 * sinLambda, cosU1 * sinU2 - sinU1 * cosU2 * cosLambda)
        val az2 = atan2(cosU1 * sinLambda, -sinU1 * cosU2 + cosU1 * sinU2 * cosLambda)

        val initial = AngleMath.normalize360(Math.toDegrees(az1))
        val final = AngleMath.normalize360(Math.toDegrees(az2))
        return GeodesicResult(
            distanceKm = distance / 1000.0,
            initialAzimuthDeg = initial,
            finalAzimuthDeg = final,
            inverseAzimuthDeg = AngleMath.normalize360(initial + 180.0)
        )
    }

    /** Distância geodésica em quilômetros, ou null para coordenadas inválidas. */
    fun distanceKm(from: GeoPoint, to: GeoPoint): Double? = inverse(from, to)?.distanceKm

    /** Fallback esférico (terra média) para casos quase antipodais. */
    private fun inverseSpherical(from: GeoPoint, to: GeoPoint): GeodesicResult {
        val r = 6371008.8
        val phi1 = Math.toRadians(from.latitude)
        val phi2 = Math.toRadians(to.latitude)
        val dPhi = phi2 - phi1
        val dLambda = Math.toRadians(to.longitude - from.longitude)
        val h = sin(dPhi / 2).pow(2) + cos(phi1) * cos(phi2) * sin(dLambda / 2).pow(2)
        val distance = 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val initial = AngleMath.normalize360(Math.toDegrees(atan2(y, x)))
        return GeodesicResult(
            distanceKm = distance / 1000.0,
            initialAzimuthDeg = initial,
            finalAzimuthDeg = initial,
            inverseAzimuthDeg = AngleMath.normalize360(initial + 180.0)
        )
    }
}

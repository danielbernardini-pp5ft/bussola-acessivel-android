package br.org.bussolaacessivel.geo

import android.hardware.GeomagneticField

/**
 * Declinação magnética calculada com android.hardware.GeomagneticField
 * (modelo WMM do Android), usando latitude, longitude, altitude e data.
 * Positiva para Leste, negativa para Oeste.
 */
class AndroidDeclinationSource : DeclinationSource {
    @Suppress("DEPRECATION")
    override fun declinationDegrees(
        latitude: Double,
        longitude: Double,
        altitudeM: Double,
        epochMillis: Long
    ): Double? {
        if (!latitude.isFinite() || !longitude.isFinite() || !altitudeM.isFinite()) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return try {
            val field = GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                altitudeM.coerceIn(-500.0, 20000.0).toFloat(),
                epochMillis
            )
            val declination = field.declination.toDouble()
            if (declination.isFinite() && declination in -90.0..90.0) declination else null
        } catch (e: Exception) {
            null
        }
    }
}

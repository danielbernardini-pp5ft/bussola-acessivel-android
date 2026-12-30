package br.org.bussolaacessivel.satellites

import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.GeoPoint
import kotlin.math.abs

/** Passagem visível de um satélite (AOS = início, LOS = fim). */
data class SatellitePass(
    val aosTimeMillis: Long,
    val losTimeMillis: Long,
    val maxElevationTimeMillis: Long,
    val aosAzimuthDeg: Double,
    val maxElevationAzimuthDeg: Double,
    val losAzimuthDeg: Double,
    val maxElevationDeg: Double,
    val durationSeconds: Int,
    val movementClockwise: Boolean,
    val movementDescription: String
)

/**
 * Predição de passagens por amostragem da elevação e refinamento por bisseção.
 * Considera passagens que começam e terminam dentro da janela analisada.
 */
object PassPredictor {

    fun predict(
        model: Sgp4Model,
        observer: GeoPoint,
        startTimeMillis: Long,
        windowHours: Int = 24,
        minElevationDeg: Double = 0.0,
        stepSeconds: Int = 30
    ): List<SatellitePass> {
        if (!observer.isValid || windowHours <= 0 || stepSeconds <= 0) return emptyList()
        val passes = mutableListOf<SatellitePass>()
        val endTime = startTimeMillis + windowHours * 3_600_000L
        val stepMs = stepSeconds * 1000L

        fun elevationAt(time: Long): Double? {
            val pos = model.propagateAtMillis(time) ?: return null
            return LookAnglesCalculator.compute(pos, observer, time)?.elevationDeg
        }

        fun elevationAbove(time: Long): Boolean = (elevationAt(time) ?: Double.NaN).let { it.isFinite() && it > minElevationDeg }

        var prevTime = startTimeMillis
        var prevAbove = elevationAbove(prevTime)

        var inPass = false
        var aosTime = 0L
        var aosAz = 0.0
        var maxEl = -90.0
        var maxTime = 0L
        var maxAz = 0.0
        var time = prevTime + stepMs

        while (time <= endTime) {
            val curAbove = elevationAbove(time)
            if (!inPass && curAbove && !prevAbove) {
                // Início de passagem entre prevTime e time
                val t = refineCrossing(prevTime, time, minElevationDeg) { elevationAt(it) }
                val pos = model.propagateAtMillis(t)
                val look = pos?.let { LookAnglesCalculator.compute(it, observer, t) }
                inPass = true
                aosTime = t
                aosAz = look?.azimuthDeg ?: 0.0
                maxEl = look?.elevationDeg ?: -90.0
                maxTime = t
                maxAz = aosAz
            } else if (inPass && curAbove) {
                val el = elevationAt(time)
                if (el != null && el > maxEl) {
                    val pos = model.propagateAtMillis(time)
                    val look = pos?.let { LookAnglesCalculator.compute(it, observer, time) }
                    maxEl = el
                    maxTime = time
                    maxAz = look?.azimuthDeg ?: maxAz
                }
            } else if (inPass && !curAbove) {
                // Fim de passagem entre prevTime e time
                val t = refineCrossing(prevTime, time, minElevationDeg) { elevationAt(it) }
                val pos = model.propagateAtMillis(t)
                val losLook = pos?.let { LookAnglesCalculator.compute(it, observer, t) }
                val losAz = losLook?.azimuthDeg ?: 0.0
                val losEl = losLook?.elevationDeg ?: 0.0
                if (losEl > maxEl) {
                    maxEl = losEl
                    maxTime = t
                    maxAz = losAz
                }
                passes.add(buildPass(aosTime, t, maxTime, aosAz, maxAz, losAz, maxEl))
                inPass = false
            }
            prevTime = time
            prevAbove = curAbove
            time += stepMs
        }
        return passes
    }

    private fun buildPass(
        aosTime: Long,
        losTime: Long,
        maxTime: Long,
        aosAz: Double,
        maxAz: Double,
        losAz: Double,
        maxEl: Double
    ): SatellitePass {
        val signed = AngleMath.signedDifference(losAz, aosAz)
        val clockwise = signed >= 0.0
        val from = AngleMath.formatAzimuth(aosAz, 0)
        val to = AngleMath.formatAzimuth(losAz, 0)
        val sense = if (clockwise) "sentido horário" else "sentido anti-horário"
        return SatellitePass(
            aosTimeMillis = aosTime,
            losTimeMillis = losTime,
            maxElevationTimeMillis = maxTime,
            aosAzimuthDeg = aosAz,
            maxElevationAzimuthDeg = maxAz,
            losAzimuthDeg = losAz,
            maxElevationDeg = maxEl,
            durationSeconds = ((losTime - aosTime) / 1000L).toInt(),
            movementClockwise = clockwise,
            movementDescription = "De $from para $to, no $sense."
        )
    }

    /** Refina por bisseção o instante em que a elevação cruza a elevação mínima. */
    private fun refineCrossing(loIn: Long, hiIn: Long, minElevationDeg: Double, elevationAt: (Long) -> Double?): Long {
        var lo = loIn
        var hi = hiIn
        var loAbove = (elevationAt(lo) ?: Double.NaN).let { it.isFinite() && it > minElevationDeg }
        repeat(12) {
            if (hi - lo <= 1000L) return lo
            val mid = lo + (hi - lo) / 2
            val el = elevationAt(mid) ?: return lo
            val above = el > minElevationDeg
            if (above == loAbove) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return lo
    }

    /** Formatação auxiliar para duração. */
    fun formatDuration(seconds: Int): String {
        val abs = abs(seconds)
        val min = abs / 60
        val sec = abs % 60
        return if (min > 0) "$min min ${sec.toString().padStart(2, '0')} s" else "$sec s"
    }
}

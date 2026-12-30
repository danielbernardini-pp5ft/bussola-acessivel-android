package br.org.bussolaacessivel.satellites

import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.GeoPoint
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Ângulos de observação (topocêntricos) de um satélite vistas de um ponto da Terra. */
data class LookAngles(
    val azimuthDeg: Double,
    val elevationDeg: Double,
    val rangeKm: Double,
    val rangeRateKmPerSec: Double? = null
) {
    val isAboveHorizon: Boolean get() = elevationDeg > 0.0
}

/**
 * Transformação da posição TEME (ECI) do satélite para coordenadas
 * topocêntricas (azimute, elevação, distância) de um observador na Terra.
 * Usa a fórmula de GMST de Vallado (equivalente à usada pelo SGP4) e o elipsoide WGS84.
 */
object LookAnglesCalculator {

    private const val WGS84_A_KM = 6378.137
    private const val WGS84_F = 1.0 / 298.257223563
    private const val EARTH_ROTATION_RAD_PER_SEC = 7.2921151467e-5

    /** Data juliana a partir de milissegundos UTC (Unix epoch). */
    fun julianDate(timeMillis: Long): Double = timeMillis / 86_400_000.0 + 2440587.5

    /** Tempo sideral de Greenwich em radianos para uma data juliana UTC. */
    fun gmstRad(julianDateUtc: Double): Double {
        val tut1 = (julianDateUtc - 2451545.0) / 36525.0
        var temp = -6.2e-6 * tut1 * tut1 * tut1 + 0.093104 * tut1 * tut1 +
            (876600.0 * 3600 + 8640184.812866) * tut1 + 67310.54841
        temp = temp * (PI / 180.0) / 240.0
        temp %= (2.0 * PI)
        if (temp < 0.0) temp += 2.0 * PI
        return temp
    }

    /** Posição do observador no referencial ECEF (km). */
    fun observerEcef(observer: GeoPoint): DoubleArray {
        val lat = Math.toRadians(observer.latitude)
        val lon = Math.toRadians(observer.longitude)
        val e2 = WGS84_F * (2.0 - WGS84_F)
        val sinLat = sin(lat)
        val cosLat = cos(lat)
        val n = WGS84_A_KM / sqrt(1.0 - e2 * sinLat * sinLat)
        val hKm = observer.altitudeM / 1000.0
        return doubleArrayOf(
            (n + hKm) * cosLat * cos(lon),
            (n + hKm) * cosLat * sin(lon),
            (n * (1.0 - e2) + hKm) * sinLat
        )
    }

    /**
     * Calcula azimute, elevação e distância.
     * @param positionKm posição TEME do satélite (km)
     * @param observer observador geodésico
     * @param timeMillis instante UTC em milissegundos
     * @param velocityKmPerSec velocidade TEME opcional (para taxa de variação da distância)
     */
    fun compute(
        positionKm: Sgp4Model.Vec3,
        observer: GeoPoint,
        timeMillis: Long,
        velocityKmPerSec: Sgp4Model.Vec3? = null
    ): LookAngles? {
        if (!observer.isValid) return null
        if (!positionKm.x.isFinite() || !positionKm.y.isFinite() || !positionKm.z.isFinite()) return null

        val jd = julianDate(timeMillis)
        val gmst = gmstRad(jd)
        val cosG = cos(gmst)
        val sinG = sin(gmst)

        // TEME -> ECEF (rotação em torno do eixo Z pelo GMST)
        val rx = positionKm.x * cosG + positionKm.y * sinG
        val ry = -positionKm.x * sinG + positionKm.y * cosG
        val rz = positionKm.z
        val obs = observerEcef(observer)
        val dx = rx - obs[0]
        val dy = ry - obs[1]
        val dz = rz - obs[2]
        val range = sqrt(dx * dx + dy * dy + dz * dz)
        if (!range.isFinite() || range < 1e-6) return null

        val lat = Math.toRadians(observer.latitude)
        val lon = Math.toRadians(observer.longitude)
        val sinLat = sin(lat)
        val cosLat = cos(lat)
        val sinLon = sin(lon)
        val cosLon = cos(lon)

        val south = sinLat * cosLon * dx + sinLat * sinLon * dy - cosLat * dz
        val east = -sinLon * dx + cosLon * dy
        val zenith = cosLat * cosLon * dx + cosLat * sinLon * dy + sinLat * dz

        val azimuth = AngleMath.normalize360(Math.toDegrees(atan2(east, -south)))
        val elevation = Math.toDegrees(asin((zenith / range).coerceIn(-1.0, 1.0)))

        var rangeRate: Double? = null
        if (velocityKmPerSec != null &&
            velocityKmPerSec.x.isFinite() && velocityKmPerSec.y.isFinite() && velocityKmPerSec.z.isFinite()
        ) {
            // Velocidade em ECEF, descontando a rotação da Terra
            val vx = velocityKmPerSec.x * cosG + velocityKmPerSec.y * sinG + EARTH_ROTATION_RAD_PER_SEC * ry
            val vy = -velocityKmPerSec.x * sinG + velocityKmPerSec.y * cosG - EARTH_ROTATION_RAD_PER_SEC * rx
            val vz = velocityKmPerSec.z
            rangeRate = (dx * vx + dy * vy + dz * vz) / range
        }
        return LookAngles(azimuth, elevation, range, rangeRate)
    }
}

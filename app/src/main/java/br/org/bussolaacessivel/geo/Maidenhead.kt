package br.org.bussolaacessivel.geo

import br.org.bussolaacessivel.core.AngleMath
import kotlin.math.floor

/**
 * Sistema de localizadores Maidenhead (QTH Locator).
 *
 * Precisões suportadas:
 * - 4 caracteres: campo (20° x 10°) + quadrado (2° x 1°) — ex.: GG66
 * - 6 caracteres: + subsquadrado de 24x24 letras a-x (5' x 2,5') — ex.: GG66qk
 * - 8 caracteres: + quadrado estendido de 10x10 dígitos (0,5' x 0,25') — ex.: GG66qk47
 *
 * Forma canônica: campo e quadrado em maiúsculas, subsquadrado em minúsculas,
 * quadrado estendido em dígitos. A conversão locator -> coordenadas retorna o
 * CENTRO da célula representada.
 */
object Maidenhead {

    data class LocatorPosition(
        val latitude: Double,
        val longitude: Double,
        val precision: Int
    )

    private const val FIELD_LON_DIV = 20.0
    private const val FIELD_LAT_DIV = 10.0
    private const val SQUARE_LON_DIV = 2.0
    private const val SQUARE_LAT_DIV = 1.0
    private const val SUB_LON_DIV = SQUARE_LON_DIV / 24.0
    private const val SUB_LAT_DIV = SQUARE_LAT_DIV / 24.0
    private const val EXT_LON_DIV = SUB_LON_DIV / 10.0
    private const val EXT_LAT_DIV = SUB_LAT_DIV / 10.0

    /**
     * Converte latitude/longitude em locator com 4, 6 ou 8 caracteres.
     * Retorna null para coordenadas inválidas.
     */
    fun fromLatLon(latitude: Double, longitude: Double, precision: Int = 6): String? {
        if (precision != 4 && precision != 6 && precision != 8) return null
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) return null

        val lat = latitude.coerceAtMost(90.0 - 1e-9)
        val lon = AngleMath.normalize180(longitude + 1e-12).coerceIn(-180.0, 180.0 - 1e-9)

        val lonAdj = lon + 180.0
        val latAdj = lat + 90.0

        val fieldLon = floor(lonAdj / FIELD_LON_DIV).toInt().coerceIn(0, 17)
        val fieldLat = floor(latAdj / FIELD_LAT_DIV).toInt().coerceIn(0, 17)
        var remLon = lonAdj - fieldLon * FIELD_LON_DIV
        var remLat = latAdj - fieldLat * FIELD_LAT_DIV

        val squareLon = floor(remLon / SQUARE_LON_DIV).toInt().coerceIn(0, 9)
        val squareLat = floor(remLat / SQUARE_LAT_DIV).toInt().coerceIn(0, 9)
        remLon -= squareLon * SQUARE_LON_DIV
        remLat -= squareLat * SQUARE_LAT_DIV

        val sb = StringBuilder()
        sb.append(('A' + fieldLon))
        sb.append(('A' + fieldLat))
        sb.append(('0' + squareLon))
        sb.append(('0' + squareLat))

        if (precision >= 6) {
            val subLon = floor(remLon / SUB_LON_DIV).toInt().coerceIn(0, 23)
            val subLat = floor(remLat / SUB_LAT_DIV).toInt().coerceIn(0, 23)
            remLon -= subLon * SUB_LON_DIV
            remLat -= subLat * SUB_LAT_DIV
            sb.append(('a' + subLon))
            sb.append(('a' + subLat))

            if (precision >= 8) {
                val extLon = floor(remLon / EXT_LON_DIV + 1e-9).toInt().coerceIn(0, 9)
                val extLat = floor(remLat / EXT_LAT_DIV + 1e-9).toInt().coerceIn(0, 9)
                sb.append(('0' + extLon))
                sb.append(('0' + extLat))
            }
        }
        return sb.toString()
    }

    /** Valida o formato (sem espaços extras) e retorna a forma canônica, ou null. */
    fun normalize(locator: String): String? {
        val raw = locator.trim()
        if (raw.length != 4 && raw.length != 6 && raw.length != 8) return null
        val u = raw.uppercase()

        val fieldLon = u[0] - 'A'
        val fieldLat = u[1] - 'A'
        if (fieldLon !in 0..17 || fieldLat !in 0..17) return null
        if (u[2] !in '0'..'9' || u[3] !in '0'..'9') return null

        var result = "${u[0]}${u[1]}${u[2]}${u[3]}"
        if (raw.length >= 6) {
            val subLon = u[4] - 'A'
            val subLat = u[5] - 'A'
            if (subLon !in 0..23 || subLat !in 0..23) return null
            result += "${u[4].lowercaseChar()}${u[5].lowercaseChar()}"
            if (raw.length >= 8) {
                if (u[6] !in '0'..'9' || u[7] !in '0'..'9') return null
                result += "${u[6]}${u[7]}"
            }
        }
        return result
    }

    fun isValid(locator: String): Boolean = normalize(locator) != null

    /** Retorna o centro da célula do locator. */
    fun toPosition(locator: String): LocatorPosition? {
        val canonical = normalize(locator) ?: return null
        val lonField = canonical[0] - 'A'
        val latField = canonical[1] - 'A'
        val lonSquare = canonical[2] - '0'
        val latSquare = canonical[3] - '0'

        var lon = -180.0 + lonField * FIELD_LON_DIV + lonSquare * SQUARE_LON_DIV
        var lat = -90.0 + latField * FIELD_LAT_DIV + latSquare * SQUARE_LAT_DIV
        var lonSize = SQUARE_LON_DIV
        var latSize = SQUARE_LAT_DIV

        if (canonical.length >= 6) {
            val subLon = canonical[4] - 'a'
            val subLat = canonical[5] - 'a'
            lon += subLon * SUB_LON_DIV
            lat += subLat * SUB_LAT_DIV
            lonSize = SUB_LON_DIV
            latSize = SUB_LAT_DIV
            if (canonical.length >= 8) {
                val extLon = canonical[6] - '0'
                val extLat = canonical[7] - '0'
                lon += extLon * EXT_LON_DIV
                lat += extLat * EXT_LAT_DIV
                lonSize = EXT_LON_DIV
                latSize = EXT_LAT_DIV
            }
        }
        return LocatorPosition(
            latitude = lat + latSize / 2.0,
            longitude = lon + lonSize / 2.0,
            precision = canonical.length
        )
    }

    /** Converte o locator diretamente em GeoPoint (centro da célula). */
    fun toGeoPoint(locator: String, altitudeM: Double = 0.0): GeoPoint? {
        val pos = toPosition(locator) ?: return null
        return GeoPoint(pos.latitude, pos.longitude, altitudeM)
    }
}

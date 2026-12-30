package br.org.bussolaacessivel.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.geo.Maidenhead

/** Estação de radioamador cadastrada pelo usuário (armazenamento local, offline). */
@Entity(tableName = "stations")
data class StationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callsign: String,
    val name: String = "",
    val locator: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeM: Double = 0.0,
    val notes: String = ""
) {
    /** Coordenadas efetivas: latitude/longitude informadas ou centro do locator. */
    fun geoPoint(): GeoPoint? {
        if (latitude != null && longitude != null) {
            val p = GeoPoint(latitude, longitude, altitudeM)
            if (p.isValid) return p
        }
        if (locator.isNotBlank()) {
            return Maidenhead.toGeoPoint(locator, altitudeM)
        }
        return null
    }

    /** Locator efetivo: o informado ou derivado das coordenadas. */
    fun effectiveLocator(precision: Int = 6): String =
        locator.ifBlank {
            val p = geoPoint() ?: return ""
            Maidenhead.fromLatLon(p.latitude, p.longitude, precision) ?: ""
        }
}

/** Antena cadastrada. frontOffsetDeg = frente (máxima irradiação) em relação à marca de referência. */
@Entity(tableName = "antennas")
data class AntennaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "Yagi",
    val customType: String = "",
    val band: String = "",
    val frequencyMhz: Double? = null,
    val gainDbi: Double? = null,
    val polarization: String = "",
    val heightM: Double? = null,
    val referenceAzimuthDeg: Double? = null,
    val frontOffsetDeg: Double = 0.0,
    val desiredElevationDeg: Double? = null,
    val notes: String = ""
) {
    val displayType: String get() = if (type == "Outras" && customType.isNotBlank()) customType else type
}

/** Repetidora cadastrada. offsetMhz = saída - entrada (calculado automaticamente). */
@Entity(tableName = "repeaters")
data class RepeaterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callsign: String,
    val inputFrequencyMhz: Double? = null,
    val outputFrequencyMhz: Double? = null,
    val offsetMhz: Double? = null,
    val ctcssToneHz: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locator: String = "",
    val altitudeM: Double = 0.0,
    val notes: String = ""
) {
    fun geoPoint(): GeoPoint? {
        if (latitude != null && longitude != null) {
            val p = GeoPoint(latitude, longitude, altitudeM)
            if (p.isValid) return p
        }
        if (locator.isNotBlank()) return Maidenhead.toGeoPoint(locator, altitudeM)
        return null
    }

    fun effectiveLocator(precision: Int = 6): String =
        locator.ifBlank {
            val p = geoPoint() ?: return ""
            Maidenhead.fromLatLon(p.latitude, p.longitude, precision) ?: ""
        }
}

/** TLE de satélite em cache local (CelesTrak ou entrada manual). */
@Entity(tableName = "satellites")
data class SatelliteEntity(
    @PrimaryKey val noradId: Int,
    val name: String,
    val line1: String,
    val line2: String,
    val epochMillis: Long,
    val fetchedAtMillis: Long,
    val source: String
) {
    fun toTle(): br.org.bussolaacessivel.satellites.Tle =
        br.org.bussolaacessivel.satellites.Tle(name, noradId, line1, line2)

    fun ageDays(nowMillis: Long): Double = (nowMillis - epochMillis) / 86_400_000.0
}

package br.org.bussolaacessivel.geo

/** Ponto geodésico em graus decimais (WGS84). */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double = 0.0
) {
    val isValid: Boolean
        get() = latitude.isFinite() && longitude.isFinite() && altitudeM.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0 && altitudeM in -500.0..10000.0

    companion object {
        /**
         * Interpreta coordenadas digitadas pelo usuário. Aceita vírgula ou ponto
         * como separador decimal. Retorna null se algo for inválido.
         */
        fun parse(latitudeText: String, longitudeText: String, altitudeText: String = ""): GeoPoint? {
            val lat = parseNumber(latitudeText) ?: return null
            val lon = parseNumber(longitudeText) ?: return null
            val alt = if (altitudeText.isBlank()) 0.0 else (parseNumber(altitudeText) ?: return null)
            val point = GeoPoint(lat, lon, alt)
            return if (point.isValid) point else null
        }

        fun parseNumber(text: String): Double? =
            text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}

package br.org.bussolaacessivel.storage

import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.geo.GeoPoint

enum class ThemeMode(val label: String) { SYSTEM("Seguir o sistema"), LIGHT("Claro"), DARK("Escuro") }

enum class FontScaleLevel(val factor: Float, val label: String) {
    SMALL(0.85f, "Pequeno"),
    MEDIUM(1.0f, "Médio"),
    LARGE(1.2f, "Grande"),
    EXTRA_LARGE(1.45f, "Muito grande")
}

enum class SpacingLevel(val factor: Float, val label: String) {
    COMPACT(0.75f, "Compacto"),
    NORMAL(1.0f, "Normal"),
    WIDE(1.4f, "Amplo")
}

enum class ReaderUpdateMode(val seconds: Int, val label: String) {
    MANUAL(0, "Somente ao consultar"),
    FIVE_SECONDS(5, "A cada 5 segundos"),
    FIFTEEN_SECONDS(15, "A cada 15 segundos"),
    THIRTY_SECONDS(30, "A cada 30 segundos"),
    SIXTY_SECONDS(60, "A cada 60 segundos")
}

/** Cores de destaque predefinidas (todas com contraste verificado contra texto preto ou branco). */
enum class AccentPreset(val label: String, val hex: String) {
    BLUE("Azul", "#0B4F8A"),
    GREEN("Verde", "#1B5E20"),
    ORANGE("Laranja", "#9A4A00"),
    PURPLE("Roxo", "#4A2A7A"),
    TEAL("Verde-azulado", "#005A5A"),
    DEFAULT("Padrão do tema", "")
}

/** Configurações persistentes do aplicativo. */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val highContrast: Boolean = false,
    val accentColorHex: String? = null,
    val fontScale: FontScaleLevel = FontScaleLevel.MEDIUM,
    val spacing: SpacingLevel = SpacingLevel.NORMAL,
    val simplifiedUi: Boolean = false,
    val largeIndicators: Boolean = false,
    val directionSystem: DirectionSystem = DirectionSystem.SIXTEEN,
    val azimuthDecimals: Int = 0,
    val readerUpdate: ReaderUpdateMode = ReaderUpdateMode.MANUAL,
    val hapticCardinal: Boolean = true,
    val hapticAligned: Boolean = true,
    val hapticTarget: Boolean = false,
    val hapticSensorAlert: Boolean = true,
    val azimuthReference: AzimuthReference = AzimuthReference.MAGNETIC,
    val observerLatitude: Double? = null,
    val observerLongitude: Double? = null,
    val observerAltitudeM: Double = 0.0,
    val activeStationId: Long? = null,
    val pointingToleranceDeg: Double = 5.0,
    val updateAutoCheck: Boolean = true,
    val updateIntervalHours: Int = 24,
    val ignoredVersion: String? = null,
    val lastUpdateCheckMillis: Long? = null,
    val lastKnownLatestVersion: String? = null,
    val lastKnownReleaseUrl: String? = null,
    val lastKnownReleaseNotes: String? = null,
    val openPropagationBaseUrl: String = ""
) {
    val hasObserverLocation: Boolean get() = observerLatitude != null && observerLongitude != null

    fun observerGeoPoint(): GeoPoint? {
        val lat = observerLatitude ?: return null
        val lon = observerLongitude ?: return null
        val point = GeoPoint(lat, lon, observerAltitudeM)
        return if (point.isValid) point else null
    }
}

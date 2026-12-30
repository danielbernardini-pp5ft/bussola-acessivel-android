package br.org.bussolaacessivel.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.geo.AzimuthReference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "bussola_settings")

/** Repositório de configurações persistidas em DataStore (arquivo local, sem rede). */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val ACCENT_COLOR = stringPreferencesKey("accent_color_hex")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val SPACING = stringPreferencesKey("spacing")
        val SIMPLIFIED_UI = booleanPreferencesKey("simplified_ui")
        val LARGE_INDICATORS = booleanPreferencesKey("large_indicators")
        val DIRECTION_SYSTEM = stringPreferencesKey("direction_system")
        val AZIMUTH_DECIMALS = intPreferencesKey("azimuth_decimals")
        val READER_UPDATE = stringPreferencesKey("reader_update")
        val HAPTIC_CARDINAL = booleanPreferencesKey("haptic_cardinal")
        val HAPTIC_ALIGNED = booleanPreferencesKey("haptic_aligned")
        val HAPTIC_TARGET = booleanPreferencesKey("haptic_target")
        val HAPTIC_SENSOR_ALERT = booleanPreferencesKey("haptic_sensor_alert")
        val AZIMUTH_REFERENCE = stringPreferencesKey("azimuth_reference")
        val OBSERVER_LAT = doublePreferencesKey("observer_lat")
        val OBSERVER_LON = doublePreferencesKey("observer_lon")
        val OBSERVER_ALT = doublePreferencesKey("observer_alt")
        val ACTIVE_STATION_ID = longPreferencesKey("active_station_id")
        val POINTING_TOLERANCE = doublePreferencesKey("pointing_tolerance")
        val UPDATE_AUTO_CHECK = booleanPreferencesKey("update_auto_check")
        val UPDATE_INTERVAL_HOURS = intPreferencesKey("update_interval_hours")
        val IGNORED_VERSION = stringPreferencesKey("ignored_version")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val LAST_LATEST_VERSION = stringPreferencesKey("last_latest_version")
        val LAST_RELEASE_URL = stringPreferencesKey("last_release_url")
        val LAST_RELEASE_NOTES = stringPreferencesKey("last_release_notes")
        val OPEN_PROPAGATION_URL = stringPreferencesKey("open_propagation_url")
    }

    val settings: Flow<AppSettings> = appContext.settingsDataStore.data.map { p -> map(p) }

    suspend fun current(): AppSettings = settings.first()

    private fun map(p: Preferences): AppSettings = AppSettings(
        theme = enumOrDefault(p[Keys.THEME], ThemeMode.SYSTEM),
        highContrast = p[Keys.HIGH_CONTRAST] ?: false,
        accentColorHex = p[Keys.ACCENT_COLOR]?.takeIf { it.isNotBlank() },
        fontScale = enumOrDefault(p[Keys.FONT_SCALE], FontScaleLevel.MEDIUM),
        spacing = enumOrDefault(p[Keys.SPACING], SpacingLevel.NORMAL),
        simplifiedUi = p[Keys.SIMPLIFIED_UI] ?: false,
        largeIndicators = p[Keys.LARGE_INDICATORS] ?: false,
        directionSystem = enumOrDefault(p[Keys.DIRECTION_SYSTEM], DirectionSystem.SIXTEEN),
        azimuthDecimals = (p[Keys.AZIMUTH_DECIMALS] ?: 0).coerceIn(0, 1),
        readerUpdate = enumOrDefault(p[Keys.READER_UPDATE], ReaderUpdateMode.MANUAL),
        hapticCardinal = p[Keys.HAPTIC_CARDINAL] ?: true,
        hapticAligned = p[Keys.HAPTIC_ALIGNED] ?: true,
        hapticTarget = p[Keys.HAPTIC_TARGET] ?: false,
        hapticSensorAlert = p[Keys.HAPTIC_SENSOR_ALERT] ?: true,
        azimuthReference = enumOrDefault(p[Keys.AZIMUTH_REFERENCE], AzimuthReference.MAGNETIC),
        observerLatitude = p[Keys.OBSERVER_LAT],
        observerLongitude = p[Keys.OBSERVER_LON],
        observerAltitudeM = p[Keys.OBSERVER_ALT] ?: 0.0,
        activeStationId = p[Keys.ACTIVE_STATION_ID],
        pointingToleranceDeg = (p[Keys.POINTING_TOLERANCE] ?: 5.0).coerceIn(0.5, 60.0),
        updateAutoCheck = p[Keys.UPDATE_AUTO_CHECK] ?: true,
        updateIntervalHours = (p[Keys.UPDATE_INTERVAL_HOURS] ?: 24).coerceAtLeast(1),
        ignoredVersion = p[Keys.IGNORED_VERSION]?.takeIf { it.isNotBlank() },
        lastUpdateCheckMillis = p[Keys.LAST_UPDATE_CHECK],
        lastKnownLatestVersion = p[Keys.LAST_LATEST_VERSION]?.takeIf { it.isNotBlank() },
        lastKnownReleaseUrl = p[Keys.LAST_RELEASE_URL]?.takeIf { it.isNotBlank() },
        lastKnownReleaseNotes = p[Keys.LAST_RELEASE_NOTES]?.takeIf { it.isNotBlank() },
        openPropagationBaseUrl = p[Keys.OPEN_PROPAGATION_URL] ?: ""
    )

    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        appContext.settingsDataStore.edit { block(it) }
    }

    suspend fun setTheme(value: ThemeMode) = edit { it[Keys.THEME] = value.name }
    suspend fun setHighContrast(value: Boolean) = edit { it[Keys.HIGH_CONTRAST] = value }
    suspend fun setAccentColor(hex: String?) = edit {
        if (hex.isNullOrBlank()) it.remove(Keys.ACCENT_COLOR) else it[Keys.ACCENT_COLOR] = hex
    }
    suspend fun setFontScale(value: FontScaleLevel) = edit { it[Keys.FONT_SCALE] = value.name }
    suspend fun setSpacing(value: SpacingLevel) = edit { it[Keys.SPACING] = value.name }
    suspend fun setSimplifiedUi(value: Boolean) = edit { it[Keys.SIMPLIFIED_UI] = value }
    suspend fun setLargeIndicators(value: Boolean) = edit { it[Keys.LARGE_INDICATORS] = value }
    suspend fun setDirectionSystem(value: DirectionSystem) = edit { it[Keys.DIRECTION_SYSTEM] = value.name }
    suspend fun setAzimuthDecimals(value: Int) = edit { it[Keys.AZIMUTH_DECIMALS] = value.coerceIn(0, 1) }
    suspend fun setReaderUpdate(value: ReaderUpdateMode) = edit { it[Keys.READER_UPDATE] = value.name }
    suspend fun setHapticCardinal(value: Boolean) = edit { it[Keys.HAPTIC_CARDINAL] = value }
    suspend fun setHapticAligned(value: Boolean) = edit { it[Keys.HAPTIC_ALIGNED] = value }
    suspend fun setHapticTarget(value: Boolean) = edit { it[Keys.HAPTIC_TARGET] = value }
    suspend fun setHapticSensorAlert(value: Boolean) = edit { it[Keys.HAPTIC_SENSOR_ALERT] = value }
    suspend fun setAzimuthReference(value: AzimuthReference) = edit { it[Keys.AZIMUTH_REFERENCE] = value.name }

    suspend fun setObserverLocation(latitude: Double, longitude: Double, altitudeM: Double) = edit {
        it[Keys.OBSERVER_LAT] = latitude
        it[Keys.OBSERVER_LON] = longitude
        it[Keys.OBSERVER_ALT] = altitudeM
    }

    suspend fun clearObserverLocation() = edit {
        it.remove(Keys.OBSERVER_LAT)
        it.remove(Keys.OBSERVER_LON)
        it.remove(Keys.OBSERVER_ALT)
    }

    suspend fun setActiveStation(id: Long?) = edit {
        if (id == null) it.remove(Keys.ACTIVE_STATION_ID) else it[Keys.ACTIVE_STATION_ID] = id
    }

    suspend fun setPointingTolerance(degrees: Double) = edit { it[Keys.POINTING_TOLERANCE] = degrees }
    suspend fun setUpdateAutoCheck(value: Boolean) = edit { it[Keys.UPDATE_AUTO_CHECK] = value }
    suspend fun setUpdateIntervalHours(hours: Int) = edit { it[Keys.UPDATE_INTERVAL_HOURS] = hours.coerceAtLeast(1) }
    suspend fun setIgnoredVersion(version: String?) = edit {
        if (version.isNullOrBlank()) it.remove(Keys.IGNORED_VERSION) else it[Keys.IGNORED_VERSION] = version
    }

    suspend fun setLastUpdateCheck(millis: Long, latestVersion: String?, releaseUrl: String?, releaseNotes: String?) = edit {
        it[Keys.LAST_UPDATE_CHECK] = millis
        if (latestVersion.isNullOrBlank()) it.remove(Keys.LAST_LATEST_VERSION) else it[Keys.LAST_LATEST_VERSION] = latestVersion
        if (releaseUrl.isNullOrBlank()) it.remove(Keys.LAST_RELEASE_URL) else it[Keys.LAST_RELEASE_URL] = releaseUrl
        if (releaseNotes.isNullOrBlank()) it.remove(Keys.LAST_RELEASE_NOTES) else it[Keys.LAST_RELEASE_NOTES] = releaseNotes
    }

    suspend fun setOpenPropagationBaseUrl(url: String) = edit { it[Keys.OPEN_PROPAGATION_URL] = url.trim() }

    /** Limpa todos os dados (usado apenas por testes instrumentados). */
    suspend fun clearAllForTests() = edit { it.clear() }
}

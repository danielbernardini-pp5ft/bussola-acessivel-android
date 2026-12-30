package br.org.bussolaacessivel.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.storage.FontScaleLevel
import br.org.bussolaacessivel.storage.ReaderUpdateMode
import br.org.bussolaacessivel.storage.SpacingLevel
import br.org.bussolaacessivel.storage.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Configurações de "Acessibilidade e aparência". */
class AccessibilityViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private fun edit(block: suspend (br.org.bussolaacessivel.storage.SettingsRepository) -> Unit) {
        viewModelScope.launch { block(container.settingsRepository) }
    }

    fun setTheme(value: ThemeMode) = edit { it.setTheme(value) }
    fun setHighContrast(value: Boolean) = edit { it.setHighContrast(value) }
    fun setAccentColor(hex: String?) = edit { it.setAccentColor(hex) }
    fun setFontScale(value: FontScaleLevel) = edit { it.setFontScale(value) }
    fun setSpacing(value: SpacingLevel) = edit { it.setSpacing(value) }
    fun setSimplifiedUi(value: Boolean) = edit { it.setSimplifiedUi(value) }
    fun setLargeIndicators(value: Boolean) = edit { it.setLargeIndicators(value) }
    fun setDirectionSystem(value: DirectionSystem) = edit { it.setDirectionSystem(value) }
    fun setAzimuthDecimals(value: Int) = edit { it.setAzimuthDecimals(value) }
    fun setReaderUpdate(value: ReaderUpdateMode) = edit { it.setReaderUpdate(value) }
    fun setHapticCardinal(value: Boolean) = edit { it.setHapticCardinal(value) }
    fun setHapticAligned(value: Boolean) = edit { it.setHapticAligned(value) }
    fun setHapticTarget(value: Boolean) = edit { it.setHapticTarget(value) }
    fun setHapticSensorAlert(value: Boolean) = edit { it.setHapticSensorAlert(value) }
    fun setAzimuthReference(value: AzimuthReference) = edit { it.setAzimuthReference(value) }
}

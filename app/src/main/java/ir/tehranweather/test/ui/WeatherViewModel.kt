package ir.tehranweather.test.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.tehranweather.test.data.SourceStatus
import ir.tehranweather.test.data.WeatherRepository
import ir.tehranweather.test.data.WeatherSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class WeatherUiState(
    val loading: Boolean = false,
    val snapshot: WeatherSnapshot? = null,
    val offline: Boolean = false,
    val irimoStatus: SourceStatus? = null,
    val openMeteoStatus: SourceStatus? = null,
)

class WeatherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WeatherRepository(File(app.filesDir, "last_weather.json"))
    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = repo.loadCache()
            if (cached != null) _state.update { it.copy(snapshot = cached, offline = true) }
            refresh()
        }
    }

    fun refresh() {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val r = repo.refresh()
            _state.update {
                it.copy(
                    loading = false,
                    snapshot = r.snapshot ?: it.snapshot,
                    offline = r.fromCache,
                    irimoStatus = r.irimo,
                    openMeteoStatus = r.openMeteo,
                )
            }
        }
    }
}

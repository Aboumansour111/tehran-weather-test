package ir.tehranweather.test.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.tehranweather.test.data.ExtremesResult
import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.NationalExtremes
import ir.tehranweather.test.data.Prefs
import ir.tehranweather.test.data.PublicReading
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationParsers
import ir.tehranweather.test.data.WeatherRepository
import ir.tehranweather.test.data.WeatherSnapshot
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** PICK = first-launch onboarding station picker (no saved station yet). */
enum class Screen { HOME, STATIONS, ABOUT, PICK, COLDEST, WARMEST }

/** Shared state of the coldest/warmest screens (one sweep serves both). */
data class ExtremesUi(
    val result: ExtremesResult? = null,
    val loading: Boolean = false,
    val progressDone: Int = 0,
    val progressTotal: Int = 0,
    /** The last attempt failed (nothing new arrived). */
    val error: Boolean = false,
    /** [result] is an older saved sweep shown because the network failed. */
    val offline: Boolean = false,
)

/** null forecastSource = side-by-side comparison. */
data class WeatherUiState(
    val loading: Boolean = false,
    val station: Station? = null,
    val snapshot: WeatherSnapshot? = null,
    val offline: Boolean = false,
    val stations: List<Station> = emptyList(),
    val favorites: List<String> = emptyList(),
    val publicReadings: Map<String, PublicReading> = emptyMap(),
    val forecastSource: ForecastSource? = ForecastSource.IRIMO,
    val screen: Screen = Screen.HOME,
    val extremes: ExtremesUi = ExtremesUi(),
)

/** Pure state reduction after a refresh; unit-tested. A refresh for another station is ignored. */
fun WeatherUiState.afterRefresh(stationId: String, r: WeatherRepository.RefreshOutcome): WeatherUiState =
    if (station?.id != stationId) this
    else copy(loading = false, snapshot = r.snapshot ?: snapshot, offline = r.fromCache)

class WeatherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WeatherRepository(app)
    private val prefs = Prefs(app)
    private val startScreen = run {
        val legacy = prefs.hasFavoritesKey ||
            (File(app.filesDir, "weather").listFiles()?.any { it.name.startsWith("snap_") } == true)
        val id = StartDestination.migratedStationId(prefs.savedStationId, legacy, StationParsers.DEFAULT_STATION_ID)
        if (id != null && prefs.savedStationId == null) prefs.lastStationId = id // persist migration
        StartDestination.of(id)
    }
    private val _state = MutableStateFlow(WeatherUiState(favorites = prefs.favorites, screen = startScreen))
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()
    private var refreshJob: Job? = null
    private var publicLoadedAt = 0L
    private var extremesJob: Job? = null

    init {
        viewModelScope.launch {
            val list = repo.stations()
            if (!StartDestination.shouldLoadWeather(startScreen)) {
                // Fresh install: show the picker; no weather fetch until the user chooses.
                _state.update { it.copy(stations = list) }
                loadPublicReadingsIfOld()
                repo.refreshStationsIfOld()?.let { fresh -> _state.update { it.copy(stations = fresh) } }
                return@launch
            }
            val st = list.firstOrNull { it.id == prefs.lastStationId }
                ?: list.firstOrNull { it.id == StationParsers.DEFAULT_STATION_ID }
                ?: list.firstOrNull()
            _state.update { it.copy(stations = list, station = st) }
            if (st != null) {
                val cached = repo.loadCache(st.id)
                if (cached != null) _state.update { it.copy(snapshot = cached, offline = true) }
                refresh()
            }
            repo.refreshStationsIfOld()?.let { fresh -> _state.update { it.copy(stations = fresh) } }
        }
    }

    fun refresh() {
        val st = _state.value.station ?: return
        refreshJob?.cancel()
        _state.update { it.copy(loading = true) }
        refreshJob = viewModelScope.launch {
            val r = repo.refresh(st)
            _state.update { it.afterRefresh(st.id, r) }
        }
    }

    fun selectStation(st: Station) {
        prefs.lastStationId = st.id
        _state.update { it.copy(station = st, snapshot = null, offline = false, screen = Screen.HOME) }
        viewModelScope.launch {
            val cached = repo.loadCache(st.id)
            if (cached != null && _state.value.station?.id == st.id && _state.value.snapshot == null) {
                _state.update { it.copy(snapshot = cached, offline = true) }
            }
        }
        refresh()
    }

    fun toggleFavorite(id: String) {
        val cur = _state.value.favorites
        val next = if (id in cur) cur - id else cur + id
        prefs.favorites = next
        _state.update { it.copy(favorites = next) }
    }

    fun setForecastSource(s: ForecastSource?) = _state.update { it.copy(forecastSource = s) }

    fun open(screen: Screen) {
        _state.update { it.copy(screen = screen) }
        if (screen == Screen.STATIONS) loadPublicReadingsIfOld()
    }

    /** Opens the coldest or warmest screen; the network is touched only here and on manual refresh. */
    fun openExtremes(screen: Screen) {
        open(screen)
        loadExtremes(force = false)
    }

    /** Uses the shared 30-minute cache unless [force]; offline keeps showing the last sweep. */
    fun loadExtremes(force: Boolean) {
        if (extremesJob?.isActive == true) return
        extremesJob = viewModelScope.launch {
            val cached = _state.value.extremes.result ?: repo.loadExtremesCache()
            if (cached != null && _state.value.extremes.result == null) {
                _state.update { it.copy(extremes = it.extremes.copy(result = cached)) }
            }
            if (!force && cached != null && NationalExtremes.isFresh(cached.fetchedAtMillis, System.currentTimeMillis())) {
                _state.update { it.copy(extremes = it.extremes.copy(error = false, offline = false)) }
                return@launch
            }
            val stations = _state.value.stations.ifEmpty { repo.stations() }
            val total = NationalExtremes.withCoords(stations).size
            _state.update { it.copy(extremes = it.extremes.copy(loading = true, error = false, progressDone = 0, progressTotal = total)) }
            val r = repo.fetchExtremes(stations) { done, all ->
                _state.update { it.copy(extremes = it.extremes.copy(progressDone = done, progressTotal = all)) }
            }
            _state.update { s ->
                if (r != null) s.copy(extremes = s.extremes.copy(result = r, loading = false, error = false, offline = false))
                else s.copy(extremes = s.extremes.copy(loading = false, error = true, offline = s.extremes.result != null))
            }
        }
    }

    private fun loadPublicReadingsIfOld() {
        if (System.currentTimeMillis() - publicLoadedAt > 20 * 60 * 1000) {
            publicLoadedAt = System.currentTimeMillis()
            viewModelScope.launch {
                val r = repo.publicReadings()
                if (r.isEmpty()) publicLoadedAt = 0L else _state.update { it.copy(publicReadings = r) }
            }
        }
    }
}

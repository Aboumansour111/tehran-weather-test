package ir.tehranweather.test.ui

import ir.tehranweather.test.data.IrimoBoard

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.withPermit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.tehranweather.test.data.DetailsParser
import ir.tehranweather.test.data.DeviceLocation
import ir.tehranweather.test.data.Geo
import ir.tehranweather.test.data.TripEndpoint
import ir.tehranweather.test.data.TripMath
import ir.tehranweather.test.data.TripOrigin
import ir.tehranweather.test.data.TripPlan
import ir.tehranweather.test.data.TripWeather
import ir.tehranweather.test.data.ExtremesResult
import ir.tehranweather.test.data.MapLayer
import ir.tehranweather.test.data.NationalMap
import ir.tehranweather.test.data.StationDetails
import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.NationalExtremes
import ir.tehranweather.test.data.ObservedRain
import ir.tehranweather.test.data.RainResult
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
enum class Screen { HOME, STATIONS, ABOUT, PICK, COLDEST, WARMEST, DETAILS, MAP, TRIP, RAIN6, RAIN24, RAIN_RECORD, PHENOMENA, PROVINCE_TEMPS, CITY_RAIN }

/** 0.12.0: the organisation's boards (phenomena, province temperatures, city rain). */
data class BoardUi(
    val board: IrimoBoard.Board? = null,
    val fetchedAtMillis: Long = 0L,
    val cityRain: List<IrimoBoard.CityRain>? = null,
    val cityFetchedAtMillis: Long = 0L,
    val loading: Boolean = false,
    val error: Boolean = false,
    /** 0.13.0: what is shown is the copy saved on the device because the last attempt failed. */
    val offline: Boolean = false,
)

/** 0.11.0: shared state of the three observed-precipitation screens (one sweep serves all three). */
data class RainUi(
    val result: RainResult? = null,
    val loading: Boolean = false,
    val error: Boolean = false,
    val offline: Boolean = false,
)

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

/** State of the per-station "more details" screen. */
data class DetailsUi(
    val details: StationDetails? = null,
    val loading: Boolean = false,
    val error: Boolean = false,
    val offline: Boolean = false,
)

/** «موقعیت من»: a one-shot lookup of the nearest station. [message] explains a fallback to the manual picker. */
data class LocateUi(val busy: Boolean = false, val message: String? = null)

/** Trip mode (0.10.0). */
data class TripUi(
    val origin: TripEndpoint? = null,
    val dest: TripEndpoint? = null,
    val loading: Boolean = false,
    val locatingOrigin: Boolean = false,
    val progressDone: Int = 0,
    val progressTotal: Int = 0,
    val plan: TripPlan? = null,
    val error: String? = null,
    /** 0.12.0: station ids picked before, newest first (shown in the picker before typing). */
    val recent: List<String> = emptyList(),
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
    val details: DetailsUi = DetailsUi(),
    val mapLayer: MapLayer = MapLayer.TEMP,
    val locate: LocateUi = LocateUi(),
    val trip: TripUi = TripUi(),
    val rain: RainUi = RainUi(),
    val boardUi: BoardUi = BoardUi(),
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
    private var detailsJob: Job? = null
    private var locateJob: Job? = null
    private var tripJob: Job? = null
    private var rainJob: Job? = null
    private var boardJob: kotlinx.coroutines.Job? = null

    /** First launch with no saved station: ask for location once (the picker stays as the fallback). */
    val shouldAutoAskLocation: Boolean get() = startScreen == Screen.PICK && !prefs.locationAsked

    fun markLocationAsked() { prefs.locationAsked = true }

    /** The user refused the permission: stay on (or go back to) the manual picker with a short note. */
    fun locationDenied() = _state.update { it.copy(locate = LocateUi(message = TripText.LOCATION_DENIED)) }

    /** Finds the device position (platform LocationManager) and opens the nearest station; failures leave the picker. */
    fun locateNearest() {
        if (locateJob?.isActive == true) return
        locateJob = viewModelScope.launch {
            _state.update { it.copy(locate = LocateUi(busy = true)) }
            val msg: String? = when (val r = DeviceLocation.current(getApplication())) {
                is DeviceLocation.Result.Found -> {
                    val stations = _state.value.stations.ifEmpty { repo.stations() }
                    val near = Geo.nearestStation(r.point, stations)
                    if (near == null) TripText.NO_NEARBY
                    else {
                        selectStation(near.first)
                        TripText.nearest(near.first.nameFa, near.second)
                    }
                }
                DeviceLocation.Result.NoPermission -> TripText.LOCATION_DENIED
                DeviceLocation.Result.Disabled -> TripText.LOCATION_OFF
                DeviceLocation.Result.Timeout -> TripText.LOCATION_TIMEOUT
            }
            _state.update { it.copy(locate = LocateUi(busy = false, message = msg)) }
        }
    }

    // ---- trip mode -----------------------------------------------------------------------------

    fun openTrip() {
        _state.update { s ->
            val origin = s.trip.origin ?: s.station?.let { endpointOf(it) }
            s.copy(screen = Screen.TRIP, trip = s.trip.copy(origin = origin, recent = prefs.recentTrip))
        }
        loadPublicReadingsIfOld()
    }

    fun endpointOf(st: Station): TripEndpoint? {
        val c = Geo.coordsOf(st) ?: return null
        return TripEndpoint(st.nameFa, c, stationId = st.id)
    }

    // 0.12.0: picking or swapping plans the trip straight away once both ends are set (one tap less);
    // the picked station goes to the front of the recent list.
    fun setTripOrigin(st: Station) {
        rememberRecent(st)
        _state.update { it.copy(trip = it.trip.copy(origin = endpointOf(st), plan = null, error = null)) }
        planIfReady()
    }

    fun setTripDest(st: Station) {
        rememberRecent(st)
        _state.update { it.copy(trip = it.trip.copy(dest = endpointOf(st), plan = null, error = null)) }
        planIfReady()
    }

    fun swapTrip() {
        _state.update { it.copy(trip = it.trip.copy(origin = it.trip.dest, dest = it.trip.origin, plan = null, error = null)) }
        planIfReady()
    }

    private fun rememberRecent(st: Station) {
        prefs.recentTrip = listOf(st.id) + prefs.recentTrip
        _state.update { it.copy(trip = it.trip.copy(recent = prefs.recentTrip)) }
    }

    private fun planIfReady() {
        val t = _state.value.trip
        if (t.origin != null && t.dest != null) planTrip()
    }

    /** «موقعیت فعلی» as origin (the screen asks for the permission first). */
    fun useCurrentLocationAsOrigin() {
        viewModelScope.launch {
            _state.update { it.copy(trip = it.trip.copy(locatingOrigin = true, error = null)) }
            val r = DeviceLocation.current(getApplication())
            _state.update { s ->
                val t = s.trip.copy(locatingOrigin = false)
                s.copy(
                    trip = when (r) {
                        is DeviceLocation.Result.Found -> t.copy(origin = TripEndpoint(TripText.CURRENT_LOCATION, r.point, isCurrentLocation = true), plan = null, error = null)
                        DeviceLocation.Result.NoPermission -> t.copy(error = TripText.NEED_LOCATION)
                        DeviceLocation.Result.Disabled -> t.copy(error = TripText.LOCATION_OFF)
                        DeviceLocation.Result.Timeout -> t.copy(error = TripText.LOCATION_TIMEOUT)
                    },
                )
            }
            if (r is DeviceLocation.Result.Found) planIfReady()
        }
    }

    fun tripLocationDenied() = _state.update { it.copy(trip = it.trip.copy(error = TripText.NEED_LOCATION)) }

    /**
     * Road route (OSRM, or the straight-line estimate), stations within 25 km of it ordered from the origin,
     * ETA at each, and for each the model forecast now and at arrival (window = duration + ~50%).
     */
    fun planTrip() {
        val o = _state.value.trip.origin ?: return
        val d = _state.value.trip.dest ?: return
        if (Geo.haversineKm(o.point, d.point) < 1.0) {
            _state.update { it.copy(trip = it.trip.copy(error = TripText.SAME_PLACE, plan = null)) }
            return
        }
        tripJob?.cancel()
        tripJob = viewModelScope.launch {
            _state.update { it.copy(trip = it.trip.copy(loading = true, error = null, plan = null, progressDone = 0, progressTotal = 0)) }
            try {
                val route = repo.route(o.point, d.point)
                val stations = _state.value.stations.ifEmpty { repo.stations() }
                val along = TripMath.thin(TripMath.stationsAlongRoute(route.points, stations), route.distanceKm)
                val depart = System.currentTimeMillis()
                val windowH = TripMath.windowHours(route.durationH)
                val margin = windowH - route.durationH
                val observed = _state.value.publicReadings.ifEmpty { repo.publicReadings() }
                _state.update { it.copy(trip = it.trip.copy(progressTotal = along.size)) }
                // 0.10.1: stations are fetched in parallel, at most 4 requests at a time (was one by one, ~20 s);
                // each still goes through the shared met.no cache (Expires / If-Modified-Since), order is kept.
                val gate = kotlinx.coroutines.sync.Semaphore(TRIP_PARALLEL)
                val done = java.util.concurrent.atomic.AtomicInteger()
                val stops = kotlinx.coroutines.coroutineScope {
                    along.map { rs ->
                        async {
                            val eta = TripMath.etaMillis(depart, rs.alongKm, route.distanceKm, route.durationH)
                            val steps = gate.withPermit { repo.modelSteps(rs.station.lat ?: 0.0, rs.station.lon ?: 0.0) }
                            val n = done.incrementAndGet()
                            _state.update { it.copy(trip = it.trip.copy(progressDone = maxOf(it.trip.progressDone, n))) }
                            TripWeather.stop(rs, eta, depart, margin, steps, observed[rs.station.id]?.tempC)
                        }
                    }.awaitAll()
                }
                // 0.14.0: «now» at the origin from the live station reading (own or nearest station) when fresh, else the forecast.
                val originStation = TripOrigin.stationFor(o, stations)
                val live = originStation?.let { repo.current(it.id) }
                val modelNow = repo.modelSteps(o.point.lat, o.point.lon)?.let { TripWeather.stepAt(it, depart) }
                val originNow = TripOrigin.pick(live, originStation?.id, modelNow, depart, System.currentTimeMillis(), snap = originStation?.let { observed[it.id] })
                // the origin's own station on the list shows the same live reading
                val stopsShown = if (originNow?.observed == true) stops.map { st ->
                    if (st.station.id == originNow.stationId) st.copy(nowTempC = originNow.tempC, nowObserved = true) else st
                } else stops
                val plan = TripPlan(o, d, route, depart, windowH, stopsShown, originNow)
                _state.update { it.copy(trip = it.trip.copy(loading = false, plan = plan)) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // 0.12.0: say what went wrong in plain words (no connection vs. the service not answering).
                val msg = if (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.NoRouteToHostException) TripText.ERROR_OFFLINE else TripText.ERROR
                _state.update { it.copy(trip = it.trip.copy(loading = false, error = msg)) }
            }
        }
    }

    /** Debug/screenshot hook: plan a trip between two station ids straight away. */
    fun planTripByIds(originId: String, destId: String) {
        viewModelScope.launch {
            val list = _state.value.stations.ifEmpty { repo.stations() }
            val o = list.firstOrNull { it.id == originId } ?: return@launch
            val d = list.firstOrNull { it.id == destId } ?: return@launch
            _state.update { it.copy(stations = list, screen = Screen.TRIP, trip = TripUi(origin = endpointOf(o), dest = endpointOf(d))) }
            planTrip()
        }
    }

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
            // The home card shows the air-quality number; details keep a 30-minute cache, so this rarely hits the network.
            loadDetails(force = false)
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

    /** Opened from a warning notification: show that station. */
    fun selectStationById(id: String) {
        viewModelScope.launch {
            val list = _state.value.stations.ifEmpty { repo.stations() }
            list.firstOrNull { it.id == id }?.let { selectStation(it) }
        }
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

    /** The national cloud / precipitation / thunder map shares the coldest/warmest sweep and its cache. */
    fun openMap() {
        open(Screen.MAP)
        loadExtremes(force = false, needLayers = true)
        if (_state.value.mapLayer == MapLayer.RAIN24) loadRain(force = false)
    }

    fun setMapLayer(l: MapLayer) {
        _state.update { it.copy(mapLayer = l) }
        // 0.13.0: the 24-hour rain map reads the rain screens' sweep (and its saved copy).
        if (l == MapLayer.RAIN24) loadRain(force = false)
    }

    /** Map reload: the national sweep, and the rain sweep too when the 24-hour rain map is shown. */
    fun reloadMap() {
        loadExtremes(force = true, needLayers = true)
        if (_state.value.mapLayer == MapLayer.RAIN24) loadRain(force = true)
    }

    /** Opens "more details" for the current station; fetched only here, cached 30 minutes per station. */
    fun openDetails() {
        open(Screen.DETAILS)
        loadDetails(force = false)
    }

    fun loadDetails(force: Boolean) {
        val st = _state.value.station ?: return
        if (detailsJob?.isActive == true) return
        detailsJob = viewModelScope.launch {
            val shown = _state.value.details.details?.takeIf { it.stationId == st.id }
            val cached = shown ?: repo.loadDetailsCache(st.id)
            _state.update { it.copy(details = DetailsUi(details = cached)) }
            if (!force && cached != null && DetailsParser.isFresh(cached, System.currentTimeMillis())) return@launch
            _state.update { it.copy(details = it.details.copy(loading = true, error = false)) }
            val d = repo.fetchDetails(st)
            _state.update { s ->
                if (s.station?.id != st.id) s
                else if (d != null) s.copy(details = DetailsUi(details = d))
                else s.copy(details = s.details.copy(loading = false, error = true, offline = s.details.details != null))
            }
        }
    }

    /** Uses the shared 30-minute cache unless [force]; offline keeps showing the last sweep. */
    fun loadExtremes(force: Boolean, needLayers: Boolean = false) {
        if (extremesJob?.isActive == true) return
        extremesJob = viewModelScope.launch {
            val cached = _state.value.extremes.result ?: repo.loadExtremesCache()
            if (cached != null && _state.value.extremes.result == null) {
                _state.update { it.copy(extremes = it.extremes.copy(result = cached)) }
            }
            val layersOk = !needLayers || (cached != null && NationalMap.hasLayers(cached))
            if (!force && cached != null && layersOk && NationalExtremes.isFresh(cached.fetchedAtMillis, System.currentTimeMillis())) {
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

    /** Opens one of the precipitation screens (6 h, 24 h, record); all three share one sweep and its cache. */
    fun openBoard(screen: Screen) {
        open(screen)
        loadBoard(force = false)
    }

    /** Fresh for 30 minutes, like the shared public.json answer; city rain is fetched only on its own screen. */
    fun loadBoard(force: Boolean) {
        if (boardJob?.isActive == true) return
        boardJob = viewModelScope.launch {
            val wantCity = _state.value.screen == Screen.CITY_RAIN
            // 0.13.0: show the copy saved on the device first (offline use, like the rain screens).
            if (wantCity && _state.value.boardUi.cityRain == null) repo.loadCityRainCache()?.let { c ->
                _state.update { if (it.boardUi.cityRain != null) it else it.copy(boardUi = it.boardUi.copy(cityRain = c.list, cityFetchedAtMillis = c.fetchedAtMillis)) }
            }
            if (!wantCity && _state.value.boardUi.board == null) repo.loadBoardCache()?.let { c ->
                _state.update { if (it.boardUi.board != null) it else it.copy(boardUi = it.boardUi.copy(board = c.board, fetchedAtMillis = c.fetchedAtMillis)) }
            }
            val now = System.currentTimeMillis()
            val ui = _state.value.boardUi
            val boardFresh = ui.board != null && now - ui.fetchedAtMillis in 0 until BOARD_FRESH_MS
            val cityFresh = ui.cityRain != null && now - ui.cityFetchedAtMillis in 0 until BOARD_FRESH_MS
            if (!force && (if (wantCity) cityFresh else boardFresh)) {
                _state.update { it.copy(boardUi = it.boardUi.copy(error = false, offline = false)) }
                return@launch
            }
            _state.update { it.copy(boardUi = it.boardUi.copy(loading = true, error = false)) }
            if (wantCity) {
                val r = repo.fetchCityRain()
                _state.update { s ->
                    if (r != null) s.copy(boardUi = s.boardUi.copy(cityRain = r, cityFetchedAtMillis = System.currentTimeMillis(), loading = false, offline = false))
                    else s.copy(boardUi = s.boardUi.copy(loading = false, error = true, offline = s.boardUi.cityRain != null))
                }
            } else {
                val stations = _state.value.stations.ifEmpty { repo.stations() }
                val b = repo.fetchBoard(stations)
                _state.update { s ->
                    if (b != null) s.copy(boardUi = s.boardUi.copy(board = b, fetchedAtMillis = System.currentTimeMillis(), loading = false, offline = false))
                    else s.copy(boardUi = s.boardUi.copy(loading = false, error = true, offline = s.boardUi.board != null))
                }
            }
        }
    }

    fun openRain(screen: Screen) {
        open(screen)
        loadRain(force = false)
    }

    /** Uses the shared 30-minute cache unless [force]; offline keeps showing the last saved sweep. */
    fun loadRain(force: Boolean) {
        if (rainJob?.isActive == true) return
        rainJob = viewModelScope.launch {
            val cached = _state.value.rain.result ?: repo.loadRainCache()
            if (cached != null && _state.value.rain.result == null) _state.update { it.copy(rain = it.rain.copy(result = cached)) }
            if (!force && cached != null && ObservedRain.isFresh(cached.fetchedAtMillis, System.currentTimeMillis())) {
                _state.update { it.copy(rain = it.rain.copy(error = false, offline = false)) }
                return@launch
            }
            val stations = _state.value.stations.ifEmpty { repo.stations() }
            _state.update { it.copy(rain = it.rain.copy(loading = true, error = false)) }
            val r = repo.fetchRain(stations)
            _state.update { s ->
                if (r != null) s.copy(rain = RainUi(result = r))
                else s.copy(rain = s.rain.copy(loading = false, error = true, offline = s.rain.result != null))
            }
        }
    }

    /** 0.13.1: city rain for the menu decision only; no loading or error state on screen. */
    private fun refreshCityRainQuietly() {
        viewModelScope.launch {
            if (_state.value.boardUi.cityRain == null) repo.loadCityRainCache()?.let { c ->
                _state.update { if (it.boardUi.cityRain != null) it else it.copy(boardUi = it.boardUi.copy(cityRain = c.list, cityFetchedAtMillis = c.fetchedAtMillis)) }
            }
            val ui = _state.value.boardUi
            if (ui.cityRain != null && System.currentTimeMillis() - ui.cityFetchedAtMillis in 0 until BOARD_FRESH_MS) return@launch
            val r = repo.fetchCityRain() ?: return@launch
            _state.update { it.copy(boardUi = it.boardUi.copy(cityRain = r, cityFetchedAtMillis = System.currentTimeMillis())) }
        }
    }

    private fun loadPublicReadingsIfOld() {
        if (System.currentTimeMillis() - publicLoadedAt > 20 * 60 * 1000) {
            publicLoadedAt = System.currentTimeMillis()
            viewModelScope.launch {
                val r = repo.publicReadings()
                if (r.isEmpty()) publicLoadedAt = 0L else _state.update { it.copy(publicReadings = r) }
                // 0.12.0: the home alert card reads the same cached answer (no extra request).
                if (r.isNotEmpty() && _state.value.boardUi.board == null) loadBoard(force = false)
                // 0.13.1: the menu hides city rain while the organisation's list is stale, so read it (saved copy first).
                if (r.isNotEmpty()) refreshCityRainQuietly()
            }
        }
    }
}

/** Parallel model requests for a trip (bounded, polite to api.met.no). */
private const val TRIP_PARALLEL = 4

/** 0.12.0: same 30 minutes as the shared public.json answer. */
private const val BOARD_FRESH_MS = 30L * 60 * 1000

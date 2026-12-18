package ir.tehranweather.test

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import ir.tehranweather.test.data.DeviceLocation
import ir.tehranweather.test.ui.TripScreen
import ir.tehranweather.test.warn.Warnings
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ir.tehranweather.test.data.Prefs
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.snap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import ir.tehranweather.test.data.IrimoBoard
import ir.tehranweather.test.ui.GroupTabs
import ir.tehranweather.test.ui.GroupTabRow
import ir.tehranweather.test.ui.LocalScreenTabs
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.tehranweather.test.ads.AdsConfig
import ir.tehranweather.test.data.ExtremeKind
import ir.tehranweather.test.data.RainPeriod
import ir.tehranweather.test.ui.RainScreen
import ir.tehranweather.test.ui.RainRecordScreen
import ir.tehranweather.test.ui.PhenomenaScreen
import ir.tehranweather.test.ui.ProvinceTempsScreen
import ir.tehranweather.test.ui.CityRainScreen
import ir.tehranweather.test.ui.DetailsScreen
import ir.tehranweather.test.ui.ExtremesScreen
import ir.tehranweather.test.ui.MapScreen
import ir.tehranweather.test.ui.AboutScreen
import ir.tehranweather.test.ui.HomeScreen
import ir.tehranweather.test.ui.Orsi
import ir.tehranweather.test.ui.isDay
import ir.tehranweather.test.ui.rememberReduceMotion
import ir.tehranweather.test.ui.skyOf
import ir.tehranweather.test.ui.Screen
import ir.tehranweather.test.ui.StationsScreen
import ir.tehranweather.test.ui.StartDestination
import ir.tehranweather.test.ui.WeatherTheme
import ir.tehranweather.test.ui.WeatherViewModel
import ir.tehranweather.test.ui.UiText

class MainActivity : ComponentActivity() {
    private val vm: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (AdsConfig.ENABLED) AdsConfig.manager.initialize(this)
        Warnings.sync(this)
        intent?.getStringExtra(Warnings.EXTRA_STATION)?.let { vm.selectStationById(it) }
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                val state by vm.state.collectAsStateWithLifecycle()
                // Debug builds only: `--es orsi_theme day|night` forces a palette (used for CI screenshots).
                val forced = if (BuildConfig.DEBUG) intent?.getStringExtra("orsi_theme") else null
                val night = when (forced) { "day" -> false; "night" -> true; else -> !isDay(state.snapshot) }
                val reduceMotion = rememberReduceMotion()
                // 0.10.0: location for «موقعیت من» (nearest station) and «موقعیت فعلی» (trip origin). Foreground only.
                val forTrip = androidx.compose.runtime.remember { booleanArrayOf(false) }
                val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
                    val ok = res.values.any { it }
                    if (forTrip[0]) { if (ok) vm.useCurrentLocationAsOrigin() else vm.tripLocationDenied() }
                    else { if (ok) vm.locateNearest() else vm.locationDenied() }
                }
                val locate: (Boolean) -> Unit = { trip ->
                    forTrip[0] = trip
                    if (DeviceLocation.hasPermission(this@MainActivity)) {
                        if (trip) vm.useCurrentLocationAsOrigin() else vm.locateNearest()
                    } else {
                        runCatching { locLauncher.launch(DeviceLocation.PERMISSIONS) }
                    }
                }
                // 0.10.0 warning notifications: switch in the drawer; Android 13+ asks once, after a station is shown.
                var warnOn by androidx.compose.runtime.remember { mutableStateOf(Warnings.enabled(this@MainActivity)) }
                val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                    if (!ok) Prefs(this@MainActivity).warningsEnabled = false
                    warnOn = Warnings.enabled(this@MainActivity)
                    Warnings.sync(this@MainActivity)
                }
                val setWarnings: (Boolean) -> Unit = { on ->
                    Prefs(this@MainActivity).warningsEnabled = on
                    if (on && !Warnings.canNotify(this@MainActivity) && Build.VERSION.SDK_INT >= 33) {
                        runCatching { notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                    }
                    warnOn = Warnings.enabled(this@MainActivity) && Warnings.canNotify(this@MainActivity) || (on && Build.VERSION.SDK_INT >= 33)
                    Warnings.sync(this@MainActivity)
                }
                val homeWithStation = state.screen == Screen.HOME && state.snapshot != null
                LaunchedEffect(homeWithStation) {
                    val prefs = Prefs(this@MainActivity)
                    val skip = intent?.getBooleanExtra("orsi_skip_location", false) == true
                    if (homeWithStation && !skip && Build.VERSION.SDK_INT >= 33 && !prefs.notifAsked &&
                        prefs.warningsEnabled != false && !Warnings.canNotify(this@MainActivity)
                    ) {
                        prefs.notifAsked = true
                        runCatching { notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                    }
                }
                LaunchedEffect(Unit) {
                    // First launch: ask once, the manual picker stays underneath as the fallback.
                    // `--ez orsi_skip_location true` (CI screenshots / smoke test) keeps the system dialog away.
                    val skip = intent?.getBooleanExtra("orsi_skip_location", false) == true
                    if (vm.shouldAutoAskLocation && !skip) {
                        vm.markLocationAsked()
                        locate(false)
                    }
                    // Debug builds only: `--es orsi_trip <originId>,<destId>` opens trip mode with a plan (CI screenshots).
                    val t = if (BuildConfig.DEBUG) intent?.getStringExtra("orsi_trip") else null
                    if (t != null && t.contains(',')) vm.planTripByIds(t.substringBefore(','), t.substringAfter(','))
                }
                LaunchedEffect(night) {
                    // Day paper needs dark status-bar icons; night ink needs light ones.
                    val bar = if (night) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
                }
                WeatherTheme(Orsi.of(night, skyOf(state.snapshot))) {
                    BackHandler(enabled = StartDestination.backReturnsHome(state.screen)) { vm.open(Screen.HOME) }
                    AnimatedContent(
                        targetState = state.screen,
                        transitionSpec = {
                            if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap()) else fadeIn() togetherWith fadeOut()
                        },
                        label = "screen",
                    ) { screen ->
                        // 0.14.0: inner tabs of the «دما و بارش» screens (back still returns home).
                        val group = GroupTabs.groupOf(screen)
                        val tabs: (@Composable () -> Unit)? = group?.let { g ->
                            @Composable {
                                GroupTabRow(screen, GroupTabs.tabsFor(g, IrimoBoard.cityRainShown(state.boardUi.cityRain, System.currentTimeMillis()))) { target ->
                                    when (target) {
                                        Screen.COLDEST, Screen.WARMEST -> vm.openExtremes(target)
                                        Screen.RAIN6, Screen.RAIN24, Screen.RAIN_RECORD -> vm.openRain(target)
                                        Screen.CITY_RAIN -> vm.openBoard(target)
                                        else -> vm.open(target)
                                    }
                                }
                            }
                        }
                        CompositionLocalProvider(LocalScreenTabs provides tabs) {
                        when (screen) {
                            Screen.HOME -> HomeScreen(
                                state = state,
                                onRefresh = vm::refresh,
                                onOpenStations = { vm.open(Screen.STATIONS) },
                                onOpenAbout = { vm.open(Screen.ABOUT) },
                                onToggleFavorite = { state.station?.let { vm.toggleFavorite(it.id) } },
                                onSource = vm::setForecastSource,
                                onOpenColdest = { vm.openExtremes(Screen.COLDEST) },
                                onOpenWarmest = { vm.openExtremes(Screen.WARMEST) },
                                onOpenDetails = vm::openDetails,
                                onOpenMap = vm::openMap,
                                onOpenTrip = vm::openTrip,
                                onOpenRain6 = { vm.openRain(Screen.RAIN6) },
                                onOpenRain24 = { vm.openRain(Screen.RAIN24) },
                                onOpenRainRecord = { vm.openRain(Screen.RAIN_RECORD) },
                                onOpenBoard = vm::openBoard,
                                warningsOn = warnOn,
                                onWarnings = setWarnings,
                            )
                            Screen.STATIONS -> StationsScreen(
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onSelect = vm::selectStation,
                                onToggleFavorite = vm::toggleFavorite,
                                onLocate = { locate(false) },
                            )
                            Screen.TRIP -> TripScreen(
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onOrigin = vm::setTripOrigin,
                                onDest = vm::setTripDest,
                                onCurrentLocation = { locate(true) },
                                onSwap = vm::swapTrip,
                                onPlan = vm::planTrip,
                            )
                            Screen.PICK -> StationsScreen(
                                state = state,
                                onBack = null,
                                onSelect = vm::selectStation,
                                onToggleFavorite = vm::toggleFavorite,
                                title = UiText.PICK_STATION,
                                onLocate = { locate(false) },
                            )
                            Screen.ABOUT -> AboutScreen(onBack = { vm.open(Screen.HOME) })
                            Screen.COLDEST, Screen.WARMEST -> ExtremesScreen(
                                kind = if (screen == Screen.COLDEST) ExtremeKind.COLDEST else ExtremeKind.WARMEST,
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onReload = { vm.loadExtremes(force = true) },
                                onSelect = vm::selectStation,
                            )
                            Screen.RAIN6, Screen.RAIN24 -> RainScreen(
                                period = if (screen == Screen.RAIN6) RainPeriod.H6 else RainPeriod.H24,
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onReload = { vm.loadRain(force = true) },
                                onSelect = vm::selectStation,
                            )
                            Screen.PHENOMENA -> PhenomenaScreen(state, onBack = { vm.open(Screen.HOME) }, onReload = { vm.loadBoard(force = true) }, onSelect = vm::selectStation)
                            Screen.PROVINCE_TEMPS -> ProvinceTempsScreen(state, onBack = { vm.open(Screen.HOME) }, onReload = { vm.loadBoard(force = true) }, onSelect = vm::selectStation)
                            Screen.CITY_RAIN -> CityRainScreen(state, onBack = { vm.open(Screen.HOME) }, onReload = { vm.loadBoard(force = true) })
                            Screen.RAIN_RECORD -> RainRecordScreen(
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onReload = { vm.loadRain(force = true) },
                                onSelect = vm::selectStation,
                            )
                            Screen.DETAILS -> DetailsScreen(
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onReload = { vm.loadDetails(force = true) },
                            )
                            Screen.MAP -> MapScreen(
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onReload = vm::reloadMap,
                                onLayer = vm::setMapLayer,
                                onSelect = vm::selectStation,
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(Warnings.EXTRA_STATION)?.let { vm.selectStationById(it) }
    }
}

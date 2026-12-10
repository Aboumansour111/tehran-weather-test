package ir.tehranweather.test

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.tehranweather.test.ads.AdsConfig
import ir.tehranweather.test.ui.AboutScreen
import ir.tehranweather.test.ui.HomeScreen
import ir.tehranweather.test.ui.Screen
import ir.tehranweather.test.ui.StationsScreen
import ir.tehranweather.test.ui.WeatherTheme
import ir.tehranweather.test.ui.WeatherViewModel

class MainActivity : ComponentActivity() {
    private val vm: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (AdsConfig.ENABLED) AdsConfig.manager.initialize(this)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                WeatherTheme {
                    val state by vm.state.collectAsStateWithLifecycle()
                    BackHandler(enabled = state.screen != Screen.HOME) { vm.open(Screen.HOME) }
                    AnimatedContent(
                        targetState = state.screen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen",
                    ) { screen ->
                        when (screen) {
                            Screen.HOME -> HomeScreen(
                                state = state,
                                onRefresh = vm::refresh,
                                onOpenStations = { vm.open(Screen.STATIONS) },
                                onOpenAbout = { vm.open(Screen.ABOUT) },
                                onToggleFavorite = { state.station?.let { vm.toggleFavorite(it.id) } },
                                onSource = vm::setForecastSource,
                            )
                            Screen.STATIONS -> StationsScreen(
                                state = state,
                                onBack = { vm.open(Screen.HOME) },
                                onSelect = vm::selectStation,
                                onToggleFavorite = vm::toggleFavorite,
                            )
                            Screen.ABOUT -> AboutScreen(onBack = { vm.open(Screen.HOME) })
                        }
                    }
                }
            }
        }
    }
}

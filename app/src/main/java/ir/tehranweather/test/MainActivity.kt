package ir.tehranweather.test

import kotlin.coroutines.cancellation.CancellationException
import ir.tehranweather.test.ui.LocalNavScope
import ir.tehranweather.test.ui.LocalSharedScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.activity.compose.PredictiveBackHandler
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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

@OptIn(ExperimentalSharedTransitionApi::class)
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
                    var backProgress by remember { mutableFloatStateOf(0f) }
                    // Predictive back (Android 14+): the sub-screen shrinks with the gesture, then springs home.
                    PredictiveBackHandler(enabled = state.screen != Screen.HOME) { events ->
                        try {
                            events.collect { backProgress = it.progress }
                            vm.open(Screen.HOME)
                        } catch (_: CancellationException) {
                        } finally {
                            backProgress = 0f
                        }
                    }
                    SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedScope provides this) {
                    AnimatedContent(
                        targetState = state.screen,
                        transitionSpec = {
                            (fadeIn(tween(260, delayMillis = 60)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = 380f), initialScale = 0.96f)) togetherWith
                                fadeOut(tween(160))
                        },
                        label = "screen",
                        modifier = Modifier.graphicsLayer {
                            val s = 1f - 0.08f * backProgress
                            scaleX = s
                            scaleY = s
                        },
                    ) { screen ->
                        CompositionLocalProvider(LocalNavScope provides this) {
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
        }
    }
}

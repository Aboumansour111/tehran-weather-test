package ir.tehranweather.test.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * 0.14.0: the drawer's «دما و بارش» group is two entries; each opens a screen with inner tabs.
 * The tabs only switch between the existing screens (no screen was removed); system back still returns home.
 */
enum class MenuGroup { EXTREMES, RAIN }

object GroupTabs {
    const val GROUP_TEMP_RAIN = "دما و بارش"
    const val EXTREMES = "سردترین و گرم‌ترین نقاط"
    const val RAIN = "بارش"
    const val TAB_COLDEST = "سردترین"
    const val TAB_WARMEST = "گرم‌ترین"
    const val TAB_6H = "۶ ساعته"
    const val TAB_24H = "۲۴ ساعته"
    const val TAB_RECORD = "رکورد امروز"
    const val TAB_CITY = "لحظه‌ای شهرها"

    /** «زبانهٔ ۲۴ ساعته، ۲ از ۴» for TalkBack. */
    fun tabDescription(label: String, index: Int, count: Int): String =
        "زبانهٔ " + label + "، " + Fmt.int(index + 1) + " از " + Fmt.int(count)

    fun groupOf(s: Screen): MenuGroup? = when (s) {
        Screen.COLDEST, Screen.WARMEST -> MenuGroup.EXTREMES
        Screen.RAIN6, Screen.RAIN24, Screen.RAIN_RECORD, Screen.CITY_RAIN -> MenuGroup.RAIN
        else -> null
    }

    /** The screen the drawer entry opens. */
    fun firstOf(g: MenuGroup): Screen = if (g == MenuGroup.EXTREMES) Screen.COLDEST else Screen.RAIN24

    /** Tabs of a group; the city tab only while the city list is less than 48 hours old ([cityShown]). */
    fun tabsFor(g: MenuGroup, cityShown: Boolean): List<Pair<Screen, String>> = when (g) {
        MenuGroup.EXTREMES -> listOf(Screen.COLDEST to TAB_COLDEST, Screen.WARMEST to TAB_WARMEST)
        MenuGroup.RAIN -> listOfNotNull(
            Screen.RAIN24 to TAB_24H,
            Screen.RAIN6 to TAB_6H,
            Screen.RAIN_RECORD to TAB_RECORD,
            if (cityShown) Screen.CITY_RAIN to TAB_CITY else null,
        )
    }

    val all: List<String> get() = listOf(
        GROUP_TEMP_RAIN, EXTREMES, RAIN, TAB_COLDEST, TAB_WARMEST, TAB_6H, TAB_24H, TAB_RECORD, TAB_CITY, tabDescription(TAB_24H, 0, 4),
    )
}

/** Set by MainActivity for the grouped screens; the screen headers draw it under their title. */
val LocalScreenTabs = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** Draws the inner tabs of the current group, or nothing. */
@Composable
fun ScreenTabs() {
    LocalScreenTabs.current?.invoke()
}

@Composable
fun GroupTabRow(selected: Screen, tabs: List<Pair<Screen, String>>, onSelect: (Screen) -> Unit) {
    if (tabs.size < 2) return
    val p = LocalOrsi.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEachIndexed { i, (screen, label) ->
            val on = screen == selected
            Text(
                label,
                color = if (on) p.onPane else p.inkDim,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on) p.panes[0] else p.card)
                    .selectable(selected = on, role = Role.Tab, onClick = { if (!on) onSelect(screen) })
                    .semantics { contentDescription = GroupTabs.tabDescription(label, i, tabs.size) }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

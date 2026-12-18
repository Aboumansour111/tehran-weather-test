#!/usr/bin/env bash
# Captures the first-launch picker, home (day/night), the three forecast tabs and the station list on a real emulator.
set -u
mkdir -p shots
PKG=ir.orsi.weather
ACT=$PKG/ir.tehranweather.test.MainActivity  # applicationId differs from the Kotlin namespace
APK=${APK:-app/build/outputs/apk/debug/app-debug.apk}
adb install -r "$APK"
adb shell settings put system font_scale 1.0

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1; }
# center of the first node whose text or content-desc equals $1
find() {
  dump
  python3 - "$1" "${2:-first}" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
last = len(sys.argv) > 2 and sys.argv[2] == 'last'
try: root = ET.parse('ui.xml').getroot()
except Exception: sys.exit(0)
nodes = list(root.iter('node'))
hit = [n for n in nodes if want in (n.get('text'), n.get('content-desc'))] or \
      [n for n in nodes if (n.get('text') or '').startswith(want + ' ')]
if hit:
    a, b, c, d = map(int, re.findall(r'\d+', hit[-1 if last else 0].get('bounds')))
    print((a + c) // 2, (b + d) // 2)
PY
}
tap() { local xy; xy=$(find "$1" "${2:-first}"); if [ -n "$xy" ]; then adb shell input tap $xy; sleep 2; return 0; fi; return 1; }
shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
scroll_to() { for i in 1 2 3 4 5 6; do xy=$(find "$1"); [ -n "$xy" ] && return 0; adb shell input swipe 540 1700 540 900 400; sleep 1; done; return 1; }

# v0.5.1: first launch (cleared data) opens the onboarding station picker.
for theme in night day; do
  adb shell am force-stop $PKG; adb shell pm clear $PKG
  adb shell am start -n $ACT --ez orsi_skip_location true --es orsi_theme $theme
  sleep 10
  shot "${theme}_onboarding_picker"
done
# choose the Tehran (Mehrabad) station from the picker; later launches open straight to home
tap "تهران مهرآباد" && sleep 5 && shot "day_after_pick"

for theme in day night; do
  adb shell am force-stop $PKG
  adb shell am start -n $ACT --ez orsi_skip_location true --es orsi_theme $theme
  sleep 25
  shot "${theme}_home_top"
  adb shell input swipe 540 1700 540 700 500; sleep 2
  shot "${theme}_home_hourly"
  scroll_to "مقایسه"
  xy=$(find "مقایسه"); if [ -n "$xy" ]; then set -- $xy; y=$2; adb shell input swipe 540 $((y > 600 ? y : 600)) 540 300 500; sleep 2; fi
  tap "هواشناسی ایران"; shot "${theme}_tab_irimo"
  tap "مدل اروپا"; shot "${theme}_tab_model"
  tap "مقایسه"; shot "${theme}_tab_compare"
  adb shell input swipe 540 1700 540 600 500; sleep 2
  shot "${theme}_home_tiles"
  adb shell input swipe 540 500 540 2000 300; adb shell input swipe 540 500 540 2000 300; adb shell input swipe 540 500 540 2000 300; sleep 1
  tap "ایستگاه‌ها" && sleep 3 && shot "${theme}_stations"
  tap "تهران" && sleep 2 && shot "${theme}_stations_open"
done

# Drawer screens (also the R8 smoke test for the release APK: every screen is opened once).
adb shell am force-stop $PKG
adb shell am start -n $ACT --ez orsi_skip_location true --es orsi_theme day
sleep 15
# 0.11.0: the open drawer (grouped), top and scrolled to its end.
tap "منو" && sleep 2 && shot "day_drawer"
adb shell input swipe 600 1900 600 600 400; sleep 2; shot "day_drawer_end"
adb shell input keyevent KEYCODE_BACK; sleep 2
# 0.14.0: the «دما و بارش» group is two entries with inner tabs; every tab is opened once.
for pair in "extremes|سردترین و گرم‌ترین نقاط" "details|جزئیات بیشتر" "map|نقشهٔ هوای کشور" "trip|سفر جاده‌ای" "rain|بارش" "phenomena|پدیده‌های جوی" "about|درباره"; do
  name=${pair%%|*}; item=${pair#*|}
  tap "منو" && sleep 1
  # lower items may sit below the fold of the drawer: scroll the drawer once and retry
  if tap "$item" last || { adb shell input swipe 600 1900 600 600 400; sleep 1; tap "$item" last; }; then sleep 12; else echo "drawer item not found: $name"; continue; fi
  case "$name" in
    extremes)
      shot "day_coldest"
      if tap "گرم‌ترین"; then sleep 5; shot "day_warmest"; else echo "tab not found: warmest"; fi ;;
    rain)
      shot "day_rain24"
      adb shell input swipe 540 1700 540 900 400; sleep 2; shot "day_rain24_scrolled"
      if tap "۶ ساعته"; then sleep 4; shot "day_rain6"; adb shell input swipe 540 1700 540 900 400; sleep 2; shot "day_rain6_scrolled"; else echo "tab not found: rain6"; fi
      if tap "رکورد امروز"; then sleep 4; shot "day_rain_record"; else echo "tab not found: rain_record"; fi
      # the city tab exists only while the organisation's list is less than 48 hours old
      if tap "لحظه‌ای شهرها"; then sleep 8; shot "day_city_rain"; else echo "city rain tab hidden (list older than 48 h)"; fi ;;
    map)
      shot "day_map"
      if tap "بارش ۲۴ ساعته"; then sleep 12; shot "day_map_rain24"; fi
      if tap "ابر"; then sleep 3; shot "day_map_cloud"; fi ;;
    phenomena)
      shot "day_phenomena"
      if tap "نقشه"; then
        sleep 3; shot "day_phenomena_map"
        # 0.14.0: double tap the map (zoom in), then a drag that must move the map, not the list
        xy=$(find "پدیده‌های جوی" last)
        if [ -n "$xy" ]; then set -- $xy; adb shell "input tap $1 $2; input tap $1 $2"; sleep 2; shot "day_phenomena_zoom"
          adb shell input swipe $1 $2 $1 $(( $2 - 250 )) 400; sleep 2; shot "day_phenomena_zoom_drag"; fi
      fi ;;
    *) shot "day_$name" ;;
  esac
  # one back from any tab returns home
  adb shell input keyevent KEYCODE_BACK; sleep 2
done
shot "day_after_back_home"
# night: the drawer (top and end) and the rain tabs
adb shell am force-stop $PKG
adb shell am start -n $ACT --ez orsi_skip_location true --es orsi_theme night
sleep 15
tap "منو" && sleep 2 && shot "night_drawer"
adb shell input swipe 600 1900 600 600 400; sleep 2; shot "night_drawer_end"
if tap "بارش" last; then sleep 12; shot "night_rain24"; if tap "رکورد امروز"; then sleep 4; shot "night_rain_record"; fi; fi
adb shell input keyevent KEYCODE_BACK; sleep 2
# 0.14.0: night colour maps (temperature is the default tab, then 24-hour rain)
tap "منو" && sleep 1
if tap "نقشهٔ هوای کشور" last; then sleep 12; shot "night_map_temp"; if tap "بارش ۲۴ ساعته"; then sleep 12; shot "night_map_rain24"; fi; fi
adb shell input keyevent KEYCODE_BACK; sleep 2

# 0.10.0 trip mode with a planned route (debug builds only honour orsi_trip): Tehran Mehrabad -> Isfahan.
# Map tiles come live from tile.openstreetmap.org; they may be missing if the runner cannot reach it.
for theme in day night; do
  adb shell am force-stop $PKG
  adb shell am start -n $ACT --ez orsi_skip_location true --es orsi_theme $theme --es orsi_trip 40754,40800
  sleep 60
  shot "${theme}_trip_map"
  if tap "فهرست"; then sleep 2; shot "${theme}_trip_list"; fi
done
ls -l shots

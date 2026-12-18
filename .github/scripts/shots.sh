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
  python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
try: root = ET.parse('ui.xml').getroot()
except Exception: sys.exit(0)
nodes = list(root.iter('node'))
hit = [n for n in nodes if want in (n.get('text'), n.get('content-desc'))] or \
      [n for n in nodes if (n.get('text') or '').startswith(want + ' ')]
if hit:
    a, b, c, d = map(int, re.findall(r'\d+', hit[0].get('bounds')))
    print((a + c) // 2, (b + d) // 2)
PY
}
tap() { local xy; xy=$(find "$1"); if [ -n "$xy" ]; then adb shell input tap $xy; sleep 2; return 0; fi; return 1; }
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
for pair in "coldest|سردترین ایستگاه کشور در حال حاضر" "warmest|گرم‌ترین ایستگاه کشور در حال حاضر" "details|جزئیات بیشتر" "map|نقشهٔ هوای کشور" "trip|سفر جاده‌ای" "rain6|بارش ۶ ساعته" "rain24|بارش ۲۴ ساعته" "rain_record|رکورد بارش امروز" "phenomena|پدیده‌های جوی" "province_temps|دمای استان‌ها" "city_rain|بارش لحظه‌ای شهرها" "about|درباره"; do
  name=${pair%%|*}; item=${pair#*|}
  tap "منو" && sleep 1
  # lower items may sit below the fold of the drawer: scroll the drawer once and retry
  if tap "$item" || { adb shell input swipe 600 1900 600 600 400; sleep 1; tap "$item"; }; then sleep 12; shot "day_$name"; else echo "drawer item not found: $name"; fi
  if [ "$name" = "rain6" ] || [ "$name" = "rain24" ]; then
    adb shell input swipe 540 1700 540 900 400; sleep 2; shot "day_${name}_scrolled"
  fi
  # 0.13.0: the colour maps (temperature is the default layer) and the phenomena map
  if [ "$name" = "map" ]; then
    if tap "بارش ۲۴ ساعته"; then sleep 12; shot "day_map_rain24"; fi
    if tap "ابر"; then sleep 3; shot "day_map_cloud"; fi
  fi
  if [ "$name" = "phenomena" ]; then
    if tap "نقشه"; then sleep 3; shot "day_phenomena_map"; fi
  fi
  adb shell input keyevent KEYCODE_BACK; sleep 2
done
# night: the drawer and the record screen
adb shell am force-stop $PKG
adb shell am start -n $ACT --ez orsi_skip_location true --es orsi_theme night
sleep 15
tap "منو" && sleep 2 && shot "night_drawer"
if tap "رکورد بارش امروز" || { adb shell input swipe 600 1900 600 600 400; sleep 1; tap "رکورد بارش امروز"; }; then sleep 12; shot "night_rain_record"; fi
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

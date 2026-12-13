# اُرسی: هواشناسی شهرهای کشور (Orsi Weather) — v0.9.1

`applicationId`: `ir.orsi.weather` · minSdk 24 · targetSdk 35 · حریم خصوصی: https://aboumansour111.github.io/tehran-weather-test/privacy.html

اپ اندروید آب‌وهوای همه ایستگاه‌های هواشناسی ایران، با رابط کاملاً فارسی و راست‌به‌چپ.

## ویژگی‌ها
- **همه ایستگاه‌ها** (حدود ۵۸۰ ایستگاه از `stationlist.php`)، گروه‌بندی بر اساس استان، جستجو با نام فارسی/انگلیسی/استان، علاقه‌مندی‌ها، به‌خاطر سپردن آخرین ایستگاه (پیش‌فرض: تهران مهرآباد ۴۰۷۵۴). فهرست همراه اپ هست (کار آفلاین در اولین اجرا) و هفته‌ای یک بار از سازمان تازه می‌شود. دمای لحظه‌ای ایستگاه‌ها در فهرست از `public.json`.
- **دمای فعلی از سازمان هواشناسی** (`weatherapi.php`). اگر برای ایستگاهی جواب ندهد، بی‌صدا از مقدار مدل خارجی استفاده می‌شود (فقط برچسب کوچک «برآورد»).
- **دو پیش‌بینی کنار هم**: «سازمان هواشناسی» (`forecast.php`، ۵ روز؛ بولتن‌های قدیمی حذف می‌شوند) و «مدل خارجی» (۷ روز، از 0.8.7 مدل مؤسسه هواشناسی نروژ؛ احتمال بارش ندارد و نمایش داده نمی‌شود) با حالت «مقایسه» روی یک مقیاس مشترک.
- نمودار دمای ۴۸ ساعت آینده (Canvas)، کاشی‌های دمای محسوس/رطوبت/باد (قطب‌نما)/دید افقی/طلوع‌وغروب/بارش.
- آسمان پویای تمام‌صفحه (گرادیان روز/شب، خورشید، ماه و ستاره، ابر، باران، برف، مه، گردوغبار، رعدوبرق) — با خاموش بودن انیمیشن‌های سیستم، تصویر ثابت.
- کش آفلاین آخرین داده سالم هر ایستگاه، کشیدن برای تازه‌سازی، MVVM، Compose/Material3، minSdk 24، مجوزهای INTERNET و ACCESS_NETWORK_STATE (دومی برای تپسل). بدون سرور، حساب کاربری یا ثبت‌نام.
- **سردترین و گرم‌ترین ایستگاه کشور در حال حاضر** (از منوی کشویی، از 0.6.0؛ از 0.8.9 از دیدبانی سازمان هواشناسی): آخرین گزارش دیدبانی (SYNOP/METAR) همهٔ ایستگاه‌ها با **یک درخواست** به `public.json` (همان پاسخی که دمای فهرست ایستگاه‌ها را می‌دهد و ۱۰ دقیقه در حافظه بین آن‌ها مشترک است)، فقط ایستگاه‌های فهرست اپ و گزارش‌های حداکثر ۳ ساعت قدیمی‌تر از تازه‌ترین گزارش. نتیجه ۳۰ دقیقه کش می‌شود و بین هر دو صفحه و نقشه مشترک است. آفلاین: آخرین نتیجه با زمان به‌روزرسانی. برچسب: «دمای دیدبانی‌شده · سازمان هواشناسی».
- **جزئیات بیشتر** (از منوی کشویی، از 0.7.0): لایه‌های ابر (پایین/میانی/بالا)، خطر رعدوبرق (از 0.8.7 فقط از نماد وضعیت مدل)، نوار ۲۴ ساعت آینده (مقدار بارش هر ساعت)، شاخص فرابنفش در آسمان صاف، نقطهٔ شبنم، فشار؛ (تندباد، دید، ارتفاع یخبندان، ساعات آفتابی، تبخیر و تعرق و خاک از 0.8.7 در مدل نیست و کاشی‌شان پنهان است)؛ و **کیفیت هوا** (از 0.8.6 از سامانه پایش کیفی هوای کشور، `aqms.doe.ir`: شاخص لحظه‌ای شهر، دستهٔ رنگی EPA، آلایندهٔ اصلی، شاخص هر آلاینده و زمان سنجش؛ اگر شهر ردیف رسمی نداشته باشد میانگین ایستگاه‌های نزدیک یا استان با برچسب). فقط هنگام باز کردن صفحه، کش ۳۰ دقیقه برای هر ایستگاه (پاسخ ملی کیفیت هوا ۲۰ دقیقه).
- **نقشهٔ ابر، بارش و رعدوبرق** (از 0.7.0؛ در 0.8.0 بازطراحی شد؛ از 0.8.9 از دیدبانی سازمان هواشناسی): مرز استان‌ها و نام شهرهای بزرگ، لایهٔ پیوستهٔ رنگی مثل رادار (جاهای صاف بی‌رنگ)، زوم با دو انگشت یا دوبار زدن، و نمایش ایستگاه‌ها و نام استان‌ها هنگام زوم. مرز استان‌ها از geoBoundaries (OpenStreetMap، مجوز ODbL). داده از همان پیمایش ملی `public.json`: ابر از ابرناکی دیدبانی‌شده (اکتا، `n`)، بارش از بارش ۶ ساعت گذشته (`rrr6`) و وضع هوای حاضر، رعدوبرق فقط از وضع هوای حاضر (`ww` ۱۷، ۲۹، ۹۱–۹۹) — مدلی و CAPE در کار نیست. زدن روی نقطه، آن ایستگاه را باز می‌کند.
- اعداد فارسی و تاریخ شمسی همه‌جا. قلم‌ها: Vazirmatn و Lalezar (OFL 1.1، متن مجوزها در `licenses/`).

## منابع داده
- IRIMO PWA JSON API (undocumented, used by webapp.irimo.ir): `https://webapp.irimo.ir/metapi/` — `stationlist.php`, `public.json`, `weatherapi.php?code=`, `forecast.php?code=`.
- Model forecast (since 0.8.7): MET Norway Locationforecast 2.0 `https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=&lon=` (CC BY 4.0, commercial use allowed). One request per station shared by home and details; identifying `User-Agent: Orsi/<version> https://github.com/Aboumansour111/tehran-weather-test`; coordinates truncated to 4 decimals; no `altitude` (stations carry no elevation, met.no then uses its own terrain model); answers cached on device (`files/weather/metno/`), never re-requested before `Expires`, revalidated with `If-Modified-Since` (304), 203 logged, 429/errors keep the saved copy and pause. Sunrise/sunset computed on the device. Named only in About; the main UI calls it «مدل خارجی».
- Open-Meteo: **not used since 0.8.9** (the app shows ads and Open-Meteo's free tier is non-commercial). The coldest/warmest sweep and the map now come from IRIMO `public.json` (one request per refresh); sea state and "this day in 10 years" were removed. `NoOpenMeteoTest` fails if any `open-meteo.com` host appears under `app/src/main` or the test fixtures.
- Air quality (since 0.8.6): Iran Department of Environment national monitoring system, public and unauthenticated, "now" index (same as the official app; formats per the open-source client ZethRise/AirCheck): `GET https://aqms.doe.ir/Home/LoadAQIMap?id=2` (stations: `T` time, `D[]` with `t` lat, `n` lon, `V` active, `S` station, `R` "province - city", `P` pollutant, `A` AQI) and `POST https://aqms.doe.ir/Home/GetAQIDataByRegion/` form `Date=<Jalali yyyy/MM/dd HH:00, ASCII digits>&type=2` (city rows: `StateName_Fa`, `Region_Fa`, `Pollutant`, `Date_Shamsi`, `AQI`, sub-indices `PM2_5`, `PM10`, `O3`, `NO2`, `SO2`, `CO`). Answers only from Iranian networks. Credited in About.

## تبلیغات (Tapsell)
از نسخه 0.8.8 بنر استاندارد 320×50 تپسل (Tapsell Plus `ir.tapsell.plus:tapsell-plus-sdk-android:2.3.3`، همان SDK اپ «حرف‌به‌حرف»، از Maven Central) در دو جای از پیش طراحی‌شده نمایش داده می‌شود: پایین صفحه اصلی و در فهرست ایستگاه‌ها (`ui/AdSlot.kt`). تبلیغ تمام‌صفحه (interstitial) و جایزه‌ای ندارد.
- تنظیمات در `ads/AdsManager.kt` → `AdsConfig`: `TAPSELL_APP_KEY` (کلید برنامه از app.tapsell.ir)، `BANNER_ZONE_ID` (شناسه زون بنر استاندارد). `ENABLED` خودکار برابر «زون خالی نیست» است؛ با `BANNER_ZONE_ID = ""` همه‌چیز خاموش است: `NoOpAdsManager`، ارتفاع صفر و SDK اصلاً مقداردهی نمی‌شود.
- پیاده‌سازی: `ads/TapsellAdsManager.kt`. SDK بعد از اولین فریم و فقط وقتی تبلیغ روشن است مقداردهی می‌شود. جای بنر تا نمایش واقعی بنر ارتفاع صفر دارد و در صورت خطا یا نبودِ تبلیغ (no-fill) جمع می‌ماند؛ هیچ فراخوانی UI را مسدود نمی‌کند و هر خطای SDK گرفته می‌شود.
- مجوزها: `ACCESS_NETWORK_STATE` (لازم برای SDK). خود SDK هنگام ادغام manifest مجوزهای عادی `WAKE_LOCK`، `ACCESS_WIFI_STATE` و `CHANGE_WIFI_STATE` را هم اضافه می‌کند (بدون درخواست از کاربر). مجوز موقعیت مکانی یا تلفن اضافه نشده.

### حریم خصوصی
تبلیغات از طریق تپسل نمایش داده می‌شود و SDK تپسل ممکن است شناسه تبلیغاتی دستگاه (Advertising ID) و اطلاعات فنی دستگاه و شبکه را برای نمایش و سنجش تبلیغ جمع‌آوری کند. مجوز `com.google.android.gms.permission.AD_ID` که SDK به‌طور پیش‌فرض اعلام می‌کند، طبق توضیح خود تپسل اختیاری است و در manifest با `tools:node="remove"` حذف شده؛ بنابراین در اندروید ۱۲ به بالا شناسه تبلیغاتی در دسترس SDK نیست (ممکن است نرخ پر شدن تبلیغ کمی کمتر شود).

Ads (English): Tapsell Plus standard banner behind `AdsManager`/`AdsConfig`; on only while `AdsConfig.BANNER_ZONE_ID` is non-empty. The Tapsell SDK may collect the advertising ID and device/network information; the SDK-declared `AD_ID` permission is removed from the merged manifest.

## نکات انتشار (بازار و مایکت)
- `applicationId` نهایی `ir.orsi.weather` است (namespace کاتلین `ir.tehranweather.test` عمداً عوض نشده) و بعد از انتشار نباید تغییر کند.
- **بیلد فروشگاه**: با push یک تگ `v*` از شاخهٔ `v0.5.0-design`، workflow `release.yml` اجرا می‌شود: تست‌ها، `assembleRelease` با R8 و کوچک‌سازی منابع، امضا با کلید ثابت (secrets: `OROSI_KEYSTORE_B64`، `OROSI_KEYSTORE_PASSWORD`، alias `orosi`، PKCS12)، تست دود روی شبیه‌ساز (همهٔ صفحه‌ها یک بار باز می‌شوند و هر `FATAL EXCEPTION` بیلد را رد می‌کند)، و پیوست `orsi-<tag>-release.apk` به pre-release همان تگ. فایل mapping در artifact `r8-mapping` برای خواندن گزارش خطا. (`workflow_dispatch` تا وقتی این فایل روی شاخهٔ پیش‌فرض نیست کار نمی‌کند.)
- debug هم با همان کلید امضا می‌شود، پس هر دو روی هم نصب می‌شوند.
- **حریم خصوصی**: متن داخل اپ در «درباره» (`ui/PrivacyText.kt`) و نسخهٔ آنلاین در `docs/privacy.html` (GitHub Pages از همین شاخه، پوشهٔ `/docs`). `PrivacyTextTest` یکسان بودن دو نسخه را چک می‌کند.
- **فروشگاه**: عنوان، توضیح کوتاه و کامل، کلیدواژه‌ها و تغییرات در `fastlane/metadata/android/fa-IR/`؛ اسکرین‌شات‌های قاب‌دار (۱۰۸۰×۱۹۲۰، زیر ۱ مگابایت) در `images/phoneScreenshots/` و بنر ۷۲۰×۲۸۸ در `images/featureGraphic.png`. ساخت دوباره: `python3 tools/store_graphics.py <پوشهٔ اسکرین‌شات‌های خام>` (اسکرین‌شات خام release روی شاخهٔ `v0.5.0-screenshots`؛ Pillow با libraqm لازم است).
- **پشتیبان keystore**: فایل `orosi.p12` و رمزش را دست‌کم در دو جای امن و جدا از هم (مثلاً مدیر رمز + فلش/دیسک رمزگذاری‌شده) نگه دارید. اگر گم شود، هیچ به‌روزرسانی‌ای در بازار و مایکت روی نسخهٔ نصب‌شدهٔ کاربران نمی‌نشیند. keystore هرگز در مخزن commit نمی‌شود.
- «نزدیک‌ترین ایستگاه» با موقعیت مکانی پیاده نشده (مجوز موقعیت اضافه نشده).

## Build
`./gradlew test lint assembleDebug` (CI: `.github/workflows/android.yml`, every push). Store build: tag push → `.github/workflows/release.yml`. Attach a debug APK to a release with the manual `release-asset.yml` workflow (inputs: tag, CI run id).

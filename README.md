# هواشناسی ایران (Iran Weather) — v0.2.0

اپ اندروید آب‌وهوای همه ایستگاه‌های هواشناسی ایران، با رابط کاملاً فارسی و راست‌به‌چپ.

## ویژگی‌ها
- **همه ایستگاه‌ها** (حدود ۵۸۰ ایستگاه از `stationlist.php`)، گروه‌بندی بر اساس استان، جستجو با نام فارسی/انگلیسی/استان، علاقه‌مندی‌ها، به‌خاطر سپردن آخرین ایستگاه (پیش‌فرض: تهران مهرآباد ۴۰۷۵۴). فهرست همراه اپ هست (کار آفلاین در اولین اجرا) و هفته‌ای یک بار از سازمان تازه می‌شود. دمای لحظه‌ای ایستگاه‌ها در فهرست از `public.json`.
- **دمای فعلی از سازمان هواشناسی** (`weatherapi.php`). اگر برای ایستگاهی جواب ندهد، بی‌صدا از مقدار مدل خارجی استفاده می‌شود (فقط برچسب کوچک «برآورد»).
- **دو پیش‌بینی کنار هم**: «سازمان هواشناسی» (`forecast.php`، ۵ روز؛ بولتن‌های قدیمی حذف می‌شوند) و «مدل خارجی» (۷ روز، از 0.8.7 مدل مؤسسه هواشناسی نروژ؛ احتمال بارش ندارد و نمایش داده نمی‌شود) با حالت «مقایسه» روی یک مقیاس مشترک.
- نمودار دمای ۴۸ ساعت آینده (Canvas)، کاشی‌های دمای محسوس/رطوبت/باد (قطب‌نما)/دید افقی/طلوع‌وغروب/بارش.
- آسمان پویای تمام‌صفحه (گرادیان روز/شب، خورشید، ماه و ستاره، ابر، باران، برف، مه، گردوغبار، رعدوبرق) — با خاموش بودن انیمیشن‌های سیستم، تصویر ثابت.
- کش آفلاین آخرین داده سالم هر ایستگاه، کشیدن برای تازه‌سازی، MVVM، Compose/Material3، minSdk 24، فقط مجوز INTERNET. بدون کلید، سرور یا ثبت‌نام.
- **سردترین و گرم‌ترین ایستگاه کشور در حال حاضر** (از منوی کشویی، از 0.6.0): دمای فعلی مدل برای همه ایستگاه‌ها با درخواست‌های چندمکانی (حداکثر ۱۰۰ ایستگاه در هر درخواست، حداکثر ۲ درخواست همزمان)، فقط هنگام باز کردن صفحه؛ نتیجه ۳۰ دقیقه کش می‌شود و بین هر دو صفحه مشترک است. آفلاین: آخرین نتیجه با زمان به‌روزرسانی.
- **جزئیات بیشتر** (از منوی کشویی، از 0.7.0): لایه‌های ابر (پایین/میانی/بالا)، خطر رعدوبرق (از 0.8.7 فقط از نماد وضعیت مدل)، نوار ۲۴ ساعت آینده (مقدار بارش هر ساعت)، شاخص فرابنفش در آسمان صاف، نقطهٔ شبنم، فشار؛ (تندباد، دید، ارتفاع یخبندان، ساعات آفتابی، تبخیر و تعرق و خاک از 0.8.7 در مدل نیست و کاشی‌شان پنهان است)؛ و **کیفیت هوا** (از 0.8.6 از سامانه پایش کیفی هوای کشور، `aqms.doe.ir`: شاخص لحظه‌ای شهر، دستهٔ رنگی EPA، آلایندهٔ اصلی، شاخص هر آلاینده و زمان سنجش؛ اگر شهر ردیف رسمی نداشته باشد میانگین ایستگاه‌های نزدیک یا استان با برچسب). فقط هنگام باز کردن صفحه، کش ۳۰ دقیقه برای هر ایستگاه (پاسخ ملی کیفیت هوا ۲۰ دقیقه).
- **دریا و این روز در ۱۰ سال گذشته** (داخل «جزئیات بیشتر»، از 0.8.0): برای ایستگاه‌های ساحلی ارتفاع، جهت و دورهٔ موج و دمای آب (برای ایستگاه‌های خشکی کارت پنهان است)؛ و برای همهٔ ایستگاه‌ها میانگین بیشینه/کمینهٔ همین روز، گرم‌ترین و سردترین سال (سال شمسی)، تعداد سال‌های بارانی، مقایسهٔ امروز با میانگین، و نمودار کوچک ده سال. تاریخچه برای هر روز تقویم فقط یک بار دریافت و ذخیره می‌شود.
- **نقشهٔ ابر، بارش و رعدوبرق** (از 0.7.0؛ در 0.8.0 بازطراحی شد): مرز استان‌ها و نام شهرهای بزرگ، لایهٔ پیوستهٔ رنگی مثل رادار (جاهای صاف بی‌رنگ)، زوم با دو انگشت یا دوبار زدن، و نمایش ایستگاه‌ها و نام استان‌ها هنگام زوم. مرز استان‌ها از geoBoundaries (OpenStreetMap، مجوز ODbL).: همهٔ ایستگاه‌ها به‌صورت نقطه روی مختصاتشان (بدون کاشی نقشه)، با سه لایه؛ از همان پیمایش ملی و کش ۳۰ دقیقه‌ای سردترین/گرم‌ترین استفاده می‌کند. زدن روی نقطه، آن ایستگاه را باز می‌کند.
- اعداد فارسی و تاریخ شمسی همه‌جا. قلم‌ها: Vazirmatn و Lalezar (OFL 1.1، متن مجوزها در `licenses/`).

## منابع داده
- IRIMO PWA JSON API (undocumented, used by webapp.irimo.ir): `https://webapp.irimo.ir/metapi/` — `stationlist.php`, `public.json`, `weatherapi.php?code=`, `forecast.php?code=`.
- Model forecast (since 0.8.7): MET Norway Locationforecast 2.0 `https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=&lon=` (CC BY 4.0, commercial use allowed). One request per station shared by home and details; identifying `User-Agent: Orsi/<version> https://github.com/Aboumansour111/tehran-weather-test`; coordinates truncated to 4 decimals; no `altitude` (stations carry no elevation, met.no then uses its own terrain model); answers cached on device (`files/weather/metno/`), never re-requested before `Expires`, revalidated with `If-Modified-Since` (304), 203 logged, 429/errors keep the saved copy and pause. Sunrise/sunset computed on the device. Named only in About; the main UI calls it «مدل خارجی».
- Open-Meteo (CC BY 4.0) still serves only: the national coldest/warmest sweep and map (`api.open-meteo.com/v1/forecast`, many points per request — must not go to met.no), sea state (`marine-api.open-meteo.com`) and "this day in 10 years" (`archive-api.open-meteo.com`). Its free tier is non-commercial — enabling ads needs a commercial plan or replacements for these three.
- Air quality (since 0.8.6): Iran Department of Environment national monitoring system, public and unauthenticated, "now" index (same as the official app; formats per the open-source client ZethRise/AirCheck): `GET https://aqms.doe.ir/Home/LoadAQIMap?id=2` (stations: `T` time, `D[]` with `t` lat, `n` lon, `V` active, `S` station, `R` "province - city", `P` pollutant, `A` AQI) and `POST https://aqms.doe.ir/Home/GetAQIDataByRegion/` form `Date=<Jalali yyyy/MM/dd HH:00, ASCII digits>&type=2` (city rows: `StateName_Fa`, `Region_Fa`, `Pollutant`, `Date_Shamsi`, `AQI`, sub-indices `PM2_5`, `PM10`, `O3`, `NO2`, `SO2`, `CO`). Answers only from Iranian networks. Credited in About.

## تبلیغات (Tapsell)
از نسخه 0.8.8 بنر استاندارد 320×50 تپسل (Tapsell Plus `ir.tapsell.plus:tapsell-plus-sdk-android:2.3.3`، همان SDK اپ «حرف‌به‌حرف»، از Maven Central) در دو جای از پیش طراحی‌شده نمایش داده می‌شود: پایین صفحه اصلی و در فهرست ایستگاه‌ها (`ui/AdSlot.kt`). تبلیغ تمام‌صفحه (interstitial) و جایزه‌ای ندارد.
- تنظیمات در `ads/AdsManager.kt` → `AdsConfig`: `TAPSELL_APP_KEY` (کلید برنامه از app.tapsell.ir)، `BANNER_ZONE_ID` (شناسه زون بنر استاندارد). `ENABLED` خودکار برابر «زون خالی نیست» است؛ با `BANNER_ZONE_ID = ""` همه‌چیز خاموش است: `NoOpAdsManager`، ارتفاع صفر و SDK اصلاً مقداردهی نمی‌شود.
- پیاده‌سازی: `ads/TapsellAdsManager.kt`. SDK بعد از اولین فریم و فقط وقتی تبلیغ روشن است مقداردهی می‌شود. جای بنر تا نمایش واقعی بنر ارتفاع صفر دارد و در صورت خطا یا نبودِ تبلیغ (no-fill) جمع می‌ماند؛ هیچ فراخوانی UI را مسدود نمی‌کند و هر خطای SDK گرفته می‌شود.
- مجوزها: `ACCESS_NETWORK_STATE` (لازم برای SDK). خود SDK هنگام ادغام manifest مجوزهای عادی `WAKE_LOCK`، `ACCESS_WIFI_STATE` و `CHANGE_WIFI_STATE` را هم اضافه می‌کند (بدون درخواست از کاربر). مجوز موقعیت مکانی یا تلفن اضافه نشده.

### حریم خصوصی
تبلیغات از طریق تپسل نمایش داده می‌شود و SDK تپسل ممکن است شناسه تبلیغاتی دستگاه (Advertising ID) و اطلاعات فنی دستگاه و شبکه را برای نمایش و سنجش تبلیغ جمع‌آوری کند. مجوز `com.google.android.gms.permission.AD_ID` که SDK به‌طور پیش‌فرض اعلام می‌کند، طبق توضیح خود تپسل اختیاری است و در manifest با `tools:node="remove"` حذف شده؛ بنابراین در اندروید ۱۲ به بالا شناسه تبلیغاتی در دسترس SDK نیست (ممکن است نرخ پر شدن تبلیغ کمی کمتر شود).

Ads (English): Tapsell Plus standard banner behind `AdsManager`/`AdsConfig`; on only while `AdsConfig.BANNER_ZONE_ID` is non-empty. The Tapsell SDK may collect the advertising ID and device/network information; the SDK-declared `AD_ID` permission is removed from the merged manifest.

## نکات انتشار
- `applicationId` فعلاً `ir.tehranweather.test` است و **باید قبل از انتشار نهایی شود** (بعد از انتشار قابل تغییر نیست).
- امضای release هنوز تنظیم نشده؛ CI نسخه debug می‌سازد.
- «نزدیک‌ترین ایستگاه» با موقعیت مکانی هنوز پیاده نشده (مجوز موقعیت اضافه نشده).

## Build
`./gradlew test lint assembleDebug` (CI: `.github/workflows/android.yml`). Attach an APK to a release with the manual `release-asset.yml` workflow (inputs: tag, CI run id).

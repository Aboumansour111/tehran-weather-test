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

## تبلیغات (بعداً)
هیچ SDK تبلیغاتی اضافه نشده. جای بنرها از قبل طراحی شده: `ui/AdSlot.kt` (پایین صفحه اصلی و در فهرست ایستگاه‌ها) که تا `AdsConfig.ENABLED = false` است ارتفاع صفر دارد. رابط `ads/AdsManager` با پیاده‌سازی `NoOpAdsManager` آماده است تا Tapsell (مثل اپ «حرف‌به‌حرف») بعداً با پیاده‌سازی همین رابط و روشن کردن پرچم وصل شود.

## نکات انتشار
- `applicationId` فعلاً `ir.tehranweather.test` است و **باید قبل از انتشار نهایی شود** (بعد از انتشار قابل تغییر نیست).
- امضای release هنوز تنظیم نشده؛ CI نسخه debug می‌سازد.
- «نزدیک‌ترین ایستگاه» با موقعیت مکانی هنوز پیاده نشده (مجوز موقعیت اضافه نشده).

## Build
`./gradlew test lint assembleDebug` (CI: `.github/workflows/android.yml`). Attach an APK to a release with the manual `release-asset.yml` workflow (inputs: tag, CI run id).

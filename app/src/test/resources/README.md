# Test samples (all real responses, captured 2026-12-10)

- `irimo_api_weatherapi_40754.json`, `irimo_api_forecast_40754.json`: `webapp.irimo.ir/metapi/weatherapi.php?code=40754` and `forecast.php?code=40754` (Tehran Mehrabad).
- `stationlist_sample.json`: 4 rows copied unchanged from `stationlist.php` (incl. the one malformed row, id 18719).
- `public_sample.json`: 3 rows copied unchanged from `public.json`.

## Model forecast (0.8.7)
- `metno_complete_tehran.json`: `GET https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=35.6892&lon=51.389`
  (MET Norway, CC BY 4.0), fetched 2026-12-13 07:31 UTC with `User-Agent: Orsi/0.8.7 https://github.com/Aboumansour111/tehran-weather-test`,
  saved byte-for-byte (meta.updated_at 2026-12-13T07:16:11Z; 92 steps, hourly 07:00Z 13 Dec – 00:00Z 16 Dec, then 6-hourly to 22 Dec).

## Air quality (0.8.6)
The national air-quality network (`aqms.doe.ir`) answers only from Iranian networks, so CI cannot capture live answers.
These two files are the fixtures of the open-source client ZethRise/AirCheck (MIT, `app/src/test/java/com/aircheck/data/ParsersTest.kt`), copied unchanged:
- `doe_map_sample.json`: `GET https://aqms.doe.ir/Home/LoadAQIMap?id=2` ("now" index): `{"T": time, "D": [{t: lat, n: lon, V: active, S: station, R: "province - city", P: pollutant, A: AQI}]}`.
- `doe_region_sample.json`: `POST https://aqms.doe.ir/Home/GetAQIDataByRegion/` with `Date=1405/07/11 07:00&type=2`: `{"Data": [{StateName_Fa, Region_Fa, Pollutant, Date_Shamsi, AQI, CO, O3, NO2, SO2, PM2_5, PM10}]}` (pollutant values are sub-indices).

## National observations (0.8.9)
- `public_extremes_sample.json`: 10 rows copied unchanged from `https://webapp.irimo.ir/metapi/public.json`, fetched 2026-12-13 ~08:30 UTC (reports of 08:00 Tehran):
  stations 40733, 40754, 99375, 40702, 40781, 99370, 19998 (fresh, in the app's list), 19886 (not in the list), 18720 (a 01:00 report, 7 h old) and 99686 (no temperature).
  The `weather` field is IRIMO's `weather_id` (same as `weatherapi.php`): 1 صاف, 2 کمی ابری, 3 قسمتی ابری, 4 نیمه ابری, 5 ابری, 17 وزش باد, 20 غبار آلود, 24 دمه, 31 بارش باران (checked one station each against `weatherapi.php` the same morning).

## Observed precipitation (0.11.0)
- `public_rain_sample.json`: 9 rows from `https://webapp.irimo.ir/metapi/public.json`, fetched 2026-12-17 ~19:20 Tehran (reports of 19:00 Tehran = 15:30 UTC),
  trimmed to the fields the rain screens read (`wmo_code`, `local_station`, `local_province`, `data_time`, `data_time_text`, `rrr6`, `rrr24`, `t`, `record_source`); values unchanged.
  Stations 18221, 99268, 40797, 40800, 99276, 40754, 99370, 40719 (fresh) and 17913 (a 2022 report without amounts).

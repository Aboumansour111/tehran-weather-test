# Test samples (all real responses, captured 2026-12-10)

- `irimo_api_weatherapi_40754.json`, `irimo_api_forecast_40754.json`: `webapp.irimo.ir/metapi/weatherapi.php?code=40754` and `forecast.php?code=40754` (Tehran Mehrabad).
- `stationlist_sample.json`: 4 rows copied unchanged from `stationlist.php` (incl. the one malformed row, id 18719).
- `public_sample.json`: 3 rows copied unchanged from `public.json`.
- `open_meteo_sample.json`: older external-model response (current + daily).
- `open_meteo_full_sample.json`: external-model response of the app's current URL (current, 48 hourly, 7 daily, sunrise/sunset) for 35.693,51.309.
- `open_meteo_precip_sample.json`: external-model response of the 0.5.0 URL (adds hourly precipitation, daily precipitation_sum and snowfall_sum) for Rasht 37.2808,49.5832, captured 2026-12-10.

## Air quality (0.8.6)
The national air-quality network (`aqms.doe.ir`) answers only from Iranian networks, so CI cannot capture live answers.
These two files are the fixtures of the open-source client ZethRise/AirCheck (MIT, `app/src/test/java/com/aircheck/data/ParsersTest.kt`), copied unchanged:
- `doe_map_sample.json`: `GET https://aqms.doe.ir/Home/LoadAQIMap?id=2` ("now" index): `{"T": time, "D": [{t: lat, n: lon, V: active, S: station, R: "province - city", P: pollutant, A: AQI}]}`.
- `doe_region_sample.json`: `POST https://aqms.doe.ir/Home/GetAQIDataByRegion/` with `Date=1405/07/11 07:00&type=2`: `{"Data": [{StateName_Fa, Region_Fa, Pollutant, Date_Shamsi, AQI, CO, O3, NO2, SO2, PM2_5, PM10}]}` (pollutant values are sub-indices).

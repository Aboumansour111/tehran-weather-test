# Test samples (all real responses, captured 2026-12-10)

- `irimo_api_weatherapi_40754.json`, `irimo_api_forecast_40754.json`: `webapp.irimo.ir/metapi/weatherapi.php?code=40754` and `forecast.php?code=40754` (Tehran Mehrabad).
- `stationlist_sample.json`: 4 rows copied unchanged from `stationlist.php` (incl. the one malformed row, id 18719).
- `public_sample.json`: 3 rows copied unchanged from `public.json`.
- `open_meteo_sample.json`: older external-model response (current + daily).
- `open_meteo_full_sample.json`: external-model response of the app's current URL (current, 48 hourly, 7 daily, sunrise/sunset) for 35.693,51.309.
- `open_meteo_precip_sample.json`: external-model response of the 0.5.0 URL (adds hourly precipitation, daily precipitation_sum and snowfall_sum) for Rasht 37.2808,49.5832, captured 2026-12-10.

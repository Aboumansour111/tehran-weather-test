# Test samples

- `irimo_1639_sample.html`, `irimo_1639_nodata_sample.html`: **real** HTML captures of the irimo.ir Tehran station page
  (`index.php?module=web_directory&wd_id=701&id=1639`), copied unchanged from the public test fixtures of
  https://github.com/sepehr071/iran-weather-mcp (`tests/fixtures/tehran.html`, `tests/fixtures/tehran_nodata.html`).
  irimo.ir itself was not reachable from the build environment (it answers only Iranian IPs). Only the page HTML is used;
  no code from that project is copied (its license is non-commercial).
- `open_meteo_sample.json`: a real response of the app's Open-Meteo URL, captured on 2026-12-10.
- `irimo_api_weatherapi_40754.json`, `irimo_api_forecast_40754.json`: **real** responses of IRIMO's PWA JSON API
  (`https://webapp.irimo.ir/metapi/weatherapi.php?code=40754` and `forecast.php?code=40754`, Tehran Mehrabad),
  captured on 2026-12-10. The API is undocumented (found in webapp.irimo.ir's JS bundle) and answers outside Iran too.

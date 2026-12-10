# Test samples

- `irimo_1639_sample.html`, `irimo_1639_nodata_sample.html`: **real** HTML captures of the irimo.ir Tehran station page
  (`index.php?module=web_directory&wd_id=701&id=1639`), copied unchanged from the public test fixtures of
  https://github.com/sepehr071/iran-weather-mcp (`tests/fixtures/tehran.html`, `tests/fixtures/tehran_nodata.html`).
  irimo.ir itself was not reachable from the build environment (it answers only Iranian IPs). Only the page HTML is used;
  no code from that project is copied (its license is non-commercial).
- `open_meteo_sample.json`: a real response of the app's Open-Meteo URL, captured on 2026-12-10.

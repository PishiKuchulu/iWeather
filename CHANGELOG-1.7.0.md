# 1.7.0 (versionCode 8) — build/lint/unit verified, device verification pending

## Fixed
- Cached data is aged to the current hour and day; yesterday's cache no longer shows as "today".
- Rain showers (WMO 80-82) no longer raise a snow alert.
- Changing the morning brief hour now takes effect.
- Returning to the app did not refetch (now refreshes on resume and reconnect after 15 minutes).
- A failed city load now shows an error with Retry instead of silently keeping the old city.
- "My location" can no longer overwrite a city picked while it was still resolving.
- With animations off, thunderstorm scenes no longer keep a static white flash veil.
- Negative temperatures keep the minus sign on the correct side in Persian.

## Added
Pull to refresh; reorder/hide home cards; today summary; 2-hour precipitation; multi-metric hourly chart
with detail sheet; wind compass; advanced metrics; AQI forecast, dominant pollutant, pollen, AOD;
golden/blue hour and moonrise/moonset; parts of day; swipe between cities; offline Iranian city search,
recent searches, rename, undo delete; separate notification channels; evening brief; widget and
notification deep links; Quick Settings tile; app shortcuts; system theme; reduced motion; respects
system animation-off and Battery Saver; widget refresh interval and Wi-Fi only; backup/restore.

## Changed
Requests send coordinates rounded to 2 decimals and retry once. New permission: ACCESS_NETWORK_STATE.
No new Gradle dependencies.

## P0 gap closures (Packs 1–3b, build/test verified, device pending)
Data layer: DAT-01 provider interface; DAT-07 fetch time/source/time zone stored with the
dataset; DAT-08 per-section TTLs (15/60/180/60 min); DAT-09 nullable metrics end to end,
missing data hidden or "—", never invented; DAT-10 exponential backoff with jitter, 429 +
Retry-After honoured, in-flight request de-duplication per city.
Home: CUR-02 feels-like with reason (wind/humidity/sun); CUR-05 city-local clock with both
Jalali and Gregorian dates; CUR-08 active-alert banner at the top; CUR-12 horizontal city
pager with page indicator.
Alerts/cities: ALR-09 notification tap deep-links to the right city and section; LOC-06
explicit default city (marker, opens on it, delete/Undo consistent).
Settings: SET-03 Android 13+ per-app language via LocaleManager (no AppCompat); SET-04
primary calendar, digit script and 12/24h independent of language; SET-10 About with data
attribution, licences, privacy summary and version.
Design: DSG-02 adaptive hero scrim; DSG-05 edge-to-edge with safe insets; DSG-06 adaptive
width classes (single/two-column, content measure); DSG-08 explicit skeleton/no-data/
error/offline/stale states per section.
Behaviour: BHV-01 first launch offers location or search, no invented city; BHV-09
provider-anchored city clock in the city's real zone (DST, midnight rollover); BHV-10 city,
scroll, tab and search survive rotation/process death; BHV-11 refetch after moving ~5 km;
BHV-12 layered Back handling; BHV-15 extreme values and long names cannot break layout.
Widgets/security/performance/tests: WDG-05 per-widget city, responsive sizes, picker
preview; WDG-07 refresh action, real data timestamp, stale/offline states; SEC-01 network
security config (cleartext refused everywhere); PRF-02 allocation-free particle draw loop;
ENG-03 unit tests expanded to 94, all green.
Still open P0: DAT-06 (Room), ENG-01 (Hilt/Room/DataStore), MAP-04 (no map/radar yet),
DSG-07 (no bundled Vazirmatn), ENG-02 (targetSdk 35), PRF-01 (no baseline profile, cold
start not measured), ENG-06 (manual device matrix not run).

## Baseline fixes (first compile)
- `app/gradle.lockfile` gained the missing androidTest lock state (strict locking had
  rejected the first build; no dependency versions changed).
- `IranCities.search` ranking: exact match > prefix > substring.
- Verification: clean `testDebugUnitTest lintDebug assembleDebug assembleRelease` —
  BUILD SUCCESSFUL, 94 unit tests green, lint 0 errors (49 warnings). Device checks
  still owed; see TEST_REPORT.md.

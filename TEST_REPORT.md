# Test report for 1.7.0

Status: build/lint/unit verified locally. **Not device-verified** — no emulator or
physical device run has happened yet.

## Commands run

Baseline (first compile of the uploaded 1.7.0 source):

    ./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease

First run FAILED before compiling: strict dependency locking rejected the build
because `app/gradle.lockfile` had no lock state for the androidTest
configurations. Fix: lockfile regenerated once with `--write-locks` to add the
androidTest lock state (no version changes). Second baseline fix:
`IranCities.search` ranking made exact > prefix > substring. After that the
baseline was BUILD SUCCESSFUL.

Then, after each implementation pack (Packs 1–3b, P0 gap closures), the same
command set was re-run green. Unit test count grew pack by pack:
31 → 44 → 50 → 81 → 94.

Final clean verification (2026-12-22):

    ./gradlew clean testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain

Result, verbatim:

    BUILD SUCCESSFUL in 10m 37s
    100 actionable tasks: 97 executed, 3 up-to-date

- Unit tests: **94 tests, 0 failures, 0 errors, 0 skipped** (12 classes:
  BackupTest 6, FmtTest 12, InsightsTest 9, NewLogicTest 9, Pack1LogicTest 13,
  Pack2LogicTest 6, Pack3LogicTest 10, Pack3bLogicTest 13,
  PersianCalendarTest 6, StoresAndWorkersTest 6, WeatherApiParseTest 3,
  WmoInfoTest 1).
- Lint (lintDebug): **0 errors, 49 warnings**.
- APKs: debug 18,080,033 B; release (unsigned, R8) 2,231,312 B.
- `app/gradle.lockfile` unchanged by the clean run (SHA-256
  a27e83b911847207a9a7a208ec98d0c078a44768d168259a450e52de8dbb3596 before and
  after; no `--write-locks` — strict locking passes as-is).

## Live API checks

- Open-Meteo air-quality endpoint called live: verified, including pollen
  fields returning null for Tehran (pollen card correctly stays hidden there).
- Open-Meteo forecast endpoint: live call was blocked by the sandbox's
  shared-IP daily quota, so the new forecast parameters are **unverified
  against the live API**; parsing is covered by unit tests with fixtures.

## Earlier manual checks (pre-build)

- Manual code review and script checks of bracket balance, imports and member names.
- Moonrise/moonset interpolation compared in Python with a 5-minute brute force (same underlying
  formula, so this checks the port of the root finding, not astronomical accuracy).

## Device checks still owed

None of these have been run; they need a real device (or emulator):

- Persian RTL layout end to end; font size 200% without clipping.
- Offline start with an old cache (stale labelling, age banner).
- Location permission denied twice (permanent-denial path).
- Changing the morning/evening brief hour takes effect.
- Widget tap deep-link and widget resize (responsive layout, refresh, stale state).
- Quick Settings tile.
- Settings/cities export and import round-trip.
- Release (R8) build runtime behaviour.
- City pager swipe feel and page indicator.
- Per-app language on Android 13+ (system Settings ↔ in-app choice sync).

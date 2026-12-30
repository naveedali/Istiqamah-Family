# Istiqamah Family

Kotlin Multiplatform app (Android + iOS, shared Compose Multiplatform UI) for parents to track
each child's Salah, Quran and Seerah, with stars, lanterns and a parent-PIN kid mode ("Little Lanterns").

## Milestone 1 (this code)

- First-run setup: city (by name, no GPS), 4-digit parent PIN, up to 6 children with age bands and tracks
- Family dashboard: next prayer, per-child prayer chips with one-tap status, star balances, approvals banner
- My Today kid mode: weekly lanterns, intention card, prayer tiles, praise then stars, PIN to leave
- Approve requests: children aged 10+ can log their own prayers; stars arrive on approval
- Star ledger with the 30-star daily cap; missed prayers never cost stars
- Offline prayer times (adhan2) for about 170,000 bundled cities, towns and villages

Later milestones: Quran hifz tracker, Seerah library, rewards shop, weekly report, notifications.

## Support the app

Three optional tips (`support_small`, `support_medium`, `support_large`), for parents only and behind the PIN:
Play Billing on Android, StoreKit 2 on iOS (`iosApp/iosApp/StoreKitTips.swift`). The dashboard reminder's timing
is in `SupportTiming`. Until the products exist in both stores, the screen says tips aren't available yet.

## Stack

Kotlin 2.5.0 · Compose Multiplatform 1.13.0 · AGP 9.5.3 · Gradle 9.9.4 · Room KMP 2.8.5 (bundled SQLite)
· Koin 4.2 · Navigation Compose 2.10 · kotlinx-datetime 0.9 · adhan2 0.0.7

## Layout

- `shared/` all app code: `domain/` (rules), `data/` (Room + repository), `prayer/`, `ui/`, `di/`
- `androidApp/` Android application shell
- `iosApp/` Xcode project that embeds the `Shared` framework
- `shared/src/commonTest`, `shared/src/jvmTest` unit and Room tests (run on the JVM, no emulator)

## Build

Requirements: JDK 17+, Android SDK 36, Xcode 16 or newer for iOS.

```sh
./gradlew :shared:jvmTest               # domain + database tests
./gradlew :androidApp:installDebug      # build and install on a device or emulator
open iosApp/iosApp.xcodeproj            # then Run; set your team in iosApp/Configuration/Config.xcconfig for a device
```

Fonts: Nunito, SIL Open Font License (see `licenses/Nunito-OFL.txt`).

City data: [GeoNames](https://www.geonames.org), CC BY 4.0 (see `licenses/GeoNames.txt`). `tools/cities/build_cities.py`
rebuilds the list and explains its format.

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

## Settings and backup

Behind the PIN, parents can edit, add or remove children, change the city, the Asr time, the PIN and the star
values (`StarValue`). New star values and prayer targets only count from the day they change (`star_values` and
`past_target` tables).

Asr can start at the later Hanafi time or the earlier time of the other schools (`AsrTime`). Setup preselects
Hanafi; families and backups from before the choice existed keep the earlier time.

A backup is one JSON file holding every table (`Backup.kt`), saved and opened with the phone's own file screens.
It never contains the PIN. It carries the database version, and an app older than the file refuses it. When you
add a table, add it to `Backup`, `BackupDao` and `BackupRepository`; when you add a column, give it a default
value so older files still open.

## Coaching for parents ("Be their friend")

Helps parents invite and encourage rather than force. Three pages open first-run setup; 12 one-minute lessons
(`composeResources/files/coaching/`, drafts until a teacher sets `reviewed`) are offered one a day on the dashboard;
and marking a prayer missed suggests kind words, once a day. `TipPlanner` (`domain/Coaching.kt`) plans the tip
notifications: three a week by default, changed in Reminders. Tips never name a child, because a child may be holding
the phone. Which lessons were read is kept in the settings store and in backups.

## Prophet quizzes

26 quizzes of five questions (`composeResources/files/quizzes/`, drafts until a teacher sets `reviewed`): 18 about the
other prophets named in the Quran, and one for each Seerah unit. Children play them in kid mode, where a wrong answer
only means trying again; parents see the answers and sources, from the Seerah screen. A question is a `CHOICE` (the
right answer comes first in the file), `TRUE_FALSE`, or `ORDER` (listed in the right order); the app mixes them up.
Finishing a quiz earns stars once. A quiz's `id` is saved with the child's progress, so never change it.

## Opening Seerah stories in phases

Release builds only show the stories in `SeerahRelease.OPEN_STORIES` (`domain/Seerah.kt`); debug builds show all 40, for
review. To open more, raise the last number there. Counts and "next story" follow the open stories. A unit's tree and
badge still need every story of the unit, so nothing a child has earned goes away when more stories open.

## Languages

English and Urdu. The app follows the phone's language until a parent picks one on the first screen or in Settings.

- Screen text is written in English in the code, inside `t("…")`, `plural(…)` or `msg("…")` (`i18n/Text.kt`). The
  Urdu for each one is in `i18n/UrduText.kt`; surah, city and country names are in `i18n/UrduNames.kt`.
- Duas, prayer steps and Seerah stories have one file per language: `composeResources/files/{duas,salah,seerah,coaching,quizzes}/`.
- `TranslationsTest` fails when a text has no Urdu, when a placeholder is lost, or when the Urdu content no longer
  has the same lessons, steps and Arabic as the English.
- To add a language, add it to `Language` in `i18n/AppLanguage.kt` with its text table, names and five content files.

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

Fonts, both under the SIL Open Font License: Nunito (`licenses/Nunito-OFL.txt`) and Noto Nastaliq Urdu
(`licenses/NotoNastaliqUrdu-OFL.txt`). The Nastaliq file is changed in one way: the ﷺ sign (U+FDFA) is drawn at 55% of
its size, because the original is taller than a line and ran into the lines around it.

City data: [GeoNames](https://www.geonames.org), CC BY 4.0 (see `licenses/GeoNames.txt`). `tools/cities/build_cities.py`
rebuilds the list and explains its format.

## Release to Google Play

1. Once only: run `tools/release/create-upload-key.sh`. It asks you for a password and puts the upload key and
   `keystore.properties` in `~/.istiqamah-signing`, outside the repository. Back up that folder and the password.
2. Raise `versionCode` in `androidApp/build.gradle.kts`: Play refuses a number it has already seen.
3. Run `./gradlew :shared:jvmTest :androidApp:bundleRelease`.
4. Upload `androidApp/build/outputs/bundle/release/androidApp-release.aab` in Play Console.

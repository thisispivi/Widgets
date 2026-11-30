<div align="center">
  <div style="display: flex; padding-block: 40px; margin-bottom: 20px; background-color: #1f1f1f">
    <img alt="Pivi Widgets icon" src="./logos/logo.svg" height="75">
  </div>
</div>

# Pivi Widgets

A native Android app that hosts home-screen widgets for one Samsung Galaxy
phone. The first widget is a 6×6 frosted-glass dashboard: date and time,
weather, a light switch, a month calendar with each day's events, and today's
activity, all tappable from the home screen.

![Kotlin](https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white) ![Android](https://img.shields.io/badge/android-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/jetpack_compose-4285F4.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white) ![Gradle](https://img.shields.io/badge/gradle-02303A.svg?style=for-the-badge&logo=gradle&logoColor=white) ![Material 3](https://img.shields.io/badge/material_3-757575.svg?style=for-the-badge&logo=materialdesign&logoColor=white) ![Philips Hue](https://img.shields.io/badge/philips_hue-0065D3.svg?style=for-the-badge&logo=philipshue&logoColor=white) ![GitHub Actions](https://img.shields.io/badge/github_actions-2088FF.svg?style=for-the-badge&logo=githubactions&logoColor=white)

The [user guide](./docs/GUIDE.md) covers installing the app, the permissions
it asks for, and setting up each widget section.

## Tech Stack

- **UI**: Jetpack Compose with Material 3 and dynamic color for the app; Jetpack
  Glance for the widgets.
- **Architecture**: UI and data layers with unidirectional data flow, Hilt for
  dependency injection, and `app` / `feature` / `core` modules on the Now in
  Android model.
- **Data**: Open-Meteo (Ktor and kotlinx.serialization), `CalendarContract`,
  the Samsung Health Data SDK, Health Connect, the Hue Bridge local API, and
  Preferences DataStore.
- **Background work**: WorkManager for refresh.
- **Build system**: Gradle with Kotlin DSL, a version catalog, and convention
  plugins in `build-logic`.
- **Quality**: Spotless with ktfmt, detekt, Android Lint at zero warnings, and
  JUnit, Turbine, Robolectric and Glance tests.

## Features

Status: 2.2. Every section works on any phone; health reads Samsung Health when
the build has its SDK and Health Connect otherwise ([guide](./docs/GUIDE.md#health)).

### Dashboard widget (6×6, resizable to 4×5)

- **Header**: the date and a ticking clock (tap for the clock app), the current
  weather where you are, with today's high, low and chance of rain (tap for Samsung Weather),
  and a light switch.
- **Calendar**: a month grid in Google Calendar's style: up to four events per
  day as chips in their calendar's color, the neighbouring months' days dimmed,
  from every calendar synced on the phone. Page months with the arrows; tap a
  day to open it in Google Calendar.
- **Health**: today's steps, active time and calories from Samsung Health or
  Health Connect, as settings choose (see the [guide](./docs/GUIDE.md#health)).

### More widgets

Each block also comes as its own widget: **Clock and weather** (4×2),
**Weather** (2×2, more from 4×2), **Month** (4×4), **Agenda** for the coming
week (4×3), **Activity** (4×1), a 1×1 **Light switch**, and **Gmail** (4×3):
the inboxes of every linked Google account in one list, each mail marked with
the receiving account's picture and readable whole in the app
([setup](./docs/GUIDE.md#mail)). Every widget can be
customized on its own: theme, accent, opacity, font, text size, corners and
which blocks it shows.

### The app

A showcase of the widgets, on frosted glass over an aurora of the wallpaper's
colors, with large headers and a floating tab bar:

- **Widgets**: every widget with its live preview, its size and what it
  shows; add it to the home screen from there, or customize each copy you
  placed.
- **Accounts**: each source the widgets read (weather place, calendar access,
  the health app, the Hue Bridge) with its status and the button that links
  or unlinks it.
- **Settings**: the weather location, the calendars, public holidays, the
  light, the health source, the temperature unit and the first day of the
  week, plus "refresh everything now", the version and the guide.

## Getting Started

You need Android Studio (or JDK 21 and the Android SDK) and a phone running
Android 13 or later.

```bash
git clone https://github.com/thisispivi/Widgets.git pivi-widgets
cd pivi-widgets
./gradlew installDebug
```

The first build also points git at the repository hooks in `.githooks/`.

## Development checks

```bash
./gradlew check assembleDebug
```

`check` runs the Spotless format check, detekt, Android Lint (warnings are
errors) and every unit test. `./gradlew spotlessApply` fixes formatting.

## Versioning and releases

The version is `versionName` in `gradle.properties`. When a change to it lands
on `main` and CI passes, the Release workflow builds the signed APK, tags
`v<versionName>`, and publishes a GitHub release with the APK attached. The
rules for choosing the bump are in [AGENTS.md](./AGENTS.md).

## Documentation

- [User guide](./docs/GUIDE.md): install, permissions, widgets, per-section
  setup.
- [Architecture](./ARCHITECTURE.md): the modules and which way dependencies
  run.
- [Coding guidelines](./CODING_GUIDELINES.md): how the code is written.
- [Agent instructions](./AGENTS.md): verification, versioning, and commits.

## Project Structure

```
app/                 Application, MainActivity, gallery, accounts, widgets
build-logic/         Gradle convention plugins
core/                model, common, designsystem, datastore, testing
feature/             weather, calendar, health, smarthome, mail
config/detekt/       detekt overrides
docs/                The user guide
```

## Credits

Weather data by [Open-Meteo](https://open-meteo.com/) (CC BY 4.0). Weather, health
and light pictures are [Fluent Emoji Flat](https://github.com/microsoft/fluentui-emoji)
(MIT); controls use [Material Symbols](https://fonts.google.com/icons) (Apache 2.0).

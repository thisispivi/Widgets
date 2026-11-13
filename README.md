<div align="center">
  <div style="display: flex; padding-block: 40px; margin-bottom: 20px; background-color: #1f1f1f">
    <img alt="Pivi Widgets icon" src="./logos/logo.svg" height="75">
  </div>
</div>

# Pivi Widgets

A native Android app that hosts home-screen widgets for one Samsung Galaxy
phone. The first widget is a 6×6 dashboard: date and time, weather, a light
switch, a month calendar, the next alarms, and today's activity, all tappable
from the home screen.

![Kotlin](https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white) ![Android](https://img.shields.io/badge/android-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/jetpack_compose-4285F4.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white) ![Gradle](https://img.shields.io/badge/gradle-02303A.svg?style=for-the-badge&logo=gradle&logoColor=white) ![Material 3](https://img.shields.io/badge/material_3-757575.svg?style=for-the-badge&logo=materialdesign&logoColor=white) ![Google Home](https://img.shields.io/badge/google_home-4285F4.svg?style=for-the-badge&logo=googlehome&logoColor=white) ![GitHub Actions](https://img.shields.io/badge/github_actions-2088FF.svg?style=for-the-badge&logo=githubactions&logoColor=white)

The [user guide](./docs/GUIDE.md) covers installing the app, the permissions
it asks for, and setting up each widget section.

## Tech Stack

- **UI**: Jetpack Compose with Material 3 and dynamic color for the app; Jetpack
  Glance for the widgets.
- **Architecture**: UI and data layers with unidirectional data flow, Hilt for
  dependency injection, and `app` / `feature` / `core` modules on the Now in
  Android model.
- **Data**: Open-Meteo (Ktor and kotlinx.serialization), `CalendarContract`,
  Health Connect, the Google Home APIs, Room, and Preferences DataStore.
- **Background work**: WorkManager for refresh, `AlarmManager.setAlarmClock`
  for alarms.
- **Build system**: Gradle with Kotlin DSL, a version catalog, and convention
  plugins in `build-logic`.
- **Quality**: Spotless with ktfmt, detekt, Android Lint at zero warnings, and
  JUnit, Turbine, Robolectric and Glance tests.

## Features

Status: 1.0. Every section works; the light needs the Google Home APIs SDK in the
build ([setup](./docs/SETUP-HOME-APIS.md)).

### Dashboard widget (6×6, resizable to 4×5)

- **Header**: the date and a ticking clock (tap for the clock app), current
  weather with today's high and low (tap for Samsung Weather), and a light
  switch.
- **Hourly strip**: the next eight hours of weather.
- **Tomorrow**: morning and afternoon, each with its dominant condition and
  temperature range.
- **Calendar**: a month grid with a dot on every day that has events, from
  every calendar synced on the phone. Page months with `‹ ›`; tap a day to
  open it in Google Calendar.
- **Alarms**: the next three alarms, each with its own switch. The app owns its
  alarms: they ring with a full-screen alarm, snooze, and survive reboots.
- **Health**: today's steps, active time and calories from Health Connect,
  which Samsung Health feeds.

### The app

- A setup screen that lists what each section still needs and fixes it in one
  tap.
- Settings for the weather location, the calendars to count, the light to
  control, the temperature unit, and the first day of the week.
- An alarm list and editor.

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
- [Home APIs setup](./docs/SETUP-HOME-APIS.md): the SDK, the OAuth client, and
  the light's limits.
- [Architecture](./ARCHITECTURE.md): the modules and which way dependencies
  run.
- [Coding guidelines](./CODING_GUIDELINES.md): how the code is written.
- [Agent instructions](./AGENTS.md): verification, versioning, and commits.

## Project Structure

```
app/                 Application, MainActivity, onboarding, widgets
build-logic/         Gradle convention plugins
core/                model, common, designsystem, datastore, testing
feature/             weather, calendar, health, alarms, smarthome
config/detekt/       detekt overrides
docs/                The user guide
```

## Credits

Weather data by [Open-Meteo](https://open-meteo.com/) (CC BY 4.0).

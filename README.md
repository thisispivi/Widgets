<div align="center">
  <img alt="Pivi Widgets banner" src="./logos/Widgets.png" width="100%">
</div>

# [Pivi Widgets](https://github.com/thisispivi/Widgets/releases/latest)

Pivi Widgets puts your clock, weather, calendar, activity and Philips Hue lights
on the Android home screen. Use the combined dashboard or individual widgets,
and give each copy its own theme, colors, layout and typography.

Built with Kotlin, Jetpack Compose and Jetpack Glance for Android 13 and later.

![Kotlin](https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white) ![Android](https://img.shields.io/badge/android-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/jetpack_compose-4285F4.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white) ![Jetpack Glance](https://img.shields.io/badge/jetpack_glance-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white) ![Material 3](https://img.shields.io/badge/material_3-757575.svg?style=for-the-badge&logo=materialdesign&logoColor=white) ![Hilt](https://img.shields.io/badge/hilt-34A853.svg?style=for-the-badge&logo=android&logoColor=white) ![Ktor](https://img.shields.io/badge/ktor-087CFA.svg?style=for-the-badge&logo=ktor&logoColor=white) ![Gradle](https://img.shields.io/badge/gradle-02303A.svg?style=for-the-badge&logo=gradle&logoColor=white) ![detekt](https://img.shields.io/badge/detekt-8E44AD.svg?style=for-the-badge) ![Open-Meteo](https://img.shields.io/badge/open--meteo-FF8800.svg?style=for-the-badge) ![Philips Hue](https://img.shields.io/badge/philips_hue-0065D3.svg?style=for-the-badge&logo=philipshue&logoColor=white) ![Samsung Health](https://img.shields.io/badge/samsung_health-1428A0.svg?style=for-the-badge&logo=samsung&logoColor=white) ![Health Connect](https://img.shields.io/badge/health_connect-4285F4.svg?style=for-the-badge&logo=android&logoColor=white) ![GitHub Actions](https://img.shields.io/badge/github_actions-2088FF.svg?style=for-the-badge&logo=githubactions&logoColor=white) ![AI-generated](https://img.shields.io/badge/ai--generated-FF69B4.svg?style=for-the-badge)

Every [release](https://github.com/thisispivi/Widgets/releases/latest) has the
signed APK attached. The [user guide](./docs/GUIDE.md) covers installing it, the
permissions it asks for, and setting up each widget.

## Tech Stack

- **UI**: Jetpack Compose with Material 3 and the wallpaper's colors for the
  app; Jetpack Glance (RemoteViews) for the widgets.
- **Architecture**: UI and data layers with unidirectional data flow, Hilt for
  dependency injection, and `app` / `feature` / `core` modules on the Now in
  Android model.
- **Data**: Open-Meteo (Ktor and kotlinx.serialization), `CalendarContract`,
  the Samsung Health Data SDK, Health Connect, the Hue Bridge local API, and
  Preferences DataStore.
- **Background work**: WorkManager for refresh and for the light switch.
- **Build system**: Gradle with Kotlin DSL, a version catalog, and convention
  plugins in `build-logic`.
- **Quality**: Spotless with ktfmt, detekt, Android Lint at zero warnings, a
  dead-code check, and JUnit, Turbine, Robolectric and Glance tests.
- **Releases**: GitHub Actions builds, signs, tags, and publishes every version
  bump that lands on `main`.

## Features

### Dashboard widget (6×6, resizable to 4×5)

- **Header**: the date and a ticking clock (tap for the clock app), the current
  weather where you are, with today's high, low and chance of rain (tap for
  Samsung Weather), and a light switch.
- **Calendar**: a month grid in Google Calendar's style: up to four events per
  day in their calendar's color, the neighbouring months' days dimmed, from
  every calendar synced on the phone. Page months with the arrows; tap a day to
  open it in Google Calendar.
- **Health**: today's steps, active time and calories from Samsung Health or
  Health Connect, as settings choose (see the [guide](./docs/GUIDE.md#health)).

### More widgets

Each block also comes as its own widget: **Clock and weather** (4×2),
**Weather** (2×2, more from 4×2), **Month** (4×4), **Agenda** for the coming
week (4×3), **Activity** (4×1) and a 1×1 **Light switch**. The launcher's picker
and its Add dialog show each one with sample data.

Every placed widget is styled on its own: theme, accent, loading bar color,
opacity, font, text size, corners, and which blocks it shows.

### Screenshots

The widgets as Android renders them in the app's gallery. The captures are cropped to the widgets and use
fictional weather, calendar, light and activity data in a disposable emulator.

| Dashboard                                                                                                                               | Clock and weather                                                                                  |
| --------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| <img src="./docs/screenshots/dashboard.png" alt="Dashboard widget with clock, weather, activity, light and month calendar" width="320"> | <img src="./docs/screenshots/clock.png" alt="Clock and weather widget in the gallery" width="320"> |

| Weather                                                                                                    | Month                                                                                                  |
| ---------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| <img src="./docs/screenshots/weather.png" alt="Weather widget showing Rome's sample forecast" width="320"> | <img src="./docs/screenshots/calendar.png" alt="Month widget with sample calendar events" width="320"> |

| Agenda                                                                                                | Activity                                                                                                                      |
| ----------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------- |
| <img src="./docs/screenshots/agenda.png" alt="Agenda widget with upcoming sample events" width="320"> | <img src="./docs/screenshots/health.png" alt="Activity widget showing sample steps, active minutes and calories" width="320"> |

| Light switch                                                                                              |
| --------------------------------------------------------------------------------------------------------- |
| <img src="./docs/screenshots/light.png" alt="Living room light switch widget in the gallery" width="160"> |

The [brand assets](./logos/README.md) include the editable banner sources and
a matching 1920×1080 LinkTree banner.

### The app

A showcase of the widgets on frosted glass over an aurora of the wallpaper's
main color, with one accent throughout, large headers, a floating tab bar, and
screens that slide and fade as you move between them:

- **Widgets**: one widget at a time on a home screen, drawn as the launcher
  draws it, swiped through like the launcher's picker. Add it from there, or
  customize each copy you placed; a placed copy is shown in its own style.
- **Accounts**: each source the widgets read (weather place, calendar access,
  the health app, the Hue Bridge) with its status and the button that links or
  unlinks it.
- **Settings**: the weather location, the calendars, public holidays, the
  light, the health source, the temperature unit and the first day of the week,
  plus "refresh everything now" and the guide. The About section closes it: the app
  and its build (version, commit, date), the author, the source code and profile
  links, and the credits.

## How it works

```mermaid
flowchart LR
    Scheduler["RefreshScheduler and WorkManager"] --> Refresher["WidgetRefresher"]
    Refresher --> Features["Feature modules"]
    Features --> OpenMeteo["Open-Meteo"]
    Features --> Calendar["Android calendars"]
    Features --> Health["Samsung Health or Health Connect"]
    Features <--> Hue["Hue Bridge (local network)"]
    Settings[("DataStore settings")] --> Features
    Refresher --> Widgets["Glance widgets"]
```

1. WorkManager jobs scheduled by the app ask `WidgetRefresher` to redraw the
   placed widgets.
2. Each feature module reads its source with the settings from DataStore:
   weather from Open-Meteo, events from the phone's calendars, activity from
   the chosen health app, and the light state from the Hue Bridge.
3. Every section reports loading, ready, needs setup, or error, and the Glance
   widgets render that state with each copy's own style.

[ARCHITECTURE.md](./ARCHITECTURE.md) covers the modules and the direction of
dependencies.

## Getting Started

You need Android Studio (or JDK 21 and the Android SDK) and a phone running
Android 13 or later.

```bash
git clone https://github.com/thisispivi/Widgets.git pivi-widgets
cd pivi-widgets
./gradlew installDebug
```

The debug build installs next to the release one, as `dev.pivi.widgets.debug`.
The first build also points git at the repository hooks in `.githooks/`.

### Commands

Run them from the repository root.

| Command                        | What it does                                                    |
| ------------------------------ | --------------------------------------------------------------- |
| `./gradlew installDebug`       | Builds and installs the debug app                               |
| `./gradlew check`              | Spotless, detekt, Android Lint (warnings are errors), and tests |
| `./gradlew assembleDebug`      | Builds the debug APK                                            |
| `./gradlew spotlessApply`      | Fixes formatting                                                |
| `python3 scripts/dead_code.py` | Fails on declarations and catalog entries nothing uses          |

## Development checks

Run `python3 scripts/dead_code.py` and `./gradlew check assembleDebug` before
pushing. The hooks in `.githooks/` run the same checks on commit and push, and
CI repeats them on every pull request.

## Deployment

Pivi Widgets ships as a signed APK attached to every
[GitHub release](https://github.com/thisispivi/Widgets/releases/latest). The
[user guide](./docs/GUIDE.md) covers installing it.

## Security

- Health totals and calendar data stay on the device and are excluded from
  Android cloud backup and device transfer.
- Weather coordinates and place searches go to Open-Meteo over HTTPS.
- The Hue Bridge is reached over HTTPS. Its certificate is checked against the
  bridge id discovery announced and pinned at pairing, so a device that later
  takes over the bridge's address cannot read its key. Pairing itself trusts
  the home network once; never expose the bridge to the internet.
- CI scans the Git history and the working tree for secrets.

[SECURITY.md](./SECURITY.md) covers vulnerability reporting and the full data
boundaries.

## Versioning and releases

The version is `versionName` in `gradle.properties`. When a change to it lands
on `main` and CI passes, the Release workflow builds the signed APK, tags
`v<versionName>`, and publishes a GitHub release with the APK attached. The
rules for choosing the bump are in [AGENTS.md](./AGENTS.md).

## Documentation

| Document                                       | What it covers                                       |
| ---------------------------------------------- | ---------------------------------------------------- |
| [GUIDE.md](./docs/GUIDE.md)                    | Install, permissions, widgets, per-section setup     |
| [ARCHITECTURE.md](./ARCHITECTURE.md)           | The modules and which way dependencies run           |
| [CODING_GUIDELINES.md](./CODING_GUIDELINES.md) | Code, test, and architecture rules                   |
| [AGENTS.md](./AGENTS.md)                       | Workflow, verification, versioning, and commits      |
| [SECURITY.md](./SECURITY.md)                   | Vulnerability reporting and data boundaries          |
| [`.claude/agents/`](./.claude/agents)          | The guidelines reviewer for AI assistants and people |

The code is written with AI assistants (Claude Code) following
[AGENTS.md](./AGENTS.md) and [CODING_GUIDELINES.md](./CODING_GUIDELINES.md),
and every change goes through the same checks, review, and on-device testing.

## Project Structure

```text
.claude/             Claude Code settings and the guidelines reviewer
.github/             CI and release workflows, Dependabot, Copilot instructions
.githooks/           pre-commit and pre-push checks
app/                 Application, MainActivity, gallery, accounts, settings, widgets
build-logic/         Gradle convention plugins
core/                model, common, designsystem, datastore, testing
feature/             weather, calendar, health, smarthome
config/detekt/       detekt overrides
docs/                The user guide
scripts/             The dead-code check
```

## Credits

Made by [Andrea Piras (Pivi)](https://linktree.pivi.dev/) · [GitHub](https://github.com/thisispivi)

- Weather data by [Open-Meteo](https://open-meteo.com/) (CC BY 4.0).
- Weather, health and light pictures are
  [Fluent Emoji Flat](https://github.com/microsoft/fluentui-emoji) by Microsoft
  (MIT).
- Controls use [Material Symbols](https://fonts.google.com/icons) by Google
  (Apache 2.0).
- Hue lights are reached through the Hue Bridge local API, with the
  [Philips Hue discovery service](https://discovery.meethue.com/) as a fallback.
- Activity comes from the
  [Samsung Health Data SDK](https://developer.samsung.com/health/data) and
  [Health Connect](https://developer.android.com/health-and-fitness/health-connect).
- Philips Hue, Samsung Health, Google Calendar, and Health Connect are
  trademarks of their owners. This project is independent and is not
  affiliated with or endorsed by them.
- Third-party artwork licenses are included in [LICENSES](./LICENSES/).

## License

[MIT](./LICENSE)

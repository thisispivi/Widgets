<div align="center">
  <div style="display: flex; padding-block: 40px; margin-bottom: 20px; background-color: #1f1f1f">
    <img alt="Pivi Widgets icon" src="./logos/logo.svg" height="75">
  </div>
</div>

# [Pivi Widgets](https://github.com/thisispivi/Widgets/releases/latest)

A native Android app of frosted-glass home-screen widgets, built with Kotlin,
Jetpack Compose, and Jetpack Glance. It has two parts: the widgets themselves
(a 6×6 dashboard with the time, weather, a light switch, a month calendar with
each day's events, and today's activity, plus each block as its own widget),
and an app where you browse them, link the accounts they read, and style each
copy you place.

![Kotlin](https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white) ![Android](https://img.shields.io/badge/android-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/jetpack_compose-4285F4.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white) ![Material 3](https://img.shields.io/badge/material_3-757575.svg?style=for-the-badge&logo=materialdesign&logoColor=white) ![Hilt](https://img.shields.io/badge/hilt-34A853.svg?style=for-the-badge&logo=android&logoColor=white) ![Ktor](https://img.shields.io/badge/ktor-087CFA.svg?style=for-the-badge&logo=ktor&logoColor=white) ![Gradle](https://img.shields.io/badge/gradle-02303A.svg?style=for-the-badge&logo=gradle&logoColor=white) ![Philips Hue](https://img.shields.io/badge/philips_hue-0065D3.svg?style=for-the-badge&logo=philipshue&logoColor=white) ![Samsung](https://img.shields.io/badge/samsung_health-1428A0.svg?style=for-the-badge&logo=samsung&logoColor=white) ![GitHub Actions](https://img.shields.io/badge/github_actions-2088FF.svg?style=for-the-badge&logo=githubactions&logoColor=white) ![Claude](https://img.shields.io/badge/built_with_claude-D97757.svg?style=for-the-badge&logo=claude&logoColor=white)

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
  plus "refresh everything now" and the guide. The About section closes it: the
  author with their links, the build (version, commit, date), the source code
  and the credits.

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

## Development checks

```bash
python3 scripts/dead_code.py
./gradlew check assembleDebug
```

`check` runs the Spotless format check, detekt, Android Lint (warnings are
errors) and every unit test; `dead_code.py` fails on declarations and catalog
entries nothing uses. `./gradlew spotlessApply` fixes formatting.

## Versioning and releases

The version is `versionName` in `gradle.properties`. When a change to it lands
on `main` and CI passes, the Release workflow builds the signed APK, tags
`v<versionName>`, and publishes a GitHub release with the APK attached. The
rules for choosing the bump are in [AGENTS.md](./AGENTS.md).

## Documentation

| Document                                             | What it covers                                        |
| ---------------------------------------------------- | ----------------------------------------------------- |
| [GUIDE.md](./docs/GUIDE.md)                          | Install, permissions, widgets, per-section setup      |
| [ARCHITECTURE.md](./ARCHITECTURE.md)                 | The modules and which way dependencies run            |
| [CODING_GUIDELINES.md](./CODING_GUIDELINES.md)       | Code, test, and architecture rules                    |
| [AGENTS.md](./AGENTS.md)                             | Workflow, verification, versioning, and commits       |
| [`.claude/agents/`](./.claude/agents)                | The guidelines reviewer for AI assistants and people  |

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

- Weather data by [Open-Meteo](https://open-meteo.com/) (CC BY 4.0).
- Weather, health and light pictures are
  [Fluent Emoji Flat](https://github.com/microsoft/fluentui-emoji) by Microsoft
  (MIT).
- Controls use [Material Symbols](https://fonts.google.com/icons) by Google
  (Apache 2.0).
- Made by [Andrea Piras (Pivi)](https://github.com/thisispivi) ·
  [Linktree](https://linktree.pivi.dev).

## License

[MIT](./LICENSE)

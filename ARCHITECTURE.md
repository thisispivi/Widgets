# Architecture

Pivi Widgets is one Android app split into Gradle modules: an `app`, five
`feature` modules (one per data source), and the `core` modules they share.
This page is the map of where things live and which way the dependencies run;
the rules for writing the code itself are in
[CODING_GUIDELINES.md](./CODING_GUIDELINES.md).

## The modules

```mermaid
flowchart TD
  app["app<br/>Application, MainActivity, onboarding,<br/>widget receivers and compositions, WidgetRefresher"]

  subgraph feature
    weather["weather<br/>Open-Meteo"]
    calendar["calendar<br/>CalendarContract"]
    health["health<br/>Health Connect"]
    alarms["alarms<br/>Room, AlarmManager"]
    smarthome["smarthome<br/>Google Home APIs"]
  end

  subgraph core
    designsystem["designsystem<br/>Compose + Glance theme, widget components"]
    datastore["datastore<br/>settings"]
    common["common<br/>dispatchers, clock"]
    model["model<br/>pure Kotlin: SectionState, domain types"]
    testing["testing<br/>fakes, rules (tests only)"]
  end

  app --> feature
  app --> core
  feature --> designsystem
  feature --> datastore
  feature --> common
  feature --> model
  designsystem --> model
  datastore --> model
```

- **`core/model`** is plain Kotlin with no Android dependency: the domain data
  classes and `SectionState<T>` (`Loading | Ready | NeedsSetup | Error`), the
  one type every widget section renders.
- **`core/common`** holds the coroutine dispatcher qualifiers and the clock and
  time-zone provider, so time-dependent code is testable with a fixed clock.
- **`core/designsystem`** holds the Compose theme, the Glance theme, and the
  widget building blocks every section uses (`SectionCard`, `IconText`,
  `ToggleChip`, `NeedsSetup`).
- **`core/datastore`** holds the one `SettingsRepository` over Preferences
  DataStore.
- **`core/testing`** holds hand-written fakes, the test dispatcher rule and a
  fixed clock. Only `testImplementation` may depend on it.
- **Each feature** owns one data source end to end: its source, its repository,
  its Glance section, its `ActionCallback`s, its settings or editor screens, and
  its Hilt module. It exposes only those; everything else is `internal`.
- **`app`** wires it together. A widget is a composition of feature sections:
  `DashboardWidget` lays out weather, light, calendar, alarms and health.
  `WidgetRefresher` is the single place that calls `GlanceAppWidget.updateAll`.

## Where a module goes

| It is…                                                     | It goes in                 |
| ---------------------------------------------------------- | -------------------------- |
| A domain type or rule with no Android dependency           | `core/model`               |
| Dispatchers, the clock, a small helper every module needs  | `core/common`              |
| A color, a type style, or a widget component two sections share | `core/designsystem`   |
| A user setting                                             | `core/datastore`           |
| A fake or rule used by tests in more than one module       | `core/testing`             |
| Code for one data source                                   | that `feature`             |
| Code two features need                                     | down to the right `core` module, never feature to feature |
| A widget, its receiver, its `appwidget-provider` XML       | `app/widgets/<name>/`      |
| Navigation, onboarding, anything that sees every feature   | `app`                      |

A new widget is three small files in `app/widgets/<name>/`: a
`GlanceAppWidget` that reuses one or more sections, its receiver, and its
`appwidget-provider` XML. There is no registry.

## Dependency rules

```text
app        → may use feature, core
feature    → may use core; never another feature
core       → may use core/model (and core/common where needed); never feature or app
core/model → nothing Android
```

Gradle enforces the direction: `pivi.android.feature` gives every feature its
`core` dependencies, `core/model` uses `pivi.jvm.library` so an Android import
does not compile, and explicit API mode makes every module state its public
surface. A `project(":feature:…")` line in a feature build file is the one
violation Gradle cannot see; review catches it.

## Build configuration

- `gradle/libs.versions.toml` pins every dependency and plugin version.
- `build-logic/convention` holds the convention plugins: `pivi.android.application`,
  `pivi.android.library`, `pivi.android.compose`, `pivi.android.feature`,
  `pivi.hilt`, `pivi.jvm.library`, `pivi.detekt`, and `pivi.spotless`. Module
  build files only pick plugins and declare their own dependencies. The Room
  plugin joins with the alarms feature, its first user.
- AGP 9's built-in Kotlin compiles Android modules; there is no separate
  `kotlin-android` plugin.
- `./gradlew check` runs Spotless, detekt, Android Lint and unit tests in every
  module.

## Guidance each decision follows

| Decision | Source |
| -------- | ------ |
| UI layer + data layer, unidirectional data flow, repositories as the source of truth; the optional domain layer is skipped | [Guide to app architecture](https://developer.android.com/topic/architecture) |
| `app` / `feature` / `core` modules, features never depending on each other | [Guide to Android app modularization](https://developer.android.com/topic/modularization) |
| Convention plugins in an included `build-logic` build and a version catalog | [Now in Android `build-logic`](https://github.com/android/nowinandroid/tree/main/build-logic) |
| Repositories persist snapshots and the widget collects them in `provideGlance`; Glance state only for per-instance UI state (the calendar month offset) | [Glance: manage state](https://developer.android.com/develop/ui/compose/glance/glance-app-widget#manage-state) |
| `Row`/`Column` child limit, month grid as rows of boxes, `SizeMode.Responsive` | [Glance: build UI](https://developer.android.com/develop/ui/compose/glance/build-ui), [Widget layouts](https://developer.android.com/develop/ui/views/appwidgets/layouts) |
| Taps run `ActionCallback`s that update the source and then the widget | [Glance: handle user interaction](https://developer.android.com/develop/ui/compose/glance/user-interaction) |
| Section rendering tests with `glance-appwidget-testing` | [Glance: test your UI](https://developer.android.com/develop/ui/compose/glance/testing) |
| Aggregated steps and calories, background reads behind a feature check | [Health Connect: aggregate data](https://developer.android.com/health-and-fitness/guides/health-connect/develop/aggregate-data), [read data](https://developer.android.com/health-and-fitness/guides/health-connect/develop/read-data) |
| `setAlarmClock` with `USE_EXACT_ALARM` | [Schedule alarms](https://developer.android.com/develop/background-work/services/alarms/schedule) |
| Calendar refresh on a content-URI trigger | [`Constraints.Builder.addContentUriTrigger`](https://developer.android.com/reference/androidx/work/Constraints.Builder) |
| Light control through the Device & Structure APIs and the `OnOff` trait | [Google Home APIs for Android](https://developers.home.google.com/apis/android/overview) |

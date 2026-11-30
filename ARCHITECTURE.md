# Architecture

Pivi Widgets is one Android app split into Gradle modules: an `app`, four
`feature` modules (one per data source), and the `core` modules they share.
This page is the map of where things live and which way the dependencies run;
the rules for writing the code itself are in
[CODING_GUIDELINES.md](./CODING_GUIDELINES.md).

## The modules

```mermaid
flowchart TD
  app["app<br/>Application, MainActivity, navigation, gallery, accounts, settings,<br/>widgets, WidgetRefresher, RefreshScheduler and workers"]

  subgraph feature
    weather["weather<br/>Open-Meteo"]
    calendar["calendar<br/>CalendarContract"]
    health["health<br/>Samsung Health Data SDK, Health Connect"]
    smarthome["smarthome<br/>Hue Bridge, local API"]
    mail["mail<br/>Gmail API, Google authorization"]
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

- **`core/model`** is plain Kotlin with no Android dependency: the types more
  than one module needs (`SectionState<T>` = `Loading | Ready | NeedsSetup |
  Error`, `Section`, `Settings` and its parts, `DeepLinks`). A type only one
  feature uses (`WeatherReport`, `MonthGrid`…) lives in that feature.
- **`core/common`** holds the I/O dispatcher and application-scope qualifiers,
  the `Clock` (which reads the system zone on every call, so travel is picked
  up), `catchingCancellable`, the "first resolvable intent" helpers, and
  `RefreshWidgets`, the one interface a feature uses to ask the app to redraw.
- **`core/designsystem`** holds the Compose theme (`PiviTheme`, `PiviTopBar`),
  the widget tokens, `WidgetStyle` (one placed widget's theme, accent,
  opacity, font, text size, corners and parts, kept in its Glance state and
  applied by `WidgetStyleTheme`), and the Glance building blocks every section uses
  (`SectionCard`, `IconText`, `ToggleChip`, `NeedsSetup`, and
  `SectionStateContent`, which renders the three non-ready states the same way
  everywhere). An unchanged style keeps `GlanceTheme`'s dynamic defaults.
- **`core/datastore`** holds `SettingsRepository` and `SnapshotStore`, the
  last good snapshot of weather, health and the light, each over its own
  Preferences DataStore file.
- **`core/testing`** holds the hand-written fakes (`FakePreferencesDataStore`),
  `fixedClock`, the Robolectric SDK pin, and the whole test stack as `api`
  dependencies. Only `testImplementation` may depend on it.
- **Each feature** owns one data source end to end: its source, its repository,
  its Glance section, its `ActionCallback`s, its settings or editor screens, and
  its Hilt module. It exposes only those; everything else is `internal`.
- **`app`** wires it together. A widget is a composition of feature sections:
  `DashboardWidget` lays out weather, light, calendar and health; the clock,
  weather, month, agenda, activity and light widgets each show one or two of
  them. They share `WidgetPanel`, `WidgetClock` and `WidgetsEntryPoint`, and
  `WidgetConfigureActivity` edits each placed widget's style.
  `WidgetRefresher` is the single place that calls `GlanceAppWidget.updateAll`.
  The background jobs live here too (`RefreshScheduler`, `refresh/Workers.kt`),
  because the hourly job refreshes two features and a feature cannot call
  another.

## Background work

| Job | Trigger | Does |
| --- | ------- | ---- |
| Hourly | WorkManager, every 60 min, network | weather, the light's state, a health read, the inboxes |
| Light | WorkManager, every 15 min, unmetered, once paired | the light's state, so the Hue remote's switches show up |
| Light switch | WorkManager, expedited, once per widget tap | sends the tap to the Hue Bridge: a tap's broadcast has no network once the app is idle |
| Mail | WorkManager, every 15 min, network, while a Google account is linked | the linked inboxes, as Gmail's own widget would show them |
| Refresh now | WorkManager, once, network | the hourly job when the app opens |
| Calendar change | WorkManager content-URI trigger on `Events` and `Instances`, re-armed each run | re-reads the shown months |
| Midnight | WorkManager, one-off just after 00:00, re-armed | "today" moves on the grid and the strip |
| Health | WorkManager, every 30 min, once the health source's access is granted | today's totals |
| System changes | `LOCALE_CHANGED`, `TIMEZONE_CHANGED`, `TIME_SET` | redraw, re-time midnight |

A periodic job redraws only when its data changed (`SnapshotStore.save` says
so). A redraw is a Glance session, a job of about 45 seconds, and Android gives
an app it sees as unused, which a widget app always is, minutes of job time per
hours or per day; redrawing on every run spent it and froze the widget until
the app was opened. Settings offers the battery exemption that lifts the limit.

Nothing else wakes the app: the clock ticks inside the launcher (`TextClock`),
and `updatePeriodMillis` is 0.

## Two builds of `feature/health`

The Samsung Health Data SDK is a manual download too. When
`third_party/samsung-health/` holds its `.aar`, the module compiles
`src/samsungHealth/kotlin` against it (compile only: a library cannot bundle a
local `.aar`) and `app` packages it with Gson and the parcelize runtime it needs;
otherwise `src/noSamsungHealth/kotlin` reports "SDK missing". Health Connect is
the second `HealthSource`, in every build; `HealthRepository` picks one from
the `healthProvider` setting, and on Automatic falls back to Health Connect
whenever Samsung Health is missing. The summary logic, the choice and the
section are shared and tested.

## The light

`feature/smarthome` talks to the Philips Hue Bridge over its local HTTP API:
discovery through `discovery.meethue.com`, pairing with the bridge's link
button, then lights and rooms by number. The bridge's address and key live in
settings. Cleartext is allowed by the network security config, since the
bridge's address is only known at runtime; every other host is HTTPS. The
optimistic toggle, the timeout and the picker are tested with a fake
`LightControl`, and the bridge's answers with recorded JSON.

## Mail

`feature/mail` reads Gmail with Google's authorization API
(`play-services-auth`): the owner picks an account in the system's account
chooser, Google asks once for read-only mail and profile access, and later
reads get a token without a screen, or `NeedsSignIn` when the grant is gone.
`MailRepository` keeps the newest ten messages of each account and its
picture (files named by a hash of the address) on the phone; the widget lists
them with a Glance `LazyColumn`, and a tap opens `MailReaderRoute` by the
`mail?id=` deep link. The parsing (headers, the plain or HTML part), the merge
across accounts and the unlink are tested with a fake `MailSource` and
recorded JSON.

## Where a module goes

| It is…                                                     | It goes in                 |
| ---------------------------------------------------------- | -------------------------- |
| A domain type more than one module needs                   | `core/model`               |
| Dispatchers, the clock, a small helper every module needs  | `core/common`              |
| A color, a type style, or a widget component two sections share | `core/designsystem`   |
| A user setting                                             | `core/datastore`           |
| A fake or rule used by tests in more than one module       | `core/testing`             |
| Code for one data source                                   | that `feature`             |
| Code two features need                                     | down to the right `core` module, never feature to feature |
| A widget, its receiver, its `appwidget-provider` XML       | `app/widgets/<name>/`      |
| Navigation, the gallery, accounts, anything that sees every feature | `app`                      |

A new widget is a `GlanceAppWidget` that reuses one or more sections and its
receiver in `app/widgets/<name>/`, its `appwidget-provider` XML, its manifest
entry, and one line in `WidgetRefresher`'s list, which redraws every widget and
publishes the picker previews.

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
  `pivi.hilt`, `pivi.jvm.library`, `pivi.detekt`, and `pivi.spotless`. Module build files only pick plugins and declare their own
  dependencies.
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
| Repositories persist snapshots and the widget collects them in `provideGlance`; Glance state only for per-instance UI state (the calendar month offset, the widget style) | [Glance: manage state](https://developer.android.com/develop/ui/compose/glance/glance-app-widget#manage-state) |
| `Row`/`Column` child limit, month grid as rows of boxes, `SizeMode.Responsive` | [Glance: build UI](https://developer.android.com/develop/ui/compose/glance/build-ui), [Widget layouts](https://developer.android.com/develop/ui/views/appwidgets/layouts) |
| Taps run `ActionCallback`s that update the source and then the widget | [Glance: handle user interaction](https://developer.android.com/develop/ui/compose/glance/user-interaction) |
| Section rendering tests with `glance-appwidget-testing` | [Glance: test your UI](https://developer.android.com/develop/ui/compose/glance/testing) |
| Steps, active time and calories as Samsung Health aggregates them | [Samsung Health Data SDK: aggregate data](https://developer.samsung.com/health/data/guide/hello-sdk/aggregate-data.html) |
| Calendar refresh on a content-URI trigger | [`Constraints.Builder.addContentUriTrigger`](https://developer.android.com/reference/androidx/work/Constraints.Builder) |
| Light control through the bridge on the home network, no cloud | [Philips Hue: getting started](https://developers.meethue.com/develop/get-started-2/) |

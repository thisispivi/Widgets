# Coding Guidelines

The rules a tool cannot check. `./gradlew check` (ktfmt, detekt, Android Lint
as errors, unit tests), explicit API mode, and `scripts/dead_code.py` in CI
enforce the rest; why each detekt or Lint rule is relaxed is commented in
`config/detekt/detekt.yml` and `build-logic`. Existing code that breaks a rule
is a bug to fix when you are in the file, not a precedent. `CLAUDE.md`,
`AGENTS.md` and `.github/copilot-instructions.md` point here.

## Principles

- Write the least code that works. No config for a value that never changes,
  no speculative extension point, no `Manager`/`Helper` without a concrete job.
- An interface needs two implementations; a production class plus the test
  fake that replaces it counts (`LightControl`).
- Platform first: the Kotlin standard library, the framework, Jetpack, or a
  library already in `libs.versions.toml`. `java.time` covers dates.
- Comments say why, never what: a constraint, a workaround, a rejected
  alternative, a platform fact. A shortcut with a known limit says so where it
  lives: `/* shortcut: <limit>, <when to upgrade> */`.
- Match the existing voice; extend a pattern rather than add a competing one.

## Architecture

[ARCHITECTURE.md](./ARCHITECTURE.md) has the module graph and where a module
goes.

- `app → feature → core`. A feature never depends on another feature; shared
  code moves to `core`. `core/model` is plain JVM, so Android does not compile
  there.
- A feature exposes only its repository (a concrete class), Glance sections,
  `ActionCallback`s, Compose screens and Hilt module; everything else is
  `internal`. There is no domain layer: ViewModels, widgets and workers call
  repositories.
- Module build files apply `pivi.*` convention plugins and declare their own
  dependencies; shared configuration lives in `build-logic`.
- Packages follow the module path and group by what the code is part of, not
  its kind. No `utils`, `helpers`, `common` or `misc` packages inside a module.
- A class that holds state across calls (a cache, a session) is `@Singleton`,
  and a field written from coroutines is `@Volatile` or behind a `Mutex`. Do
  not rely on the one current injection site being a singleton.

## Naming

Repositories `<Source>Repository`, sections `<Name>Section`, actions
`<Verb><Object>Action`, screens `<Name>Screen` with a `<Name>Route` that
resolves the ViewModel, workers `<Name>Worker`, Hilt modules
`<Feature>Module`, tests `<Subject>Test` with backticked behaviour names.
Resources are `snake_case` prefixed by area (`weather_updated_ago`).

## Compose and Glance

- Composables that emit UI take `modifier: Modifier = Modifier` and apply it
  first on their root. Clickable comes before inner padding so the target
  covers the element.
- Screens take state and lambdas, so they preview and test without Hilt.
  Screens and sections have a private preview for each state worth seeing.
- Glance files use only `androidx.glance.*`: a Compose foundation or Material
  composable compiles and then fails at runtime. A Glance `Row`/`Column` takes
  at most 10 children; grids are rows of `Box`es, never lazy lists.
- A section renders all four `SectionState`s; `NeedsSetup` deep-links to the
  accounts screen through the shared component.
- Split a composable when a piece has its own state, preview or second caller;
  otherwise keep a layout that reads top to bottom together.

## State

- Repositories own application state, persist their latest snapshot, and
  expose it as a `Flow`. Widgets collect in `provideGlance`; screens through a
  ViewModel with `collectAsStateWithLifecycle`.
- Glance state holds only per-instance UI state (month offset, `WidgetStyle`).
- `WidgetRefresher` is the only caller of `updateAll`. `provideContent` does
  no network or Home API calls: workers and actions fetch, the widget reads.
- ViewModel state is one immutable data class per screen as a `StateFlow`.
  Derive values instead of storing a second copy.

## Data

- External data (Open-Meteo, content providers, Samsung Health, the Hue
  Bridge) is parsed once at the edge into a model. Wire types are internal
  `@Serializable` classes, decoded with `ignoreUnknownKeys = true`.
- Models are immutable. A value that can be missing is nullable, never a magic
  `-1` or `""`.
- A domain fact (the 06–12 morning window, event lines per day) lives in one
  place.
- An id with structure (`lights:3`) is parsed by one function that returns
  null on bad input, used by every reader.

## Kotlin

- No `!!`; no `lateinit` outside Hilt fields and tests; no `GlobalScope`.
- Dispatchers come from the `core/common` qualifiers, time from the injected
  clock and zone. Never `Dispatchers.IO`, `System.currentTimeMillis()` or
  `ZoneId.systemDefault()` inline.
- Exhaustive `when` without `else` on sealed types, so a new state breaks the
  build. `import … as …` only for a real name clash.

## Theming and accessibility

- Colors come from dynamic color and theme roles; never hardcode one. The only
  fixed colors are user data (`WidgetStyle.Accents`) and commented brand
  colors. Widgets compose inside `WidgetStyleTheme` and draw text with
  `widgetTextStyle`.
- App screens use the design system's `ScreenHeader`, `GlassCard`,
  `SectionLabel`, `IconDisc` and `StatusPill`; a status always has words.
- Shared dimensions are tokens in `core/designsystem`; text in `sp`.
- Content descriptions say what the tap does ("Turn lamp off"). Targets are at
  least 48dp. State is never color alone. Check layout changes at 200% font
  scale.

## Errors, privacy and performance

- A section never shows a blank: `NeedsSetup` with the reason, or `Error` with
  a message the owner can act on. Keep the last good snapshot when a refresh
  fails and show its age.
- Catch at the source boundary and turn the failure into a state; never catch
  `CancellationException`.
- Health data and Hue keys are never logged; log the exception type only.
- A widget update reads persisted state and renders. No work in composition.
  A new periodic job or wake lock needs a reason in the pull request.
  `updatePeriodMillis` is `0`; WorkManager owns refresh.

## Testing

- JUnit 4, `kotlinx-coroutines-test`, Turbine; Robolectric only where the
  framework is needed; `glance-appwidget-testing` for sections.
- Hand-written fakes, in `core/testing` when shared. Time tests use the fixed
  clock and an explicit zone and cover DST, month ends, leap years and
  Sunday-first locales.
- New parsing, aggregation and scheduling logic has tests; a bug inspection
  would have missed gets a regression test. No `@Ignore` merged.

## KDoc

Public declarations have KDoc (detekt). Internal ones need it when a caller
could misuse them: a permission, a lifecycle or cancellation contract, how
stale the data may be, the thread, how it fails. KDoc that restates the name is
not documentation.

## Before a pull request

`./gradlew check assembleDebug` passes, `versionName` is bumped as `AGENTS.md`
describes, `docs/GUIDE.md` covers any new setup step, and the pull request says
what was tried on the phone.

## Known gaps

- `feature/health/src/samsungHealth` is not compiled in CI (the SDK is a manual
  download).
- At 6x6 the calendar's day cells are 48dp wide but shorter; the 4x5 layout is
  narrower than 48dp per column.
- 200% font scale and dark theme are checked by hand on the device.

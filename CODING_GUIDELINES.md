# Coding Guidelines

How code in this repo is written, so that anything a human or an assistant
generates later reads as if the same person wrote it. Every rule below is
either taken from the existing code or marked as a new convention, with the
reason for it.

Two ideas run through everything:

1. **Write the least code that works, then explain _why_ it's shaped that
   way.** Comments carry rationale, not narration.
2. **Lean on the platform.** The Android framework, Jetpack, and the libraries
   already in the version catalog do the work before a new dependency or an
   abstraction does.

Rules use `MUST` (required, enforced by a tool or by review), `SHOULD` (the
project-wide default; deviate only with a stated reason), and `MAY`
(context-dependent, use judgment).

---

## 1. Purpose and scope

This document is the canonical coding standard for the whole repository.
`CLAUDE.md`, `AGENTS.md`, and `.github/copilot-instructions.md` are thin
adapters that point here. Keep shared rules only in this file.

Repository shape (Gradle multi-module build, see `settings.gradle.kts`):

```
app/                  Application, MainActivity, gallery, accounts, widgets, WidgetRefresher
build-logic/          Convention plugins (an included build)
core/
  model/              Pure Kotlin domain types and SectionState
  common/             Dispatchers, clock, time zone
  designsystem/       Compose and Glance theme, shared widget components
  datastore/          Settings over Preferences DataStore
  testing/            Fakes, rules, fixed clock (tests only)
feature/
  weather/ calendar/ health/ smarthome/ mail/
config/detekt/        detekt overrides
docs/                 The user guide and setup notes
```

Every rule applies to every Kotlin file, build scripts and `build-logic`
included. Generated code (Hilt, Room, KSP output), the Gradle wrapper, and
vendored resources keep their generator's format.

---

## 2. Core engineering principles

- **Least code that works.** No interface for one implementation, no config
  for a value that never changes, no speculative extension point, no
  `Manager`/`Helper` class without a concrete job. A concrete,
  current-or-imminent use case justifies an abstraction; "we might need this
  later" doesn't.
- **Say why, not what.** The code should read clearly enough that comments
  don't need to narrate it. Comment the non-obvious: a constraint, a
  workaround, a rejected alternative, a platform fact a reader wouldn't know.
- **Lean on the platform first.** Reach for the Kotlin standard library, the
  framework, Jetpack, or a dependency already in `libs.versions.toml` before
  writing new code or adding a library. `kotlinx-datetime` is not needed:
  `java.time` is on every supported API level.
- **Match the existing voice.** When a pattern already exists (a section shape,
  a KDoc style, a naming scheme), extend it rather than introducing a competing
  one, even if you'd have designed it differently from scratch.
- **Existing deviations are not precedent.** If you find code that violates
  this document, fix it if it's in your diff's blast radius; don't copy it
  forward into new code.

---

## 3. Repository architecture

[ARCHITECTURE.md](./ARCHITECTURE.md) has the module graph and the "where a
module goes" table. The rules that matter while writing code:

- `app → feature → core`. A feature MUST NOT depend on another feature. Code
  two features need moves down to `core`.
- `core/model` MUST NOT depend on Android. It is a `pivi.jvm.library` module,
  so an Android import does not compile.
- A feature exposes only its repository (a concrete class), its Glance
  section composables, its `ActionCallback`s, its Compose screens, and its Hilt
  module. Everything else MUST be `internal`.
- There is no domain layer. ViewModels, widgets and workers call repositories
  directly.
- A module build file MUST only apply `pivi.*` convention plugins and declare
  its own dependencies. Shared configuration goes into `build-logic`.

---

## 4. Folder structure

Inside a module, packages follow the module path:
`dev.pivi.widgets.feature.weather`, `dev.pivi.widgets.core.designsystem`.
Below that, group by what the code is part of, not by its kind:

```
feature/weather/src/main/kotlin/dev/pivi/widgets/feature/weather/
  WeatherRepository.kt       the public repository
  WeatherSection.kt          the Glance section (public)
  OpenMeteoClient.kt         internal source
  OpenMeteoResponse.kt       internal wire types
  location/                  the location settings screen and its ViewModel
```

- There MUST NOT be `utils`, `helpers`, `common`, or `misc` packages inside a
  module. A function lives next to the code that needs it, or in the right
  `core` module.
- Tests mirror the main package. Fixtures live in `src/test/resources/`.

---

## 5. File and type naming

| Thing                    | Pattern                        | Example                            |
| ------------------------ | ------------------------------ | ---------------------------------- |
| File with one main type  | the type's name                | `WeatherRepository.kt`             |
| Repository               | `<Source>Repository`           | `CalendarRepository`               |
| Glance section           | `<Name>Section`                | `HealthSection`                    |
| Glance action            | `<Verb><Object>Action`         | `ToggleLightAction`                |
| Screen composable        | `<Name>Screen`                 | `WeatherLocationScreen`            |
| ViewModel                | `<Name>ViewModel`              | `WeatherLocationViewModel`         |
| Worker                   | `<Name>Worker`                 | `WeatherRefreshWorker`             |
| Navigation route         | `<Name>Route`                  | `WeatherLocationRoute`             |
| Hilt module              | `<Feature>Module`              | `WeatherModule`                    |
| Test                     | `<Subject>Test`                | `MonthGridTest`                    |
| Resource                 | `snake_case`, prefixed by area | `weather_updated_ago`              |

Test functions are named for behaviour with backticks:
`` `tomorrow afternoon takes the most frequent condition`() ``.

---

## 6. Compose and Glance conventions

- Every composable that emits UI takes `modifier: Modifier = Modifier` as its
  first optional parameter and applies it to its root, first in the chain.
- Modifier order reads outside in: size and padding of the slot, then
  click handling, then inner padding. Clickable comes before inner padding so
  the touch target covers the whole element.
- Screens take state and lambdas; the `ViewModel` is resolved in a thin
  `<Name>Route` composable that the nav graph calls, so the screen previews and
  tests without Hilt.
- Every screen and every widget section SHOULD have a `@Preview` (or a Glance
  preview) for each state worth seeing. Previews are `private`.
- Glance code uses only `androidx.glance.*` composables. Importing a
  `androidx.compose.foundation` or `material3` composable into a Glance file
  compiles and then fails at runtime.
- Glance `Row` and `Column` take at most 10 children (RemoteViews). Grids are
  rows of `Box`es, never lazy lists.
- A widget section renders all four `SectionState`s. `NeedsSetup` deep-links to
  the accounts screen through the shared `NeedsSetup` component.

### When to split a composable, when to leave it together

Split when a piece has its own state, its own preview worth looking at, or a
second caller. Leave it together when the parts only make sense as one
layout; a 60-line composable that reads top to bottom beats five 12-line ones
that each need the others to be understood.

---

## 7. State management

- **Repositories own application state.** They persist their latest snapshot
  (DataStore or Room) and expose it as a `Flow`. The widget collects those
  flows in `provideGlance`; screens collect them through a `ViewModel` with
  `collectAsStateWithLifecycle`.
- **Glance state** (`PreferencesGlanceStateDefinition`) holds only UI state
  that belongs to one widget instance: the calendar month offset and the
  widget's `WidgetStyle`. Nothing that two instances must agree on goes there.
- `WidgetRefresher` is the only caller of `GlanceAppWidget.updateAll`.
- `provideContent` MUST NOT do network or Home API calls. Workers and
  `ActionCallback`s fetch; the widget only reads what was persisted.
- `ViewModel` UI state is one immutable data class per screen, exposed as
  `StateFlow`. Derive values instead of storing a second copy.

---

## 8. Data boundaries and validation

- External data (Open-Meteo JSON, content providers, Samsung Health aggregates,
  Home API traits) is parsed **once, at the edge**, into a `core/model` or
  feature-internal type. Wire types are `@Serializable` and `internal`; nothing
  outside the source sees them.
- Models are immutable: `data class` with `val`s, read-only collection types.
- A value that can be missing is nullable in the model; it is not replaced by a
  magic default (`-1`, `""`) that a later reader has to know about.
- `kotlinx.serialization` decodes with `ignoreUnknownKeys = true` so a new
  field on the API does not break the widget.

---

## 9. Kotlin conventions

- Explicit API mode is on everywhere: every declaration states its visibility.
  Default to `internal`; `public` only for the feature surface in §3.
- No `!!`. Handle the null, or let the type say it cannot be null.
- No `lateinit` outside Hilt-injected fields and tests.
- Coroutines run on dispatchers injected through the `core/common` qualifiers,
  never `Dispatchers.IO` written inline. No `GlobalScope`.
- `java.time` for dates and times, with the injected clock and zone. Never
  `System.currentTimeMillis()` or `ZoneId.systemDefault()` inline: those make
  DST and time-zone tests impossible.
- Prefer expression bodies, `when` over `if` chains on a sealed type, and
  exhaustive `when` without `else` so a new `SectionState` breaks the build.

---

## 10. Imports

- ktfmt orders imports; no wildcard imports.
- Import the class, not a package alias. Use `import … as …` only to resolve a
  real name clash, such as Glance and Compose `Text` in one test file.

---

## 11. Theming

- Colors come from dynamic color (`PiviTheme`, `GlanceTheme`). There is no
  static palette. The widget panel is the dynamic neutral at the opacity its
  `WidgetStyle` sets (`glassBackground`); its cards are the same neutral at a
  low alpha with a light rim (`core/designsystem/res/color*/glass_*.xml`).
  RemoteViews cannot blur what is behind a widget, so translucency carries the
  effect.
- App screens build on the design system's pieces instead of their own:
  `ScreenHeader` opens a tab, `GlassCard` holds content, `SectionLabel`,
  `IconDisc` and `StatusPill` (with a `Tone`) mark rows and states. A status
  always has words, never only a tone.
- Every widget composes inside `WidgetStyleTheme` and draws text with
  `widgetTextStyle`, so the per-widget theme, accent, font and text size reach
  every section. The only fixed colors are user data (`WidgetStyle.Accents`)
  and brand colors with a comment saying why.
  Event colors come from the calendar, as the calendar apps show them.
- Never hardcode a color in a composable or a layout. Use the theme's roles
  (`primary`, `onSurfaceVariant`…), so dark theme and the wallpaper work.
- Dimensions shared by more than one section live as tokens in
  `core/designsystem`. Text sizes use `sp`, everything else `dp`.
- The widget uses the system corner radius
  (`android:dimen/system_app_widget_background_radius`).

---

## 12. Accessibility

- Every tappable element has a content description that says what the tap
  does ("Turn lamp off", not "Lamp").
- Touch targets are at least 48dp, including the calendar's day cells and
  `‹ ›` buttons.
- Text uses `sp` and survives the largest font scale; the widget header MUST
  NOT clip. Check at 200% before merging layout changes.
- State is never conveyed by color alone: a toggle also changes its icon or
  label.

---

## 13. Error handling

- A section never shows a blank. Missing permission or setup is `NeedsSetup`
  with the reason; a failure is `Error` with a message the owner can act on.
- Keep the last good snapshot when a refresh fails; show its age once it is
  stale instead of replacing it with an error.
- Catch exceptions at the source boundary (network, provider, Hue Bridge) and
  turn them into a state. Do not catch `CancellationException`.
- Health data and mail are never logged, not even in an exception message:
  log the exception's type only.

---

## 14. Performance

- A widget update reads persisted state and renders; it does no I/O beyond
  that. The update runs in a session with a time limit, and every update
  repeats it, so the cost multiplies.
- No work in composition: format, sort and aggregate in the repository or the
  `ViewModel`, not in a composable body.
- Background work is limited to the jobs listed in `ARCHITECTURE.md`. A new
  periodic job or wake lock needs a stated reason in the pull request.
- `updatePeriodMillis` is `0`: WorkManager owns refresh.

---

## 15. Testing

- JUnit 4, `kotlinx-coroutines-test`, and Turbine. Robolectric only where the
  framework is needed; `glance-appwidget-testing` for section rendering.
- Prefer hand-written fakes in `core/testing` over mocking libraries. A fake
  that only one module uses lives in that module's `src/test`.
- Time-dependent code is tested with the fixed clock and an explicit zone,
  covering DST, month boundaries, leap years and Sunday-first locales.
- New or changed parsing, aggregation and scheduling logic has tests named for
  behaviour. A fixed bug that inspection would have missed gets a regression
  test.
- No `@Ignore`d test is merged.

---

## 16. Comments and KDoc

### KDoc on every declaration

Every `public` and `internal` declaration MUST have a KDoc that states its
purpose and any non-obvious constraint. One sentence is fine when one sentence
says it:

```kotlin
/** The Hilt root; widget receivers and workers reach the graph through it. */
@HiltAndroidApp public class PiviWidgetsApplication : Application()
```

Placeholder KDoc that restates the name ("The weather repository.") is not
documentation. Say what a reader would otherwise have to find out:

```kotlin
/**
 * SDK levels and checks shared by every Android module. minSdk 33 is the floor
 * that gives dynamic color and the Android 12+ widget APIs
 * without compatibility branches.
 */
```

### Inline comments explain WHY, never WHAT

Rationale that applies to a few lines is a block comment on its own line above
them (`/* … */`). Don't narrate the code.

### Workarounds

A shortcut with a known limit says so where it lives:
`/* shortcut: <the limit>, <when to upgrade> */`. A platform workaround links
the issue it works around.

---

## 17. Patterns to avoid

- **An interface with one implementation.** A repository is a concrete class;
  tests swap its source with a fake, not the repository.
- **A second copy of a domain fact.** The morning window (06–12) or the
  number of event lines per day lives in one place, and everything else reads it.
- **Work in `provideContent`.** It runs on every update; a network call there
  is a slow widget and a battery problem.
- **A feature importing another feature.** Move the shared piece to `core`.
- **Hardcoded colors or `dp` text sizes.** Use the theme and `sp`.
- **Logging health data.** Not at debug level, not in an exception.
- **A `utils`/`helpers` grab-bag.** Put the function next to its caller.

---

## 18. Pull-request checklist

`./gradlew check` covers the mechanical half (§19); these are the things it
cannot see.

- [ ] **Placement**: new code lives where `ARCHITECTURE.md` says; no feature
      depends on another feature; `core/model` stays Android-free.
- [ ] **Visibility**: only the feature surface in §3 is `public`.
- [ ] **State**: application state is persisted by a repository; Glance state
      holds only per-instance UI state; `provideContent` does no I/O.
- [ ] **Sections**: every section renders `Loading`, `Ready`, `NeedsSetup` and
      `Error`, and has a test for each.
- [ ] **Data boundary**: external data is parsed once at the source; models are
      immutable.
- [ ] **Time**: no inline `System.currentTimeMillis()` or system zone.
- [ ] **Accessibility**: content descriptions, 48dp targets, `sp` text, checked
      at the largest font scale.
- [ ] **Battery**: no new periodic job or wakeup without a stated reason.
- [ ] **Tests**: new or changed logic has behaviour-named tests.
- [ ] **Documentation**: every new declaration has a real KDoc; stale comments
      in touched files are removed; `docs/GUIDE.md` covers any new setup step.
- [ ] **Version**: `versionName` is bumped as `AGENTS.md` describes.
- [ ] `./gradlew check assembleDebug` passes, and what was tried on the phone is
      written in the pull request.

---

## 19. Automated enforcement, and what is left by hand

Prefer a check over a paragraph. This is what currently runs, so you know what
review still has to catch.

`./gradlew check` from the repository root runs, in every module, and CI runs
`scripts/dead_code.py` before it:

| Check      | Task            | Enforces                                                      |
| ---------- | --------------- | ------------------------------------------------------------- |
| Formatting | `spotlessCheck` | ktfmt, Google style, for sources, build scripts and `build-logic` |
| Static     | `detekt`        | detekt defaults plus `config/detekt/detekt.yml`                |
| Lint       | `lint`          | Android Lint with `warningsAsErrors = true`                    |
| Tests      | `test`          | Every unit test (§15)                                          |
| Dead code  | `scripts/dead_code.py` | Internal/public declarations and catalog entries nothing uses |

The Kotlin compiler enforces explicit API mode. `.githooks/pre-commit` runs
`spotlessCheck`; `.githooks/pre-push` runs `check assembleDebug`;
`.github/workflows/ci.yml` repeats it on every pull request and on `main`.

**Rules from this document that tools now enforce:**

- Visibility on every declaration (explicit API mode).
- KDoc on public classes, functions and properties (detekt
  `UndocumentedPublic*`).
- `core/model` has no Android dependency (`pivi.jvm.library`).
- Formatting and import order (ktfmt), unused imports included.
- Unused code: private members (detekt), resources in any module (the app's
  Lint run with `checkDependencies`), and internal or public declarations and
  catalog entries (`scripts/dead_code.py`, a name match that errs towards
  "used").

**Deliberately off or relaxed, with reasons** (each also commented in
`config/detekt/detekt.yml` or the build logic):

- detekt `FunctionNaming` ignores `@Composable` (PascalCase by convention);
  `UnusedPrivateMember` ignores `@Preview` (only the IDE calls them).
- `UndocumentedPublicProperty` is off: it also demands KDoc on enum entries and
  self-describing data-class fields. Non-obvious properties get `@property`.
- `LongMethod` and `LongParameterList` ignore `@Composable`, and
  `LongParameterList` ignores `@Inject` constructors: a screen takes one lambda
  per event and a Hilt class takes its dependencies.
- `MagicNumber` ignores property declarations (the name names the number);
  `ReturnCount` excludes guard clauses; `TooManyFunctions` allows 16 per class,
  because a repository is a feature's whole public surface.
- Lint `ObsoleteLintCustomCheck` is off: it fires on lint jars AndroidX ships
  against an older lint API, and lint already skips those checks.
- Lint `NewerVersionAvailable`, `GradleDependency` and
  `AndroidGradlePluginVersion` are off: they ask Maven at build time, so a
  library release would fail an unchanged commit. Dependabot proposes updates.
- Gradle's "no tests discovered" guard is off: Hilt generates test sources in
  every module it is applied to.
- Robolectric runs SDK 36 (pinned in `core/testing`), behind `compileSdk`, with
  the `--add-opens` flag its SDK 36 runtime needs.
- JVM tests use `FakePreferencesDataStore`: the real store renames a temp file
  over an open one, which Windows refuses.

**Still on review, not on a tool:** KDoc on `internal` declarations and whether
any KDoc says something useful, a feature depending on another feature,
whether an abstraction earns its keep, `provideContent` doing I/O, and
accessibility at large font scales.

### Known gaps

- `feature/health/src/samsungHealth` is not compiled in CI (the SDK is a
  manual download); a local build with the SDK is its compile check.
- At 6x6 the calendar's day cells are 48dp wide but shorter than 48dp: six week
  rows, the header and the other sections do not fit otherwise. The 4x5 layout
  is narrower than 48dp per column too.
- The widget at 200% font scale and dark theme on the phone are checked by
  hand on the device, not by a test.

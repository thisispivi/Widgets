# Agent instructions

## Mandatory coding standard

Read [CODING_GUIDELINES.md](./CODING_GUIDELINES.md) completely before editing
code. It is the canonical coding standard for this repository and applies to
every code file, regardless of the size of the change. Existing deviations are
not precedent for new code.

This file holds the workflow rules. `CLAUDE.md` and
`.github/copilot-instructions.md` are thin adapters that point here; put
shared coding rules only in `CODING_GUIDELINES.md` so the assistants cannot
drift apart.

## Repository layout

- `app/` contains the application, `MainActivity`, navigation, the gallery, accounts,
  settings, the background jobs under `refresh/`, and the widget receivers and
  compositions under `widgets/`.
- `core/` contains the modules every feature may use: `model` (pure Kotlin),
  `common`, `designsystem`, `datastore`, and `testing`.
- `feature/` contains one module per data source: `weather`, `calendar`,
  `health`, and `smarthome`.
- `build-logic/convention/` contains the Gradle convention plugins every module
  applies.
- `config/detekt/` holds the detekt overrides; `.githooks/` the git hooks.
- `docs/` contains the user guide.

[ARCHITECTURE.md](./ARCHITECTURE.md) is the map of which module may depend on
which.

## Required verification

Run `python3 scripts/dead_code.py` and `./gradlew check assembleDebug` from the
repository root. `check` runs the Spotless format check, detekt, Android Lint
(warnings are errors, unused resources included), and every unit test across
all modules. `dead_code.py` fails on internal or public declarations and
version-catalog entries nothing uses, which neither tool sees; delete what it
reports. Run `./gradlew spotlessApply` to fix formatting.

The first build points `core.hooksPath` at `.githooks/`: `pre-commit` runs
`spotlessCheck`, `pre-push` runs the dead-code check and `check assembleDebug`.
Gradle needs a JDK 21; without `java` on `PATH`, point `JAVA_HOME` at Android
Studio's bundled JBR before committing, or the hooks fail.

Before opening a pull request, review the branch against the guidelines: in
Claude Code the `guidelines-reviewer` agent (`.claude/agents/`) does it; any
other assistant follows the same steps by hand.

Inspect every changed file before finishing and resolve all guideline
violations introduced or exposed by the change. Behaviour on the phone (widget
taps, permissions, refresh) is not covered by `check`; say in the pull
request what was tried on a device and what was not.

## Visual style

New UI follows the app's own style (the glass components and theme roles in
`core/designsystem`) unless the task says otherwise. A design
borrowed from another project lends its layout, not its look.

## Versioning and releases

`versionName` in `gradle.properties` holds the version, and a change to it is
what triggers a release; `versionCode` is derived from it in `app/build.gradle.kts`.
When CI passes on `main` and that version has no tag yet, the Release workflow
builds the signed APK, tags `v<versionName>`, and publishes the GitHub release
with generated notes and the APK attached. Nobody releases by hand, and nothing
is committed back to `main`.

Every change that reaches `main` bumps the version in the same pull request,
following [Semantic Versioning](https://semver.org/):

| Bump  | When                                                                           | Commit type                                  |
| ----- | ------------------------------------------------------------------------------ | -------------------------------------------- |
| major | Breaking: removed or renamed behavior, config, API, or data users must migrate | `feat!:` or a `BREAKING CHANGE:` footer      |
| minor | A new user-visible feature                                                     | `feat:`                                      |
| patch | A fix, performance work, refactor, or dependency update                        | `fix:`, `perf:`, `refactor:`, `chore(deps):` |
| none  | Docs, tests, CI, or agent configuration only                                   | `docs:`, `test:`, `ci:`, `chore:`            |

- Compare against the last tag (`git describe --tags --abbrev=0`) and pick
  the highest bump the change needs. Bump once per pull request.
- Minor and patch stay below 100, or `versionCode` stops increasing.
- Never create tags, GitHub releases, or changelog entries yourself.
- The pull request title is the release note. The "Version bump" check fails
  when code changes without a bump, unless the title type is `docs`, `test`,
  `ci`, `style`, `build`, or `chore` (but not `chore(deps)`).

## Commits and pull requests

- Use [Conventional Commits](https://www.conventionalcommits.org/). Name
  branches `<type>/<short-description>`.
- The repository owner is the only author. Never add `Co-Authored-By`
  trailers, "Generated with" lines, or any other attribution to commits or pull
  requests.
- Do not bypass git hooks or CI checks.

## Security

Dependabot alerts and security updates are on for Gradle and GitHub Actions;
actions are pinned by commit SHA with the version in a comment.

- Health data never leaves the device and is never logged.
- The release keystore and its passwords live only in GitHub secrets and the
  owner's password manager. Never commit a keystore, `local.properties`, the
  Samsung Health SDK, or a Hue Bridge key.

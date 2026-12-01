# Publishing the repository

## Review on 1 December 2026

- Gitleaks found no secrets in all fetched Git history or in the local working
  tree. Signing keys, `local.properties`, the Samsung Health SDK and environment
  files are excluded from Git. No signing key or SDK archive was found in the
  fetched history.
- The 219 resolved Maven runtime dependencies in the standard release build
  were checked against OSV, with no known advisories returned. This does not
  cover the optional, locally supplied Samsung Health SDK or guarantee that
  undisclosed vulnerabilities do not exist.
- After dependency submission, the wider graph contained 649 Maven coordinates
  and exposed eight advisories in build and test dependencies. Security
  constraints cover the plugin classpath, convention build, Lint, KSP, Hilt and
  Robolectric and the formatter; these tool libraries are not added to the APK.
  The patched per-project inventory contained 640 distinct Maven coordinates,
  with no known advisories returned by OSV and no unresolved configurations.

  | Tool dependency | Patched version |
  | --- | --- |
  | Guava (JVM tools) | 33.8.0-jre |
  | Bouncy Castle provider, PKIX and utilities | 1.85 |
  | jose4j | 0.9.6 |
  | JDOM | 2.0.6.1 |
  | Apache Commons Lang | 3.18.0 |
  | Apache HttpClient | 4.5.14 |

  Android and test configurations use Guava 33.8.0-android. Review these
  constraints when upgrading AGP; remove them once upstream supplies patched
  dependencies in every affected configuration.
- Release workflows, exported Android components, backup exclusions, network
  calls and logging were reviewed. Hue redirects are now rejected and covered
  by a regression test. Hue's unencrypted local API remains a documented
  limitation; see [SECURITY.md](../SECURITY.md).
- The Microsoft and Google artwork license texts are included under
  [LICENSES](../LICENSES/). The Samsung SDK is not included in the repository
  or the standard CI release build.
- Widget images contain fictional documentation data. The review did not
  include a physical-device penetration test, an audit of every dependency's
  source, or a review of every historical CI log and release binary.
- At review time, the owner was the only collaborator; no deploy keys,
  webhooks or Actions artifacts were configured. The repository was still
  private, without branch protection, secret scanning or code scanning.

## Protect `main`

In **Settings → Rules → Rulesets**, create a branch ruleset named `Protect main`:

1. Set enforcement to **Active**, target the default branch (`main`), and leave
   the bypass list empty.
2. Block force pushes and branch deletion; require a linear history.
3. Require a pull request before merging and resolve all review conversations.
   For a solo maintainer, use **zero required approvals**: GitHub does not let
   you approve your own pull request. Require one once a second trusted reviewer
   is available.
4. Require the GitHub Actions checks **verify**, **Secret scan** and
   **Version bump**. Require the branch to be up to date before merging.
5. In **Settings → General → Pull Requests**, allow squash merging and enable
   automatic deletion of merged branches.

Rulesets are available for public repositories on GitHub Free. Private
repositories require a plan that supports them. See GitHub's
[ruleset documentation](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/creating-rulesets-for-a-repository).

## Security settings for public access

In **Settings → Advanced Security** (under **Security and quality**):

- Keep the dependency graph, Dependabot alerts and Dependabot security updates
  enabled. The dependency submission workflow populates the Gradle graph from
  `main`; check that it succeeds.
- Enable **secret scanning**, **push protection** and **private vulnerability
  reporting** when public-repository features become available.
- Enable **CodeQL default setup** for Java/Kotlin and address any findings.
  The local checks do not replace code scanning.

In **Settings → Actions → General**, require approval for workflows from **all
outside collaborators**, keep the default token **read-only**, and leave
**Allow GitHub Actions to create and approve pull requests** disabled. Enable
full-length SHA pinning for actions if that policy is available.

Review collaborators, deploy keys, webhooks, Actions artifacts and historical
logs before changing visibility. Remove any access that is no longer needed.
Repository secrets remain private when source visibility changes; never copy
them into code or public discussions. Rotate any credential if a leak is found.

Change visibility through **Settings → General → Danger Zone → Change
repository visibility**, then enable any protections that were unavailable
while private. Confirm the ruleset and security settings are active.

GitHub documents [secret scanning](https://docs.github.com/en/code-security/how-tos/secure-your-secrets/detect-secret-leaks/enable-secret-scanning)
and [secure Actions settings](https://docs.github.com/en/actions/reference/security/secure-use).

# Security

Security fixes target the latest release. Update to the latest version before
reporting an issue.

## Reporting a vulnerability

Use GitHub's [private vulnerability reporting](https://github.com/thisispivi/Widgets/security/advisories/new).
If reporting is unavailable, contact the owner through the contact details on
[their profile](https://github.com/thisispivi). Do not post credentials, health
data or details of an unpatched vulnerability in a public issue.

Include the affected version, reproduction steps and expected impact. Use
fictional data and remove bridge keys and other credentials from attachments.

## Data and network boundaries

- Health totals and calendar data stay on the device. App data is excluded from
  Android cloud backup and device transfer. Health data must never be logged.
- Weather coordinates and place searches are sent to Open-Meteo over HTTPS.
- The About screen downloads the author's avatar over HTTPS.
- Hue discovery uses local mDNS, with Philips' HTTPS discovery service as a
  fallback. Pairing requires the bridge's physical link button.
- The Hue Bridge is reached only over HTTPS, and cleartext traffic is disabled
  app-wide. The bridge's certificate must name the bridge id discovery
  announced; its public key is pinned at pairing and every later connection
  must present the same key. Pairing is trust on first use: an attacker already
  on the network at that moment could still impersonate the bridge. The key is
  stored in the app's private data directory and never placed in background
  job input. Never expose a bridge to the internet or forward its port.
  HTTP redirects are rejected rather than following an endpoint supplied by
  the bridge or discovery service.
- When the bridge stops answering at its stored address, the app looks it up
  again over mDNS by its id and saves the new address only after the pinned
  key matches there.

## Repository checks

CI scans Git history and the working tree for secrets with a checksum-pinned
Gitleaks binary, then runs the formatting, static analysis, lint and unit tests.
The Gradle wrapper verifies the downloaded distribution's SHA-256 checksum.
Gradle's resolved dependencies are submitted from `main` for Dependabot alerts.

Pull-request workflows use a read-only token and do not receive release
credentials. Signing and release publishing are restricted to `main`.
The Samsung Health SDK and signing keys are not distributed in this repository.

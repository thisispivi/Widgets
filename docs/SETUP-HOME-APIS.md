# Setting up the Google Home APIs

The light button uses the [Google Home APIs for Android](https://developers.home.google.com/apis/android/overview)
(Device & Structure APIs, `OnOff` trait). Two things make this section different from the
others: the SDK is not on a public Maven repository, and the APIs only work for test users of
your own OAuth client. This page covers both.

## 1. Get the SDK

1. Sign in at [Google Home Developers](https://developers.home.google.com/apis/android/sdk) and
   download the Home APIs Android SDK.
2. Install its Maven artifacts into `third_party/home-apis/` in this repository, so that this path
   exists:

   ```text
   third_party/home-apis/com/google/android/gms/play-services-home/17.1.0/
   third_party/home-apis/com/google/android/gms/play-services-home-types/17.1.0/
   ```

   If the download has a different version, change `playServicesHome` in
   `gradle/libs.versions.toml` to match.
3. Build. `feature/smarthome/build.gradle.kts` sees the folder and compiles
   `src/homeApis/kotlin` (the real client) instead of `src/noHomeApis/kotlin` (which only reports
   "SDK missing").

`third_party/home-apis/` is git-ignored: the SDK's terms may not allow redistributing it, and this
repository could be public. The consequence is that **CI and the Release workflow build without
the SDK**, so a release APK has no working light. Either build the release on your machine with
the SDK in place, or, in a private repository, remove the ignore line and commit the folder.

`src/homeApis/kotlin/.../HomeLightControl.kt` was written against the documentation and has not
been compiled against the SDK in CI. The first build with the SDK is where any API drift shows up.

## 2. Create the OAuth client

1. In the [Google Cloud console](https://console.cloud.google.com/), create a project (or reuse
   one).
2. **APIs & Services → OAuth consent screen**: choose *External*, fill in the app name and your
   email, add no scopes, and add your Google account under **Test users**.
3. **APIs & Services → Credentials → Create credentials → OAuth client ID**, type **Android**:
   - package name `dev.pivi.widgets`;
   - the SHA-1 fingerprint of the key that signs the APK.

Each signing key needs its own fingerprint, so add one Android client per key:

```bash
# Debug builds (Android Studio's debug keystore)
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
```

```bash
# Release builds (the keystore from docs/GUIDE.md)
keytool -list -v -keystore release.jks -alias pivi-widgets
```

`./gradlew signingReport` prints the debug fingerprint too.

The Google Home Developer Console registration is only needed to publish on the Play Store; an
unverified app works for up to 100 test users, which covers one owner.

## 3. Grant access on the phone

1. Open the app. In **Setup**, the **Light** row says "Google Home access is off"; tap **Allow**.
2. Google's screens ask for the account (pick the test user) and the home (structure) to share.
3. Back in the app, tap **Choose** and pick the lamp. The list shows every device with the
   `OnOff` trait; Google Home favourites are not exposed to third-party apps.

To revoke: Google Account → Data & privacy → Third-party apps & services, or Google Home →
Settings → Linked apps. The widget then shows the light as needing setup.

## Known limits

- **Speed.** A Hue bulb in Google Home is a cloud-to-cloud device: each command goes app → Google
  → Philips Hue cloud → bridge. The widget switches at once and confirms afterwards; a command
  that takes more than 5 seconds is treated as failed, the switch reverts, and the light shows as
  unavailable until the next read (the next tap, or the hourly refresh).
- **State freshness.** The state is read after each toggle and once an hour. A change made from
  the Hue or Google Home app shows up at the next read, not instantly: there is no background
  subscription, by design (no extra wakeups).
- **One structure.** The Home APIs grant access to one home at a time.
- **One client per process.** The SDK allows a single `HomeClient`; `HomeLightControl` is a
  singleton for that reason.

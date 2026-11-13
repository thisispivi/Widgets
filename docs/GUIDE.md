# User guide

How to install Pivi Widgets, what it asks for and why, and how to set up each
part of the dashboard.

<!-- Screenshots to add from the phone: docs/screenshots/widget-6x6.png,
     widget-4x5.png, widget-dark.png, setup.png. -->

## Install

### From a release

1. On the phone, open the latest release on the repository's **Releases** page
   and download `pivi-widgets-v<version>.apk`.
2. Open it and allow your browser or file manager to install unknown apps when
   Android asks.
3. Later releases install over the previous one. They are signed with the same
   key, so your settings stay.

### From source

With the phone in developer mode and connected over USB or wireless debugging:

```bash
./gradlew installDebug
```

A debug build and a release build are signed with different keys. Android
refuses to install one over the other: uninstall first, and know that this
deletes the app's settings.

## Add the widget

1. Long-press an empty area of the home screen and tap **Widgets**.
2. Find **Pivi Widgets**, then drag **Dashboard** onto the home screen.
3. It takes 6×6 cells. Long-press it and drag the handles to resize it down to
   4×5; the smaller sizes drop the tomorrow row first, then shorten the hourly
   strip.

Any section that shows "needs setup" opens the app on the step that fixes it.

## Permissions

Each one is asked for on the setup screen, next to the section that needs it.
Nothing is requested in the background.

| Permission | Section | Why |
| ---------- | ------- | --- |
| Approximate location, all the time | Weather | Only when you tap "Follow my location": the hourly refresh moves the forecast to where the phone is. Picking a place by name needs nothing. |
| Calendar | Calendar | Reads event titles and colors for the month grid. Nothing about the events leaves the phone. |
| Health Connect: steps, calories, exercise, read in background | Health | Today's totals, refreshed while the app is closed. |
| Google Home | Light | Turns the chosen light on and off. |

## Set up each section

### Weather

Open **Settings → Weather location** and tap **Follow my location**, then
choose **Allow all the time** when Android asks: the forecast then follows the
phone, and the widget shows a pin next to the place. Searching for a place
fixes the forecast there instead. Weather comes from Open-Meteo and refreshes about
every hour when the phone is online. With no network the widget keeps the last
forecast and, once it is over three hours old, says how old it is.

### Calendar

Grant calendar access. Every account synced on the phone is included, Google
accounts too; there is no separate sign-in. Each day shows up to three event
titles with their calendar's color; more turn the last line into "+N more".
**Settings → Calendars** picks which calendars count; by default every visible
one does. Public holidays are off by default; **Settings → Public holidays**
turns on one holiday calendar, in the phone's language when there is one, even
if several Google accounts subscribe to their own copy.

### Health

Samsung Health writes to Health Connect, and the widget reads from it:

1. In **Samsung Health → Settings → Health Connect**, turn syncing on for steps,
   exercise and calories.
2. In Pivi Widgets, grant the Health Connect permissions, including reading in
   the background.

Health Connect gets Samsung Health's data with a delay, so the widget can lag
the Samsung Health app by a few minutes. **Active time** here is the sum of
today's exercise sessions; Samsung's own "active time" is not shared through
Health Connect, so the two numbers can differ. Getting Samsung's exact number
would need the Samsung Health Data SDK, which the app does not use.

Calories are active calories; when there are none for today the widget shows
total calories and labels them "total". Health data never leaves the phone.

### Light

The light needs the Google Home APIs SDK in the build and an OAuth client of
your own; [SETUP-HOME-APIS.md](./SETUP-HOME-APIS.md) walks through both. The
release APK from GitHub is built without the SDK, so on it the light row says
the SDK is missing.

With a build that has it: the light must already be in the Google Home app.
Grant Google Home access when asked, then pick the light in **Settings →
Light**. Hue bulbs are controlled through Google's cloud, so a tap can take a
second or two; the button switches at once and switches back, marked
unavailable, if the light does not answer within five seconds.

## Clock and weather apps

Tapping the time opens the clock app. Tapping the weather opens Samsung Weather,
or a web forecast for your location if Samsung Weather is not installed.
Tapping the health block opens Samsung Health.

## For the maintainer: release signing

The Release workflow signs the APK with a keystore stored in GitHub secrets.
Create it once and keep a copy in your password manager; losing it means every
later release needs an uninstall first.

```bash
keytool -genkeypair -v -keystore release.jks -alias pivi-widgets -keyalg RSA -keysize 4096 -validity 36500
```

Then add four repository secrets: `RELEASE_KEYSTORE_BASE64` (the output of
`base64 -w0 release.jks`), `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`
(`pivi-widgets`), and `RELEASE_KEY_PASSWORD`. Delete the local `release.jks`
once it is saved; it is git-ignored either way.

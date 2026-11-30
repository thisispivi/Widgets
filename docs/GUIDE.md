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

## Add a widget

1. Long-press an empty area of the home screen and tap **Widgets**.
2. Find **Pivi Widgets** and drag one onto the home screen:

   | Widget | Size | Shows |
   | ------ | ---- | ----- |
   | Dashboard | 6×6, down to 4×5 | everything below in one panel |
   | Clock and weather | 4×2 | the date, the time and the current weather |
   | Weather | 2×2, wider for more | the weather, the place and the chance of rain; from 4×2 also today's range |
   | Month | 4×4 and up | the month grid with each day's events |
   | Agenda | 4×3, down to 4×2 | the coming week's events, day by day |
   | Activity | 4×1 | today's steps, active time and calories |
   | Light switch | 1×1 | one tap switches the light |
   | Gmail | 4×3, resizable | the inboxes of your linked Google accounts, each mail with its account's picture |

3. Each one opens its style screen when placed (see
   [Customizing a widget](#customizing-a-widget)); skip it to keep the default
   look.

Any section that shows "needs setup" opens the app on the step that fixes it.

## Permissions

Each one is asked for on the **Accounts** tab, next to the section that needs it.
Nothing is requested in the background.

| Permission | Section | Why |
| ---------- | ------- | --- |
| Approximate location, all the time | Weather | Only when you tap "Follow my location": the hourly refresh moves the forecast to where the phone is. Picking a place by name needs nothing. |
| Calendar | Calendar | Reads event titles and colors for the month grid. Nothing about the events leaves the phone. |
| Samsung Health: steps and activity summary, read only | Health | Today's totals, refreshed while the app is closed. |
| Health Connect: steps, exercise and active calories, read only, also in the background | Health | The same totals when Health Connect is the source. |
| Devices on your Wi-Fi (Android 17+), Hue Bridge link button once | Light | Turns the chosen light or room on and off over the home Wi-Fi. |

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

The health block reads one of two sources. **Settings → Health source** picks
it; **Automatic** (the default) uses Samsung Health when the phone has it and
Health Connect otherwise.

#### Health Connect

Health Connect is built into Android 14 and later and is on the Play Store for
older versions. Google Fit, Samsung Health and most fitness apps write into it,
so this works on any phone. Tap **Allow** on the Health row and grant steps,
exercise and active calories; also allow reading in the background, so the
widget refreshes while the app is closed. Active time here is the sum of the
day's exercise sessions, which can differ from Samsung Health's own number.
Tapping the health block opens Google Fit, or Health Connect without it.

#### Samsung Health

The widget can read Samsung Health directly, through the Samsung Health Data SDK,
so its numbers are the ones the Samsung Health app shows, active time
included. The SDK is a manual download, and until Samsung approves the app as
a partner it reads only with Samsung Health's developer mode on:

1. On the computer, download the Samsung Health Data SDK from
   [developer.samsung.com/health/data](https://developer.samsung.com/health/data)
   (it needs a Samsung account) and copy its
   `samsung-health-data-api-<version>.aar` into `third_party/samsung-health/`.
   The folder is git-ignored; build and install from this checkout.
2. On the phone, open **Samsung Health → Settings → About Samsung Health**,
   tap the version until the developer options appear, and turn on
   **Developer mode (Samsung Health Data SDK)**.
3. In Pivi Widgets, tap **Allow** on the Health row and grant steps and
   activity in Samsung Health's own screen.

The release APK from GitHub is built without the SDK, so on it Automatic uses
Health Connect, and choosing Samsung Health says the SDK is missing. Steps, active time and active calories are the same
three numbers as Samsung Health's own widget, in its colors. Health data never
leaves the phone.

### Light

The light goes through your Philips Hue Bridge on the home Wi-Fi, without
Google's or Philips' cloud, so a tap switches it at once.

1. With the phone on the home Wi-Fi, open the **Accounts** tab and tap **Allow**
   on the Light row: from Android 17 an app needs your consent to reach devices
   on the home network. Then tap **Connect**.
2. Within 30 seconds, press the round link button on top of the Hue Bridge.
   The row says when it is waiting for it.
3. Pick a light or a whole room (a room switches all its lights together).

The app finds the bridge through Philips' discovery service and keeps the key
the bridge issues in its private storage. Away from home the bridge cannot be
reached: the bulb switches at once and switches back, crossed out, after five
seconds. A switch from the Hue remote or app shows up within 15 minutes, or
straight away when you tap the bulb: a tap always reads the light first. If the bridge forgets the app (a reset, or the app removed
in the Hue app), the Light row asks to connect again.

### Mail

The Gmail widget lists the inbox of every Google account you link, newest
first, and puts the picture of the receiving account beside each mail, so
mail to different accounts is told apart at a glance. Tap a mail to read it
whole in the app; **Open Gmail** there opens it in Gmail. The pencil writes a
new mail. It reads only: nothing is sent, deleted or marked from the widget.

Link an account on the **Accounts** tab with **Link account**, pick it in the
system's account list, and allow reading mail. **Add account** links another;
**Unlink** removes one and deletes its stored mail from the phone. If Google
asks for access again (a changed password, or a grant older than a week while
the app is in testing), the Mail row says so; pick the account again.

Google must know the app before it can ask for Gmail access. Once, in the
[Google Cloud console](https://console.cloud.google.com/):

1. Create a project and enable the **Gmail API**.
2. Under **Google Auth Platform → Branding / Audience**, set up the consent
   screen as **External**, leave it **In testing**, and add your own Google
   accounts as **test users**.
3. Under **Data access**, add the scopes `gmail.readonly` and
   `userinfo.profile`.
4. Under **Clients**, create an **Android** client for the package
   `dev.pivi.widgets` with the SHA-1 of the signing key: the release key for
   the GitHub APK, and the debug key (`./gradlew signingReport`) for local
   builds.

Gmail's read scope is restricted: an app in testing works for its test users
only, and Google expires their grant after seven days, so the Mail row asks to
allow it again about weekly. Publishing past testing needs Google's
verification and a security assessment. Mail stays on the phone, in the app's
private storage, is never logged, and is refreshed every 15 minutes on any
network while an account is linked.

## The app

The app opens on **Widgets**: every widget drawn with your data, its size and
what it shows. **Add to home screen** places it (the launcher asks to
confirm), and **Customize** opens the style of each copy already placed.
**Accounts** lists what the widgets read, with **Allow**, **Connect** or
**Choose** to link it and **Clear**, **Manage**, **Disconnect** or **Forget
bridge** to unlink it; a widget section that needs setup opens this tab on its
row. **Settings** holds the rest.

## If the widgets stop updating

Android rations the background time of apps you do not open, and a widget app
is rarely opened. If the widgets freeze until you open the app, open
**Settings → Keep widgets up to date → Allow** to exempt Pivi Widgets from
battery optimization. On Samsung phones also check that it is not in **Settings
→ Battery → Background usage limits → Sleeping apps**.

## Customizing a widget

Each placed widget has its own look. Long-press it and pick the launcher's
**Customize** (or **Settings**) option, or set it right after placing it:

- **Theme**: follow the phone, or always light or always dark.
- **Accent color**: the wallpaper's, or one of eight colors. It marks today,
  the loading bar and the rain drop.
- **Background opacity**: from fully see-through (only the cards stay) to solid.
- **Text size** from 85% to 130%, and the **font**: system, serif or monospace.
  The clock keeps the system font, which a widget cannot change.
- **Corners**: like the launcher, small, or square.
- **Show**: which blocks the dashboard draws (clock, weather, health, light,
  calendar), and how many **events per day** the calendar lists.

Two copies of the same widget can look different. The defaults are the look
the widget had before these options existed.

## Clock and weather apps

Tapping the time opens the clock app. Tapping the weather opens Samsung Weather,
or a web forecast for your location if Samsung Weather is not installed.
Tapping the health block opens Samsung Health, or Google Fit when the totals
come from Health Connect.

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

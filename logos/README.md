# Brand assets

The mark is a letter **P** formed from rounded widget panels. The Android
adaptive icon uses the same geometry, with the system's wallpaper accent and
neutral background; its monochrome layer also supports themed launcher icons.
The standalone artwork uses a representative sage wallpaper palette.

Like [TravelMap](https://github.com/thisispivi/TravelMap/tree/main/logos), the
repository keeps its logos and banners in this directory.

| File | Use |
| --- | --- |
| `logo.svg` / `icon.png` | Square app mark |
| `logo_dark.svg` / `logo_dark.png` | Wordmark for dark backgrounds |
| `logo_light.svg` / `logo_light.png` | Wordmark for light backgrounds |
| `Widgets.svg` / `Widgets.png` | README banner |
| `Widgets_linktree.svg` / `Widgets_linktree.png` | 1920×1080 version of the README banner |

SVG files are editable sources. The wordmarks use Segoe UI with a sans-serif
fallback; PNG exports preserve the lettering on other systems. The README
and LinkTree banner sources reference the dashboard capture in `docs/screenshots/`,
so keep the repository layout when opening them locally. The exported PNGs are
self-contained; copy `Widgets_linktree.png` into LinkTree.

## Widget captures

`docs/screenshots/` contains Android emulator screenshots of all seven widgets
in the app's gallery, rather than illustrations of the UI. Weather, activity,
light and calendar entries are fictional documentation data. No personal health
data, account, Hue Bridge or real bridge key was used.

To refresh them, install the debug APK on a disposable Android emulator, grant
calendar and Health Connect read access, and set up sample data. Open Widgets,
select each widget using the gallery dots, and capture the screen with
`adb emu screenrecord screenshot <absolute-output-directory>`. Rename each
capture to its widget name in `docs/screenshots/`, cropped to the rendered
widget. Exclude the Android status bar, navigation buttons and app controls.
Clip the crop to a rounded rectangle with a 54px radius and transparent corners
before exporting the PNG, so the gallery background does not show outside it.

Export the wordmark SVGs at 1280×256, the square mark at 216×216, and each
banner at its SVG's native dimensions. Open SVG sources in a browser or vector
editor and export to PNG; no generated bitmap is needed to redraw the logo.

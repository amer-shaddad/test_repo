# Moon Countdown (Android)

Enter a birth date, time and place. The app works out the **Sun sign** at birth
(from the Sun's real position, so births near the edge of two signs come out right)
and shows a countdown in days and hours until the **Moon enters that sign**.
While the Moon is in the sign, it counts down to when the Moon **leaves** it.
An optional second counter counts **up** in days and hours from a date you set.

The main screen is deliberately bare: just the numbers (○ = counting to the Moon's
entry, ● = counting to its exit, ↑ = the count-up, ↻ = completed cycles: how many times the Moon has left the sign since the count-up date). Birth details and the count-up
date are under **Settings**, where you can also turn the counters into a
**live wallpaper** and/or a **screen saver**; both update by themselves.
Until you change them, the app starts with built-in default details.

## Install on your phone

1. On your Android phone, open the **Releases** page of this repository and choose
   **"Moon Countdown – latest test build"**.
2. Tap **MoonCountdown.apk** to download it.
3. Open the downloaded file. If Android asks, allow your browser to
   "install unknown apps", then tap **Install**.

Every push rebuilds the app (GitHub Actions → *Build Android APK*) and replaces
the APK on that release. New builds install over old ones and keep your saved details.

## How it works

- Astronomy: [Astronomy Engine](https://github.com/cosinekitty/astronomy) (MIT),
  bundled in `app/src/main/java/io/github/cosinekitty/astronomy/`.
  Tropical zodiac, true equinox of date. Moon sign changes are found to the second.
- Birth place: looked up with the free Open-Meteo geocoding service to get the
  place's time zone, so historical daylight-saving rules are applied. Without
  internet you can pick the time zone by hand.
- `signing/test-release.jks` is a **test-only** signing key so builds can be
  updated in place. Replace it before publishing to the Play Store.

## Build locally

```
./gradlew assembleRelease   # APK in app/build/outputs/apk/release/
./gradlew testDebugUnitTest
```

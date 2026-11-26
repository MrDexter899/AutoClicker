# AutoClicker

A simple Android auto clicker with a floating control panel. Built for games that allow auto clicking: every tap is randomized so the pattern never looks robotic.

Open source under GPL-3.0, offline by design: no internet permission, no ads, no tracking.

## Features

- Works through an Accessibility Service with a floating panel in two rows.
- Numbered tap points that repeat in sequence: 1, 2, 3, then loops.
- Three area shapes per point: point, square, or circle. The tap lands at a random position inside the area every time.
- Per-point delay range: each point has its own min and max wait (ms), and the app picks a random delay inside that range before the next tap.
- Random tap duration.
- Red X button closes everything.

## Requirements

- Android 7.0 (API 24) or higher.
- The Accessibility Service must be enabled for the app after install.

## Build

Standard Gradle project (Android Gradle Plugin 7.4.2, compileSdk 33), with the Gradle wrapper included:

```
./gradlew assembleRelease
```

The release APK must be signed before installing. The signing keystore is private and not part of this repository.

## Download

Pre-built APKs are on the [Releases](../../releases) page.

## License

GNU General Public License v3.0. See [LICENSE](LICENSE).

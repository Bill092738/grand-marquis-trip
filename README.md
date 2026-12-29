<div align="center">

<img src="docs/brand/icon.svg" alt="" width="112" height="112">

# Grand Marquis Trip

**The trip computer your old car never had.**

![Status](https://img.shields.io/badge/status-early%20development-orange)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff)
![Platform](https://img.shields.io/badge/platform-Android%2010%2B-2e7d32)
![Languages](https://img.shields.io/badge/languages-English%20%C2%B7%20%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-555)

[Website](https://bill092738.github.io/grand-marquis-trip/) · [Manual](docs/MANUAL.md) · [使用说明](docs/MANUAL.zh.md)

<img src="docs/manual/en/average.png" alt="Average speed" width="200">
<img src="docs/manual/en/range.png" alt="Estimated range" width="200">
<img src="docs/manual/en/fuel.png" alt="Fill-ups and fuel economy" width="200">

</div>

Grand Marquis Trip turns an Android phone on the dashboard into a trip computer:
speed, distance, time, averages, fuel economy and range. Everything comes from
the phone's GPS and the fill-ups you enter. Nothing is plugged into the car, and
there is no account and no server.

It is named after the car it was built for, a 2001 Mercury Grand Marquis with
needles for gauges and no trip computer. It looks the part, too: a black-and-white
dot display, after the small one between the gauges of a Volkswagen, with keys and
dialogs like an old BIOS. It is meant for any old car in time.

> **Status: early development.** Version 0.2 records trips in the background and
> works out fuel economy, range and cost. It has recorded its first real drives on
> a Meizu 21; a drive of more than two hours is still to be tested. See the
> [changelog](CHANGELOG.md) and the [roadmap](docs/SPEC.md#7-开发顺序建议) (Chinese).

## Contents

- [Features](#features)
- [Install](#install)
- [Where your data goes](#where-your-data-goes)
- [Architecture](#architecture)
- [Building from source](#building-from-source)
- [Project structure](#project-structure)
- [Limitations](#limitations)
- [Documentation](#documentation)
- [License](#license)

## Features

Planned features. Checked ones work today.

- [x] **One large value at a time.** Speed, average, top speed, distance, driving time, economy or range, with three more in small below.
- [x] **Two memories.** *Journey* clears itself after a break of more than two hours, *Total* only by hand.
- [x] **Recording in the background.** It goes on behind Google Maps, with the screen locked, and picks up again if the phone kills the app.
- [x] **Fuel economy.** Enter fill-ups on a large keypad; get mpg per tank and on average, cost per mile and spending by month. Slips are pointed out before saving.
- [x] **Range.** An estimate from the last full tank and the miles since.
- [x] **Backup.** Everything in one file, to save, send and restore. Or erase it all with a button that has to be held for five seconds.
- [x] **Made for the dashboard.** Large text, pure black for OLED screens, and no typing while driving.
- [x] **English and 简体中文**, miles or kilometers.
- [x] **Tracks.** See a trip as a line, and export trips as CSV and GPX.
- [x] **Maintenance.** Reminders by miles or months.
- [x] **Parking spot.** Navigate back to where the car stands.
- [x] **Automatic recording.** Start and stop with the car's Bluetooth.

## Install

There are no packages to download yet: [build it from source](#building-from-source)
and install it over USB. It needs Android 10 or newer with Google Play services.

On the first start the app asks for location, notifications and running in the
background, and says what each is for. The [manual](docs/MANUAL.md) explains the rest.

## Where your data goes

Nowhere, unless you send it: a backup, an export, or the parking spot, which goes to Google Maps when you press P. Trips, tracks and fill-ups stay in the app's private storage on the phone.
The app has no permission to use the internet, and is left out of Android's cloud backup,
because tracks show where you live.

That also means that **uninstalling the app deletes everything**. Save a backup first,
under Settings → Backup, reset.

## Architecture

```text
┌────────────┐  1 fix a second  ┌──────────────────┐  every fix  ┌──────────────┐
│  GPS       │ ───────────────▶ │  TripService     │ ──────────▶ │  Room        │
│  (Fused)   │                  │  Tracker         │             │  (SQLite)    │
└────────────┘                  │  TripMeter       │             └──────┬───────┘
                                └──────────────────┘                    │
                                ┌──────────────────┐                    │
                   fill-ups ──▶ │  Compose UI      │ ◀──────────────────┘
                                └──────────────────┘
```

A foreground service records. Every position is written to the database at once, so a
trip survives the app being killed. The arithmetic for distance and fuel is plain
Kotlin without Android, and tested on its own.

| Layer | Technology |
| --- | --- |
| UI | Kotlin, Jetpack Compose, one activity |
| Font | [Jersey 10](https://github.com/scfried/soft-type-jersey) and [Fusion Pixel](https://github.com/TakWolf/fusion-pixel-font), joined on one grid of dots by [`tools/dots.py`](tools/dots.py) |
| Location | Fused location provider of Google Play services |
| Storage | Room (SQLite) for trips and fill-ups, DataStore for settings |

## Building from source

You need the Android SDK (platform 37.2) and JDK 17 or newer; the one inside Android Studio will do.

```sh
export JAVA_HOME=/path/to/android-studio/jbr
./gradlew installDebug       # build, and install on the connected phone
./gradlew testDebugUnitTest  # distance, speed and fuel rules, text sizes and contrast
```

`./gradlew connectedDebugAndroidTest` tests recording, backup and every page. **Only run it
on an emulator**: it removes the app and its trips.

Android only updates an app signed with the same key. Debug builds use
`~/.android/debug.keystore`. Keep a copy of it, or a build from another computer cannot
be installed without deleting the trips first.

## Project structure

```text
.
├── app/src/main/kotlin/…/tripcomputer/
│   ├── core/         # Distance, fuel and units: plain Kotlin
│   ├── track/        # GPS, the recorder and its foreground service
│   ├── data/         # Database, settings, backup
│   └── ui/           # The display, the keys and all pages
├── app/src/test/          # Unit tests
├── app/src/androidTest/   # Tests on a device
├── app/schemas/      # The database of every version, for migrations
├── docs/             # Manual and specification
├── site/             # The web page, in Kotlin/JS: a build of its own
└── tools/            # Make the font and the icon
```

## Limitations

- **Only what was recorded counts.** Miles driven without starting a trip are missing, and the range is then too high. Go by the fuel gauge.
- **No live fuel economy.** The app does not talk to the car, so economy is known only from one full tank to the next.
- **Tunnels** are added as a straight line once GPS is back.
- **Some phones stop apps in the background.** The app explains the switches to check on Flyme (Meizu); other makers have their own.
- **Not a certified instrument.** Sizes and contrast follow Google's design rules for cars, but it has not been tested to any automotive standard.

## Documentation

| Document | Contents |
| --- | --- |
| [docs/MANUAL.md](docs/MANUAL.md) | How to use the display, fill-ups, backup and reset |
| [docs/MANUAL.zh.md](docs/MANUAL.zh.md) | 使用说明（中文） |
| [site/README.md](site/README.md) | The web page: how it is made and put online |
| [CHANGELOG.md](CHANGELOG.md) | What changed in each version |
| [docs/SPEC.md](docs/SPEC.md) | Specification, decisions and roadmap (Chinese) |

## License

The app's own code is released under the [MIT License](LICENSE) © 2026 Bill Zhao.

The font is not: it is made from Jersey 10 and Fusion Pixel and is under the SIL Open Font License 1.1, like both of them.
Their licenses are in [`app/src/main/assets/licenses`](app/src/main/assets/licenses).

Grand Marquis Trip is a private project and is not affiliated with Ford, Mercury or Volkswagen.

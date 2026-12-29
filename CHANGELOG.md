# Changelog

Notable changes to Grand Marquis Trip, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/): while the version starts with 0,
anything may still change. Minor versions finish a step of the
[roadmap](docs/SPEC.md#7-开发顺序建议) (Chinese); patch versions bring fixes and
smaller additions.

There are no releases to download yet. The versions below are builds from source.

## [Unreleased]

### Added

- **A web page** at <https://bill092738.github.io/grand-marquis-trip/>, where the
  QR code of the receipt leads: what the app does, its display to try and a
  receipt to print, in English and Chinese.
- **Sounds** like those of a car from the 1980s: a tick for every key, two tones
  when a trip starts or a fill-up is saved. They are made in code, follow the
  volume of music and can be switched off in the settings.
- **Tracks**: every trip shows the way it went as a line of dots, north up.
- **Export**: a trip's track as GPX, and all trips as a table (CSV), through the
  phone's share menu.
- **Entertainment**: a section of its own at the top of the settings, for what is
  only for fun and only for a parked car.
- **Trip receipt**: a trip as a slip printed in dots, to send as a picture, with
  the car's year, make, model, trim and engine on it. What is left blank is not
  printed. The track is only printed if you ask for it.
- **Maintenance**: reminders by miles, months or both, with oil change, tire
  rotation, inspection and registration to start from. What is due stands on the
  status line before a trip; there are no notifications.
- **Speed warnings**: one gentle pair of beeps over 70 mph, and over 80 mph a
  harsh one every ten seconds with a red border around the display. Both limits
  can be changed, and the whole thing switched off.
- **Every 20 miles** of a journey a short spoken line: the distance, and in turn
  the time, the average speed or the fuel used. It waits for navigation, speaks
  the app's language, and can be four rising notes instead, or nothing.
- **Home screen widget** with the range and the last trip, in dots like the
  display.
- **Vehicle status** also says whether the last trip was recorded without a gap,
  warns when the phone's location is off or power saving is on, shows how the
  switches on Flyme should look, and opens the phone's power settings directly.
- **Automatic recording** with the car's Bluetooth: a trip starts when the phone
  connects to the chosen device and ends two minutes after it is gone. A trip
  started by hand is only ended by hand. Off until switched on; only then the
  app asks for the permission for nearby devices.
- **Parking spot**: the key P on the display opens Google Maps with the way back
  on foot to where the last trip ended.
- **Rest reminder**: after two hours of driving without a break the display says
  so once, with a gentle beep.
- **Brightness by the light sensor**: bright in the sun, dim at night and in
  tunnels, without jumping at every street lamp. Can be left to the phone.
- **0–60 timer** under Entertainment, 0–100 in kilometers. It starts by itself and
  keeps the best time. For fun only: GPS is too slow to measure it.
- **Station prices**: the stations of the last 90 days by what they charged last,
  the cheapest first.
- **Heading** on the display, as one of eight points and in degrees. Standing, it
  keeps the last one.
- **Altitude** on the display, above sea level. Android 14 and later know it;
  on older phones it is worked out from the GPS height, and marked as estimated.
- **Climb and descent** of the journey or the total under the altitude, of each trip
  on its page and its receipt, and in the exports. GPX has the height of every point.
  Trips recorded before this have none.
- **Fuel cost** of the journey or the total on the display, from the miles and the
  cost per mile.

### Changed

- **Trip receipt**: headed "Trip receipt" instead of the name of the app, which now
  stands in small print at the bottom with its address and a QR code. The picture
  that is sent has a border around the paper, black at night and gray by day.
  In Chinese it no longer thanks for a purchase.
- Settings, vehicle status, maintenance, backup and entertainment are set in
  smaller type with more room between the lines, and the settings are grouped.
  The whole line of a switch can be pressed. The display itself, fuel and trips
  keep their large type.
- The clock shows seconds, and everything on the display changes together with it.
- The three small values stand in the middle of their thirds.

### Fixed

- Numbers stood left of the middle: a little everywhere, and clearly with the
  phone on its side, where the unit pushed them over.

## [0.2.6] - 2026-12-28

### Changed

- The short name under the icon is Marquis instead of GM Trip, which sounded like
  General Motors.

## [0.2.5] - 2026-12-28

### Changed

- The home screen shows the short name GM Trip under the icon. Everywhere else it
  is Grand Marquis Trip.

## [0.2.4] - 2026-12-28

### Changed

- The app is called Grand Marquis Trip on the phone too, in both languages. It
  was "Trip Computer" and "行车电脑". It updates in place and keeps its data.

## [0.2.3] - 2026-12-28

### Added

- The app's code is under the MIT License. The font stays under the SIL Open
  Font License.

### Changed

- The icon is drawn in dots, like the display.
- The README presents the project as Grand Marquis Trip.

## [0.2.2] - 2026-12-28

### Added

- The manual in English, beside the Chinese one.

### Fixed

- In English, the recording status and the GPS status ran into each other. "Not
  recording" is now "Standby".

## [0.2.1] - 2026-12-28

### Added

- Keys and dialogs have a hard gray shadow, as in an old BIOS, to show what lies
  on top. The page behind a dialog no longer goes dark.

### Changed

- A real pixel font, joined from Jersey 10 and Fusion Pixel, for all text.
- Square corners and thick lines everywhere, and one frame around the keypad for
  fill-ups.

### Fixed

- Digits and Chinese had bumps and notches, and the 0 was lopsided: they were
  ordinary letters cut into dots by a filter, which is gone.

## [0.2.0] - 2026-12-27

Fuel complete (step 3), and backup.

### Added

- **Range**, estimated from the last full tank and the miles since.
- **Fuel cost** per mile, spending by month, the price per gallon, and a note on
  the station.
- The **size of the tank** can be set. 19.0 gallons unless changed.
- **Backup**: save everything to a file, send it, and restore it.
- **Erase everything**, held for five seconds and then confirmed. The last
  restore or erase can be undone.
- Three small values under the large one instead of two.
- A manual for the display, in Chinese.

### Fixed

- A fill-up in the middle of a trip now splits its miles. Before, the miles
  after it were missing from the expected odometer reading.

## [0.1.0] - 2026-12-27

The first version: display, recording and history (steps 1 and 2), and fill-ups.

### Added

- **Speed, distance, time and averages** from GPS, one large value at a time,
  after the display between the gauges of a Volkswagen.
- **Recording in the background**, with the screen locked too. A trip goes on by
  itself if the phone kills the app.
- **Two memories**: one for the journey, which clears itself after two hours, and
  one for the total.
- **Trip history** with notes and purpose.
- **Fill-ups** on a large keypad, with fuel economy per tank and on average.
- Text sizes and contrast after Google's design rules for cars, and a pure black
  background.
- English and Chinese, miles and kilometers.

### Fixed

- Speed no longer goes blank for good when the phone corrects its clock on the way.
- The app asks for GPS again after the location service fails.
- Full storage no longer stops a recording.

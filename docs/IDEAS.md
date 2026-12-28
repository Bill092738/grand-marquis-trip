# Ideas proposal · 点子提案

Docs-only proposal branch, written by 圓頭耄耋 on 2026-12-28 at the
author's request. Nothing here is a commitment; each item is a
candidate to pick from, in rough priority order. The app's MFA
character (black-and-white dot display after the small one between
a Volkswagen's gauges, BIOS-like keys and dialogs) is the filter:
ideas that suit that display rank first.

Already on the roadmap (SPEC §7) and not repeated here: track view,
CSV/GPX export, maintenance reminders, parking spot, automatic
recording with the car's Bluetooth.

## Tier 1 — display pages, data already there (an evening's work)

- **Compass page.** GPS bearing as N/NE/E… plus degrees, dot-matrix
  style. The MFA had a direction display; an old car lacks one.
  Below walking speed, hold the last heading instead of spinning.
- **Altitude page.** GPS altitude; use mean-sea-level altitude
  (`Location.getMslAltitudeMeters`, API 34+) where available and
  fall back to ellipsoid height with a marker, since the two differ
  by tens of metres. Show climb/descent for the journey if cheap.
- **Trip cost page.** Distance × cost per mile = what this drive
  cost in fuel. For hauling trips this number matters more than
  mpg itself. All inputs already exist in the fuel records.

## Tier 2 — gentle warnings, modern-car behaviour

- **Rest reminder.** After two hours of continuous driving, flash
  the display once to suggest a break. Pairs with the Journey
  memory's existing two-hour reset logic. One flash, no nagging.
- **Every-20-miles voice (author-specified 2026-12-28).** Each
  time the journey distance crosses another 20-mile mark, speak a
  short line aloud — part celebration of distance covered, part
  anti-fatigue: a voice every ~20 minutes of highway driving keeps
  attention up on long hauls. Design notes: count from journey
  start (the Journey memory, not Total); keep lines short and
  varied so it does not become wallpaper (distance so far, time
  so far, average speed, fuel used — rotate); respect a quiet
  setting and duck under navigation/music audio rather than
  talking over it; language follows the app language.
- **Speed threshold warning (two stages, author-specified
  2026-12-28).** Plain speed thresholds only — no camera database,
  no grey area. New York State highways are 65 mph and patrolled;
  this has real value on the hauling route.
  - Over **70 mph**: one simple spoken reminder, once. It does not
    repeat while speed stays above 70; it re-arms only after speed
    drops back below the threshold (hysteresis a few mph, so it
    does not chatter on rolling hills).
  - Over **80 mph**: a heavier spoken warning plus a red border
    around the display for as long as speed stays above 80. The
    voice may repeat at intervals while above 80; the border
    clears when speed falls back under the threshold.
  Thresholds should be settings with 70/80 as defaults, and the
  whole feature can be switched off.
- **Ambient-light dimming.** Light sensor drives display
  brightness: dim in tunnels, bright in sun. A black-and-white dot
  display's weak point is sunlight readability; this is the fix.

## Tier 3 — practical extras

- **Home-screen widget.** Range and last trip on the launcher,
  dot-matrix styled, without opening the app.
- **Fuel price comparison.** Unit price is already derivable from
  each fill-up; list recent stations by price so the cheap stop on
  a regular route is obvious.
- **Inspection / registration reminders.** A natural extension of
  maintenance reminders: New York inspection sticker yearly,
  registration renewal. Forgetting either is a ticket.

## Tier 4 — fun, clearly labelled

- **0–60 mph timer.** 1 Hz GPS makes it entertainment, not
  measurement; label it as such. A 4.6 V8 Grand Marquis doing this
  is the joke and the point.
- **Trip receipt.** At journey end, render a dot-matrix "receipt"
  image (distance, time, mpg, cost) to share. Best done together
  with the track view. Author addition 2026-12-28: the receipt
  carries a **vehicle information block** the user fills in once
  (year, make, model, trim, engine — e.g. "2001 Mercury Grand
  Marquis GS, 4.6L V8") and can edit per receipt, so the ticket
  names the actual car instead of being generic. Stored with the
  vehicle record; every field optional, blank fields simply do
  not print.

## Where the fun features live (author-specified 2026-12-28)

Entertainment features — the ones not meant to be touched while
driving (trip receipt, 0–60 timer, and kin) — do not sit in the
driving display or its rotation. Their home is the **Settings
screen, pinned at the top as their own entry, visually separate
from the settings below**: a single monochrome dialog-style panel
with a drop shadow, in the app's BIOS/dot-matrix language, sitting
above the ordinary settings list. Tapping it opens the
entertainment section: a menu of those features (generate trip
receipt first among them), each opening its own screen. The
separation is the point — driving functions stay glanceable and
untouchable at speed; parked-car fun is one deliberate tap into a
visibly different place.

## Sound design (author-specified 2026-12-28)

**All sound effects are synthesised in code; no audio files.**
The reference is what a piezo buzzer / beeper can produce: square
and pulse waves, simple beeps, chirps and two-tone chimes — the
vocabulary of 1980s–90s car electronics and BIOS beep codes, which
matches the MFA/BIOS look. Concretely:

- Generate PCM in code (sine/square/pulse oscillators with short
  envelopes) and play through AudioTrack; no bundled samples, no
  licences to worry about, APK stays tiny.
- A small beep vocabulary, consistent everywhere: key press tick,
  confirm two-tone, warning triple-beep, the 70 mph reminder as a
  single polite beep pair, the 80 mph warning as a harsher
  repeating buzz while the red border shows.
- The every-20-miles celebration gets a little rising arpeggio
  (three or four notes) instead of speech if TTS quality on Flyme
  disappoints — decide after hearing both on device. Spoken lines
  remain an option for that one feature; every other sound is
  buzzer synthesis regardless.
- Volume follows media volume, ducks under navigation prompts,
  and a mute setting silences all of it.

## Settings typography (author feedback 2026-12-28)

The vehicle/settings pages currently use the driving display's
large type and feel cramped. Those pages are used parked —
permissions, vehicle information, toggles — so their type can be
smaller and denser, with breathing room between rows, while
keeping the dot-matrix character. The driving display keeps its
large type; glanceability at speed is not negotiable there, and
not needed here.

## Display fixes (author feedback 2026-12-28)

- **Clock shows seconds.** The home clock becomes HH:MM:SS in the
  dot-matrix style.
- **Numerals stay centred.** Three-digit distance values currently
  sit left of centre. The main value (and the small values below)
  must stay optically centred whatever the digit count — one to
  four-plus digits, with or without a decimal point.

## Open questions

- Compass/altitude/cost as extra pages in the existing one-value
  rotation, or a second rotation group? (Author's call; rotation
  length affects glanceability while driving.)
- 20-mile mark: spoken line (system TTS; flexible numbers and two
  languages, but Flyme voice quality needs checking on device) or
  synthesised arpeggio like every other sound?
- Widget: range only, or range + last trip + next maintenance?

## Verification note

Still outstanding from SPEC §6: a drive of more than two hours on
the Meizu 21 to prove Flyme does not kill recording. Tier 2's rest
reminder is a good excuse to run exactly that test.

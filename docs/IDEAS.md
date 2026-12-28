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
  with the track view.

## Open questions

- Compass/altitude/cost as extra pages in the existing one-value
  rotation, or a second rotation group? (Author's call; rotation
  length affects glanceability while driving.)
- Voice lines for the 20-mile mark and speed warnings: recorded
  clips, system TTS, or both? TTS is flexible (numbers, two
  languages) but voice quality on Flyme needs checking on device.
- Widget: range only, or range + last trip + next maintenance?

## Verification note

Still outstanding from SPEC §6: a drive of more than two hours on
the Meizu 21 to prove Flyme does not kill recording. Tier 2's rest
reminder is a good excuse to run exactly that test.

# Unattended agent guide · 无人值守推进指南

Written by 圓頭耄耋 on 2026-12-28 for an agent working overnight
without the author present. Read `docs/IDEAS.md` (this branch) and
`docs/SPEC.md` (main) first. Work the steps below **in order**;
each step is one branch, one PR-sized unit, green before the next
starts. When the night ends or quota runs out, stop at a step
boundary — never mid-step — and write the report (§Report).

## Ground rules

- Branch per step: `feature/<step-slug>` from main. Never commit
  to main directly. Never merge your own PR. **Open every PR as
  you finish its step and leave them all open** — the author
  reviews them together afterwards and gives change requests
  then. Stack PRs in step order where they depend on each other,
  and say so in each PR description. Do not wait for review
  feedback before starting the next step.
- Every step: code + unit tests for pure logic + changelog entry
  under Unreleased + manual update (EN and ZH) if user-visible.
- Pure arithmetic stays Android-free and unit-tested, matching the
  existing Tracker/TripMeter pattern.
- No new third-party dependencies. No internet permission, ever —
  privacy is a feature stated in the README.
- All sound synthesised in code (see IDEAS.md §Sound design). No
  audio assets.
- Strings in English and Simplified Chinese, both, every time.
- If a step needs a design decision IDEAS.md leaves open, pick the
  option marked default there, note it in the report, keep moving.
  Do not stop to ask.
- If a step fails its tests twice, revert that step's branch to
  the last green commit, record why in the report, move on.

## Progress table

| # | Step | Branch | Depends on | Done when |
|---|------|--------|-----------|-----------|
| 1 | Buzzer synth engine | feature/buzzer-synth | — | Oscillator+envelope PCM via AudioTrack; beep vocabulary (tick, confirm, warning, polite pair, harsh buzz, arpeggio); unit tests on waveform/envelope maths; mute setting |
| 2 | Compass page | feature/compass-page | — | Bearing page in rotation; holds last heading at low speed; 8-point + degrees; EN/ZH |
| 3 | Altitude page | feature/altitude-page | — | MSL altitude with ellipsoid fallback marker; journey climb/descent if cheap |
| 4 | Trip cost page | feature/trip-cost-page | — | Journey cost from cost-per-mile; shows — when no fuel data yet |
| 5 | Speed warnings | feature/speed-warnings | 1 | 70 mph one polite spoken/beep reminder, re-arms below threshold with hysteresis; 80 mph heavier warning + red border while above; thresholds in settings, defaults 70/80, feature switchable off; state machine unit-tested |
| 6 | Every-20-miles voice | feature/mile-voice | 1 | Speaks/plays at each 20 journey miles; rotating short lines (distance/time/average/fuel); ducks other audio; quiet setting; TTS if Flyme voice acceptable in code review, else arpeggio — record which and why |
| 7 | Rest reminder | feature/rest-reminder | 1 | Two hours continuous driving → one display flash + soft beep; no repeat nagging |
| 8 | Ambient-light dimming | feature/auto-dim | — | Light sensor drives brightness with smoothing; manual override in settings |
| 9 | Entertainment section | feature/entertainment-section | — | Settings top: pinned monochrome shadowed dialog panel, separate from settings below; opens entertainment menu; empty-state entries wired for steps 10–11 |
| 10 | Trip receipt + vehicle info | feature/trip-receipt | 9 | Dot-matrix receipt image (distance/time/mpg/cost) shareable; vehicle info block (year/make/model/trim/engine) filled once, stored, editable per receipt, blank fields do not print |
| 11 | 0–60 timer | feature/zero-to-sixty | 9 | Entertainment entry; clearly labelled entertainment-grade; best time kept |
| 12 | Track view + export | feature/track-export | — | Trip detail with Canvas track line; CSV summary + GPX export via share sheet (SPEC roadmap step 4) |
| 13 | Parking spot | feature/parking-spot | 12 | Journey end saves parking point; one tap opens Google Maps navigation back |
| 14 | Maintenance + inspection reminders | feature/maintenance | — | By miles/months; inspection/registration yearly items; due state on status line, no notification spam |
| 15 | Home-screen widget | feature/widget | — | Range + last trip, dot-matrix styled; updates on journey end and fill-up |
| 16 | Fuel price comparison | feature/fuel-prices | — | Recent stations by unit price from existing fill-up data |
| 17 | Automatic recording | feature/auto-record | — | Start/stop with chosen car Bluetooth device; BLUETOOTH_CONNECT permission flow; manual override always wins |
| 18 | Keep-alive check page | feature/keepalive-check | — | Battery-whitelist/background-location/notification checks with jump buttons; Flyme manual steps illustrated in text (SPEC §3.6/§6) |
| 20 | Clock seconds + centred numerals | feature/clock-seconds-centring | — | Author feedback 2026-12-28: (a) home clock gains seconds (HH:MM:SS, dot-matrix, ticks in step with recording); (b) three-digit distance values sit left of centre — numerals must stay optically centred at any digit count (1–4+ digits, with/without decimal), on the main value and the small values below. Add layout tests or screenshot checks at several digit counts. |
| 19 | Settings typography rework | feature/settings-typography | — | Author feedback 2026-12-28: vehicle/settings pages use driving-display type sizes and feel cramped. These are parked-car pages (permissions, vehicle info, toggles) — set them in a smaller, denser type scale with proper spacing, still dot-matrix in character. Driving display pages keep their large type untouched. Check both languages and landscape; nothing may clip or crowd. |

**Tonight's priority (author, 2026-12-28): the time-consuming
steps first.** Quota is plentiful until the 06:00 reset and the
author is asleep, so spend the night on the big, slow pieces —
track view + export (12), maintenance (14), entertainment section
+ receipt (9–10), widget (15), keep-alive check (18), automatic
recording (17) — and let the small display pages (2–4) fill gaps
or wait for a cheaper session. Dependencies still bind: buzzer
synth (1) before anything that beeps, entertainment section (9)
before receipt/0–60 (10–11). A sensible tonight order:
1 → 12 → 9 → 10 → 14 → 5 → 6 → 15 → 18 → 17 → 13 → 7 → 8 →
11 → 16 → 19 → 20 → 2 → 3 → 4. Finishing fewer steps green beats more
steps half-done.

## More ideas, not yet specified (pick only after step 18)

- **Speedometer calibration check**: compare GPS speed against a
  user-entered cluster reading at steady speed; report cluster
  error %. Old cars on non-stock tyres lie; this quantifies it.
- **Odometer reconciliation**: prompt monthly to enter cluster
  odometer; show GPS-vs-cluster drift; keeps fuel maths honest.
- **Cold-start note**: first journey of a cold day tagged; winter
  mpg drop becomes visible in monthly stats.
- **Toll log**: quick entry at journey end; hauling routes have
  tolls, cost page should include them eventually.
- **Two-car support**: data model already reserves it (SPEC §5);
  the Kia as second vehicle when the author asks.
- **OBD-II Bluetooth (v2) — parked, device not bought yet**
  (author, 2026-12-28). ELM327 for rpm/coolant/voltage/fault
  codes/instant mpg, to be enabled only after the author buys a
  dongle (auto-sleep model, to avoid draining the battery). Do
  not build, stub, or design around it tonight; the phone-only
  scope stands until the hardware exists.
- **Release pipeline**: tag-triggered GitHub Actions build +
  signed APK on Releases, mirroring MinePractice. Needs the
  author's signing key decision — propose in report, do not build.

## Report (write before stopping, whatever time it is)

Create `docs/overnight-report-<date>.md` on the last step's
branch (or a `docs/overnight-report` branch if no step finished):

1. Steps completed, each with branch name, PR link if opened,
   tests added/passing, and what to look at first.
2. Steps attempted but reverted, with the failure reason.
3. Decisions taken where IDEAS.md left options open, and why.
4. Anything needing the author's hands: real-device checks
   (especially Flyme TTS voice, buzzer volume in cabin, two-hour
   recording survival), signing keys, store questions.
5. Suggested next three steps in order.

The author reads this with morning coffee; make it scannable in
two minutes, details below the fold.

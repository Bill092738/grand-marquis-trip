# Overnight report, 2026-12-28

All 20 steps of the guide are done, each on its own branch with an open pull request.
Nothing was reverted and nothing is merged. The last build is on the Meizu, with its data intact.

**Before anything else**

1. **Sounds and automatic brightness are on by default.** Keys tick now. Both have a switch in the settings.
2. **Nobody has heard any sound yet.** Settings → On the way → the two **Listen** keys.
3. **Automatic recording has never seen a real Bluetooth connection.** It is off until you switch it on.

## Pull requests

They are stacked in this order; in each, look only at its last commit.

| PR | Step | Look at first |
|---|---|---|
| [#1](https://github.com/Bill092738/grand-marquis-trip/pull/1) | 1 Buzzer synth | How it sounds |
| [#2](https://github.com/Bill092738/grand-marquis-trip/pull/2) | 12 Track, GPX, CSV | Menu → Trips → a trip |
| [#3](https://github.com/Bill092738/grand-marquis-trip/pull/3) | 9 Entertainment | Top of the settings |
| [#4](https://github.com/Bill092738/grand-marquis-trip/pull/4) | 10 Receipt, vehicle info | **Database version 3** |
| [#5](https://github.com/Bill092738/grand-marquis-trip/pull/5) | 14 Maintenance | The preset intervals |
| [#6](https://github.com/Bill092738/grand-marquis-trip/pull/6) | 5 Speed warnings | Loud enough at 70 mph? |
| [#7](https://github.com/Bill092738/grand-marquis-trip/pull/7) | 6 Every 20 miles | The voice on Flyme |
| [#8](https://github.com/Bill092738/grand-marquis-trip/pull/8) | 15 Widget | On Flyme's launcher |
| [#9](https://github.com/Bill092738/grand-marquis-trip/pull/9) | 18 Keep-alive check | "Last trip" on the status page |
| [#10](https://github.com/Bill092738/grand-marquis-trip/pull/10) | 17 Automatic recording | **The most delicate one**: exported receiver, shortened trips |
| [#11](https://github.com/Bill092738/grand-marquis-trip/pull/11) | 13 Parking spot | The key P |
| [#12](https://github.com/Bill092738/grand-marquis-trip/pull/12) | 7 Rest reminder | |
| [#13](https://github.com/Bill092738/grand-marquis-trip/pull/13) | 8 Brightness | At night in the car |
| [#14](https://github.com/Bill092738/grand-marquis-trip/pull/14) | 11 0–60 timer | |
| [#15](https://github.com/Bill092738/grand-marquis-trip/pull/15) | 16 Station prices | |
| [#16](https://github.com/Bill092738/grand-marquis-trip/pull/16) | 19 Settings typography | Your feedback: settings, status |
| [#17](https://github.com/Bill092738/grand-marquis-trip/pull/17) | 20 Clock, centring | Your feedback: the display, also on its side |
| [#18](https://github.com/Bill092738/grand-marquis-trip/pull/18) | 2 Compass | |
| [#19](https://github.com/Bill092738/grand-marquis-trip/pull/19) | 3 Altitude | |
| [#20](https://github.com/Bill092738/grand-marquis-trip/pull/20) | 4 Trip cost | |

**Merging**: from #1 upwards, with merge commits and not squashed, deleting each branch after its merge so
that GitHub points the next one at `main`. Squashing would make the rest of the stack conflict.

**Tests**: 105 unit tests and 25 device tests pass (29 and 19 before). The device tests ran on
emulators after every step, never on the phone.

## Needs your hands

In the car:

- [ ] Volume of both warnings at speed, and the voice every 20 miles.
- [ ] Automatic recording: switch it on, choose the radio, close the app, screen off, start the car. After parking the trip should end by itself, two minutes later.
- [ ] A drive of more than two hours, still open from SPEC §6. Afterwards Vehicle status says whether there was a gap. It also proves the rest reminder.
- [ ] Brightness at night. It goes down to 8%.

At the desk:

- [ ] Vehicle status → **Open power settings**: are the three Flyme switches there?
- [ ] The widget on the home screen.
- [ ] Vehicle information for the receipt, and the maintenance dates.

## Decisions taken

You decided before leaving: update the phone in place; voice with the arpeggio as fallback; new pages at the end
of the same rotation. The rest was decided here:

- **Speed warnings are beeps**, not speech. IDEAS.md allows both, its sound section asks for beeps.
- **The voice only works offline.** Some voices send the text to a server; those are not used.
- **Registration is preset to 24 months.** The guide says yearly, but as far as I know New York registers cars for two years. Please check.
- **The track is not on the receipt** unless switched on, as receipts are passed on and it shows where you drive.
- **Cost on the receipt is an estimate**, from the overall cost per mile.
- **Climb and descent were left out**: they need a height with every track point. That is one more column, a small change; see #19.
- **Widget**: range and last trip, no maintenance.
- **Trips and fuel keep the large type**; only pages for a parked car got the smaller one.

## Known limits

- The two hours of the rest reminder start anew if the phone kills the app.
- "Service due" is only shown before a trip, not during one.
- GPX has no speeds, as the format has no field for them.
- The pictures in the manual still show the old display.

## The phone

Updated in place from 0.2.6: 2 trips, 1,760 points, 1 fill-up and both memories compared row by row, all the same.
It was locked, so nothing was seen or pressed on it. The version still reads 0.2.6.

The way back to 0.2.6 needs the old data, as the database is newer now. Both copies, and the old APK, are on the
workstation in `~/grand-marquis-backups/`. They hold your tracks: do not put them in the repository.

## Next three steps

1. **The long drive**, then fix what it shows. Everything above rests on recording that survives.
2. **Version 0.3.0** once the stack is merged, with new pictures in the manual. A release pipeline needs your decision on a signing key: a new one means installing anew once, so make it before the data grows.
3. **Odometer reconciliation**: range, maintenance and cost all rest on miles by GPS, and one reading a month would show how far they drift.

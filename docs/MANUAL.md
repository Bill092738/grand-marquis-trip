# Manual: the central display

English · [中文](MANUAL.zh.md)

For version 0.2.6. The language of the app can be changed in the settings. The pictures show sample data, taken without a GPS position, so the speed reads `---`.

> **Drive safely**: choose what to show before you set off, and only glance at it on the way. Fuel and settings are locked from 5 mph on.

## 1. The display at a glance

| Speed | Average (total) | Estimated range |
|---|---|---|
| ![Speed](manual/en/speed.png) | ![Average speed](manual/en/average.png) | ![Estimated range](manual/en/range.png) |

From top to bottom:

1. **Clock**, with seconds.
2. **Status**: recording on the left (Standby or `Service due`, ● Recording, Paused), GPS on the right. `GPS ±16 ft` means the position is good to about 16 feet; smaller is better.
3. **Name of the value**. `Journey 1` or `Total 2` beside it says which memory the number comes from (section 4).
4. **Main value**, one at a time.
5. **Bottom row**: three more values, see section 3.

`---` means there is no reliable number yet. It is not a fault.

## 2. Keys

| Key | Tap | Hold |
|---|---|---|
| ▲ ▼ | Previous or next value; up or down in the menu | – |
| OK / RESET | Switches between Journey and Total; opens the chosen line in the menu | 2 seconds: clears the current memory |
| Menu | Opens or closes the menu, which closes by itself after 10 seconds | – |
| P | Opens Google Maps with the way back on foot to where the last trip ended. Not there while recording | – |
| Start trip | Starts recording | – |
| Pause, End | Only there while recording | – |

The display itself works too: swipe up or down for ▲▼, tap for OK, hold for RESET.

Holding OK only clears when the main value belongs to a memory: driving time, distance, average, top speed, altitude (its climb and descent) and fuel cost.

## 3. Values

In the order of ▼:

| Value | Meaning |
|---|---|
| Driving time | Hours:minutes. Waiting at a light counts, a pause does not |
| Average economy | From the first full tank to the last. Needs two full fill-ups |
| Est. range | How far the fuel left will go. Needs one full fill-up, see section 6 |
| Distance | |
| Average | Average speed, shown after about 100 m (330 ft). With or without stops, as set in the settings |
| Top speed | |
| Speed | Speed now, from GPS |
| Heading | One of eight points, with the degrees. Known from moving, so standing it keeps the last one |
| Altitude | Above sea level, to the nearest 10 ft (5 m). Where Android does not know it (before Android 14) the app works it out from the GPS height; the display then says "estimated". That adds an error of about 1 ft, 12 ft at the worst in the lower 48 states, to that of GPS itself. Below it stand the climb ▲ and descent ▼ of the current memory. A rise or dip of less than 33 ft (10 m) is not counted, as GPS wanders that much by itself; on a flat road expect up to about 130 ft an hour too much |
| Fuel cost | What the distance cost in fuel, with the cost per mile below. An estimate from past tanks; needs two full fill-ups with their prices |

The app remembers which value was shown last.

**The bottom row** shows the first three of speed, average speed, distance and range, leaving out the one that is the main value. With speed on top it shows average, distance and range; with average on top it shows speed, distance and range.
Distance is labeled `trip mi` or `total mi` after the current memory. OK switches.

## 4. The two memories

| | 1 Journey | 2 Total |
|---|---|---|
| For | This outing | The long run, such as a tank or a month |
| Clears itself | When you set off after more than 2 hours | Never |
| Clear by hand | Switch to it, hold OK for 2 seconds | The same |

Short stops, and several trips recorded one after another, belong to the same journey. Clearing a memory deletes no trips or fill-ups, and deleting a trip does not change the memories.

## 5. Recording a trip

1. In the car, tap **Start trip**. The status changes to `● Recording`.
2. You can switch to Google Maps or lock the screen; recording goes on. A notification shows distance and speed.
3. When you arrive, tap **End**. The trip is under Menu → Trips. Tap it to see its track, add a note or delete it.

The track is drawn with north up: an empty square where the trip started, a full one where it ended. There is no line across a pause. **Export GPX** gives it to another app, such as a map; remember that it shows where you live. **Export CSV** above the list of trips makes one table of all of them, for a spreadsheet. The page of a trip, its receipt and both exports also have its climb and descent (GPX: the height of every point), unless it was recorded before the app kept heights.

If you forget to start, those miles are missing, and **the range will be too high**.

**Automatic recording** (in the settings): switch on **Follow the car**, allow nearby devices, and choose the car from the paired devices. From then on a trip starts when the phone connects to it.

- When the connection is gone for two minutes and the car stands, the trip ends, with the time the connection broke off as its end. If the radio only drops out on the road, recording goes on.
- Your own keys always win: a trip you started yourself is only ended by you, and one you ended does not start again until the phone connects anew.
- It needs location allowed all the time, and on Flyme the switches under Vehicle status.

**On the home screen**: hold an empty spot, choose Widgets and look for Grand Marquis Trip. The widget shows the estimated range and the last trip. It changes when a trip ends or a fill-up is entered, not while driving. Tap it to open the app.

## 6. Fill-ups, economy and range

| Menu | Fuel | Fill-up |
|---|---|---|
| ![Menu](manual/en/menu.png) | ![Fuel](manual/en/fuel.png) | ![Fill-up](manual/en/entry.png) |

With the car stopped, open Menu → Fuel → Add fill-up:

1. **Odometer**: copy it from the dashboard. Until you type, a value starting with `~` shows what it should be about.
2. **Fuel**: the gallons **shown on the pump**, not the size of the tank.
3. **Total**: optional. With it the app works out the price per gallon.
4. **Full tank / Partial**: tap to switch.
5. Change the date or add a note on the station if you like, then **Save**.

If a number looks wrong, the app asks first; you can still save it. Tap a fill-up in the list to change or delete it.

- **Economy**: the miles between two full tanks, divided by the fuel put in since the first. The first full tank is only the starting point, so its gallons do not count. A partial fill-up counts towards the next full one.
- **Range**: (size of the tank + partial fill-ups since − miles driven ÷ average economy) × average economy, rounded down to a multiple of 5. Until there is an average, the EPA's combined 18 mpg is used, and the display says so.
- **Fuel cost** per mile: only counts tanks where every price is known.
- **Station prices**: the stations you noted, by their last price in the past 90 days, the cheapest first, with how much more the others charge. Write a station the same way each time; capitals and spaces do not matter.
- **Monthly**: spending by month, with the number of fill-ups that have no price.

> **The range is an estimate and does not replace the fuel gauge.** What is left is worked out from the miles driven; there is no sensor. Go by the gauge, and do not run the tank down to the range shown.

The tank is set to 19.0 gallons (2001 model). You can change it in the settings.

## 7. Maintenance

With the car stopped, open Menu → Maintenance. Add a reminder from the ones offered, or your own: every so many miles, months, or both, whichever comes first. Enter when it was last done; a new one starts with today and the odometer as it should be by now.

- When something is due, the status line shows `Service due` instead of `Standby`. There are no notifications.
- After the work, tap the reminder, then **Done today** and **Save**.
- Miles are counted from the last fill-up and the trips since, so at least one fill-up is needed.
- The intervals offered are only a start. Check them against your car's manual, and the dates on your inspection sticker and registration.

## 8. Settings

With the car stopped, open Menu → Settings: language, units, average speed with or without stops, dark screen, keep the screen on while recording, sounds, fuel tank, backup and reset.

**Brightness by light sensor** makes the display bright in the sun and dim at night or in a tunnel, a little slowly so that street lamps do not make it flicker. Switched off, the brightness is the one set on the phone. It only affects this app.

**Sounds** are beeps like those of an old car. They follow the volume of music, make music quieter for a moment, and keep low while a navigation app is speaking. Switched off, the app is silent.

Menu → Vehicle status checks location, notifications and running in the background. It also warns when the phone's location is off or power saving is on, and says whether the last trip was recorded without a gap: that is the best sign that every switch is right. For Flyme (Meizu) it shows how the switches the app cannot see should look, with keys that open them. Tapping “Setup not finished” on the display leads there too.

**Speed warnings** go by two limits you set, 70 and 80 mph at first; the app knows nothing about the limit on the road.

- Over the first, one gentle pair of beeps. It comes again only after the car has been more than 3 mph below the limit.
- Over the second, a harsh buzz every 10 seconds and a red border around the display, until the car is slower.

They work behind other apps too while a trip is being recorded. **Listen** plays both, so you can set the volume before driving. With sounds off, only the red border is left.

**Suggest a break after 2 hours**: when you have been driving for two hours, the display says so for a few seconds, with one gentle beep, and does not repeat it. Standing for ten minutes counts as a break; a red light does not.

**Every 20 miles** of the journey (30 km in kilometers) you hear a short line with the distance and, in turn, the time, the average speed or the fuel used. It uses the phone's own voice, in the language of the app, and only one that works without the internet. While a navigation app speaks, it waits. Choose **Notes** for four rising notes instead, or **Nothing**. Without a suitable voice you hear the notes.

The window **Entertainment** at the top is no setting. It leads to what is only for fun and only for a parked car.

- **Trip receipt**: choose a trip with ▲ and ▼, then **Send receipt**. Distance, time, speeds, average economy and the estimated fuel cost are printed. Under **Vehicle information** enter year, make, model, trim and engine: **Save** keeps them for every receipt, **This receipt only** changes just this one. What is left blank is not printed. At the bottom are the name of the app, its address and a QR code of it (the page itself is still to come). The picture that is sent has a border around the paper, black at night and gray by day. **Print the track** is off at first, as it shows where you drove.
- **0–60 timer** (0–100 in kilometers): open it while standing. The clock starts when the car does and stops at the speed; the best time is kept. For entertainment only: GPS reports one speed a second, so it can be off by half a second or more. Use it on a closed road, not in traffic.

## 9. Backup and reset

Under Settings → Backup, reset:

- **Save to a file**: all trips, fill-ups, maintenance, totals and the size of the tank in one file.
- **Send…**: the same file to cloud storage or email. It holds your tracks, which show where you live, so send it only to yourself.
- **Restore a backup**: **replaces** everything in the app with the backup. The app asks first, then starts again.
- **Erase everything**: like the reset button in a car that takes a pin. **Hold it for 5 seconds**, then confirm. Trips, fill-ups, maintenance and totals go; settings and the size of the tank and the vehicle information stay.
- **Undo last change**: appears after a restore or an erase and brings back what was there before. Only the last change is kept.

You cannot restore or erase while recording; end the trip first. Language, units and other settings are not in the backup. Uninstalling the app deletes all data, including the copy for undo, so save a backup first.

## 10. If something looks wrong

| What you see | Why, and what to do |
|---|---|
| `GPS search` | Just opened, no position yet. Wait a moment under open sky |
| `GPS lost` | A tunnel or a garage. Speed shows `---`; the gap is added as a straight line afterwards |
| `GPS poor` | Off by more than 30 m (100 ft). Such positions do not count towards the distance |
| `GPS off` | Allow location under Vehicle status |
| Economy shows `---` | There are no two full fill-ups yet, or an odometer reading is wrong |
| Range is clearly too high | Some driving was not recorded. It is right again after the next full fill-up is entered |
| Fuel or Settings will not open | The car is moving at 5 mph or more. Stop first |
| Recording broke off | Check Vehicle status. On Flyme, also allow starting by itself (允许自启动) and running in the background (允许后台运行) under 耗电和后台 |

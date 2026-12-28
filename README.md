# Trip Computer · 行车电脑

An Android app that gives an old car the trip computer it never had: speed, distance, time and
averages from the phone's GPS, recorded in the background. No OBD, no account, no server.
Built for a 2001 Mercury Grand Marquis; meant for any old car later.

给没有行车电脑的老车用的安卓应用：用手机 GPS 显示速度、里程、时间和平均速度，并在后台记录行程。
不接 OBD，没有账号，没有服务器。目前为一辆 2001 年 Mercury Grand Marquis 自用，将来可用于其他老车。

The screen works like the small black-and-white display between the gauges of a Volkswagen: one value
at a time, ▲▼ to change it, OK to switch between this journey (1) and the total (2), OK held for two
seconds to clear. 界面仿大众仪表中间的黑白液晶屏：▲▼ 换项目，OK 切换本次（1）和累计（2），按住 2 秒清零。

**Status / 进度**: speed display, trip recording, history, fill-ups and average fuel economy work. So do range, fuel cost, backup and reset.
Track view, export and maintenance come next. English by default, Chinese in the settings.
速度显示、行程记录、历史、加油录入、油耗、续航、油费、备份与重置已完成；轨迹、导出、保养提醒待做。默认英文，设置里可换中文。
How to use it: [manual](docs/MANUAL.md) · [使用说明](docs/MANUAL.zh.md). The full plan is in [docs/SPEC.md](docs/SPEC.md) (Chinese).

## Build · 构建

Needs the Android SDK (platform 37.2) and JDK 17 or newer; the one inside Android Studio will do.

```sh
export JAVA_HOME=/path/to/android-studio/jbr
./gradlew installDebug              # build, and install on the connected phone
./gradlew testDebugUnitTest         # distance, speed and fuel rules, text sizes and contrast
./gradlew connectedDebugAndroidTest # recording, fill-ups, every page; on an emulator: it removes the app and its trips!
```

Android only updates an app signed with the same key. Debug builds use `~/.android/debug.keystore`:
keep a copy, or a new computer cannot update the app without deleting its trips.
更新应用必须用同一个签名，请备份 `~/.android/debug.keystore`，否则换电脑后只能卸载重装，行程会丢。

## Where things are · 代码位置

`core/TripMeter.kt` turns GPS fixes into distance, `core/Fuel.kt` fill-ups into mpg. `track/` has the recorder and its foreground
service. `data/` is the database (Room) and settings. `ui/` is Jetpack Compose.

The text is set in a pixel font made by `tools/dots.py` from [Jersey 10](https://github.com/scfried/soft-type-jersey) (Latin, digits)
and [Fusion Pixel](https://github.com/TakWolf/fusion-pixel-font) (Chinese), both under the SIL Open Font License, as is the result.
The licenses are in `app/src/main/assets/licenses`.

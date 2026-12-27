# Grand Marquis Trip Computer — 项目规格

给 2001 年 Mercury Grand Marquis（机械仪表盘、无行车电脑）补现代行车电脑功能的安卓 App，运行在魅族 21（Flyme，有 Google Play 框架）上，手机放仪表台支架、蓝牙连车机。作者工作站是 Ubuntu。本文档是给协作 agent 的完整规格：照着做即可，设计决策已定，不需要重新讨论；遇到与真机行为冲突处，以真机为准并回写本文档。

> 本文是最初的规格，已按实现回写。标「回写」的地方与原文不同，原因写在旁边。

## 0. 背景与边界

- 回写：将来可以服务所有没有行车电脑的老车，目前是自用。应用 ID、名称不绑定车型，大侯爵只是默认车辆。
- 回写：界面中英双语，跟随系统，也可在系统设置里单独为本应用选语言。

- 车：2001 Mercury Grand Marquis，4.6L V8，机械仪表（有 Trip 里程表但无平均油耗/续航/平均速度显示），前任车主改了蓝牙中控，无 CarPlay/Android Auto。官方油耗城市 16 / 高速 23 MPG。日常车是 2020 Kia，本 App 只服务大侯爵，但数据模型预留多车（见 §5）。
- 手机：魅族 21，骁龙 8 Gen 3，GPS 双频 L1+L5 + 北斗三频 + Galileo + GLONASS，Flyme 系统，带完整 Google Play 框架。在美国使用，GPS 无任何问题；蜂窝频段不全与本 App 无关。
- **v1 是纯手机版，不接 OBD。** 已评估：有线 OBD→USB 与充电冲突（单 USB-C 口）且走线麻烦；蓝牙 ELM327 是将来 v2 的事。v1 的核心三件套（里程记录、油耗计算、行程定位）全部由 GPS + 手动加油记账完成，OBD 对这三件套没有增益（2001 福特标准 PID 大概率读不到油位，续航只能靠记账推算；瞬时油耗靠 MAF 推算不如记账准）。
- 导航不自己做：需要时一键跳 Google Maps。App 本体是仪表盘 + 记录仪。
- 自用，不上架 Play Store，不需要开发者账号。debug 签名即可长期使用。
- 行车安全：界面大字、少交互，设计目标是「上车自动跑、全程不用碰」。纽约州对开车用手机执法严。

## 1. 作者要装的工具（Ubuntu 工作站）

1. **Android Studio**（Linux 版，官网 developer.android.com/studio 下载 tar.gz，解压运行 `bin/studio.sh`）。自带 JDK，不用单独装 Java。首次启动会引导下载 Android SDK（选最新稳定版，API 35/36 均可）和 Platform-Tools。
2. **真机调试**：魅族 21 开开发者模式（设置→关于手机→连点版本号）+ USB 调试。Ubuntu 上若 `adb devices` 认不到手机，加 udev 规则：`sudo nano /etc/udev/rules.d/51-android.rules`，写入魅族厂商 ID（2a45）一行 `SUBSYSTEM=="usb", ATTR{idVendor}=="2a45", MODE="0666", GROUP="plugdev"`，然后 `sudo udevadm control --reload-rules`，重插线。手机上弹出 RSA 授权时点允许。
3. 不需要装：单独的 JDK、Gradle（项目自带 wrapper）、模拟器（可选，KVM 加速下跑 UI 没问题，但 GPS/保活必须真机测）。
4. 可选：`scrcpy`（apt 装），把手机画面投到工作站上调试界面，省得低头看手机。

## 2. 技术栈（已定）

- 语言：**Kotlin**。UI：**Jetpack Compose**（Material 3）。单 Activity。
- 架构：轻量 MVVM——ViewModel + StateFlow，协程做异步。不上 Hilt/依赖注入框架，手写装配；不上 Navigation 组件（页面少，用状态切换）。
- 定位：**FusedLocationProviderClient**（play-services-location）。手机有 Play 框架，这是最省电最稳的选择。不要用原生 LocationManager 做主通道。
- 后台：**Foreground Service**，`foregroundServiceType="location"`，常驻通知显示当前行程里程/速度。行程记录的全部逻辑在 Service 里，Activity 只观察状态——切到 Google Maps 导航时记录不能停。
- 存储：**Room**（行程、轨迹点、加油记录三张表）+ **DataStore**（设置项）。全部本地，无服务器、无账号、无云同步。
- minSdk 29（Android 10），targetSdk 用当前最新。魅族 21 是 Android 13+，不用照顾老系统。
- 依赖只用官方 Jetpack + Play Services Location，不引入第三方库（地图轨迹回放 v1 用自绘 Canvas 折线，不接 Maps SDK，免 API key）。

## 3. 功能规格 v1

### 3.1 主仪表盘（默认页，横竖屏都支持，横屏优先布局）
- 当前速度：超大数字，mph 为主（可切 km/h），GPS 速度，静止时显示 0 不漂移。
- 本次行程：里程（mi，1 位小数）、行程时间、平均速度（行驶中平均与含停车平均各一个，或只显示含停车的，二选一在设置里）、最高速度。
- 油耗区：最近一次加满算出的 MPG、累计平均 MPG、估算剩余续航（见 §4.2）。
- 状态行：GPS 精度（米）、定位状态、记录状态（记录中/暂停/未开始）。
- 大按钮：开始/结束行程（自动模式下可隐藏）。夜间自动暗色（跟随系统或按时间），亮度不刺眼。

### 3.2 行程记录
- 手动开始/结束；自动模式（v1.1 可后加）：连上指定蓝牙车机自动开始、断开自动结束并保存。用 BluetoothDevice 连接广播实现，需要 BLUETOOTH_CONNECT 权限。
- 记录轨迹点：每 1 秒或移动 5 米记一点（lat/lon/速度/航向/精度/时间戳），存 Room。
- 行程结束生成摘要：起止时间、里程、时长、平均/最高速度、轨迹图（Canvas 折线）、可填备注（如「拉行李去纽约」）、可标记用途（个人/任务）。
- 历史列表：按时间倒序，点进详情；导出 CSV（行程摘要）和 GPX（轨迹）经系统分享菜单。

### 3.3 加油记账与油耗
- 录入：日期时间（默认现在）、加仑数、总价（自动算单价）、当前总里程表读数（odometer，手动填）、是否加满（默认是）、加油站备注可选。
- 油耗算法见 §4.2。界面显示：每次加油算出的区间 MPG、累计 MPG、每英里成本、月度油费统计（简单列表即可）。
- 续航估算：油箱容量 19 加仑（大侯爵标准油箱，设置里可改）；剩余油量 = 油箱容量 + 加满之后零星加入的油 − 估算消耗（里程 ÷ 累计 MPG），续航 = 剩余油量 × 累计 MPG。攒够两次加满之前，暂用 18 MPG（官方 16/23 的中间值）。明确标注「估算」。（回写：原文公式刚加满时剩余为 0。）

### 3.4 保养提醒（简单版）
- 按里程/时间提醒：机油、轮胎换位、年检等，用户自建条目（名称、间隔里程或月数、上次做时的里程/日期）。到期在主界面状态行提示。不做推送轰炸。

### 3.5 停车位置
- 行程结束自动保存停车点；主界面一键「导航回停车点」跳 Google Maps。

### 3.6 设置
- 单位（mph/km/h、加仑/升）、油箱容量、自动记录开关与目标蓝牙设备、屏幕常亮开关、夜间模式。
- **保活检查页**（重要，见 §6）：检测电池优化白名单、后台定位权限、通知权限，未通过的给跳转按钮；附 Flyme 手动设置说明（自启动/后台运行/耗电管理三个开关的位置）。

## 4. 核心算法

### 4.1 里程积分与滤波
- 用相邻定位点距离累加（Haversine 或 Location.distanceTo）。
- 丢弃：精度 > 30 米的点；时间不前进的点；隐含速度 > 200 mph 的跳变点。
- 静止漂移抑制：GPS 速度 < 1 mph 时不累加里程，速度显示归零；车重新开动时，把离开停车点的净位移一次补上，慢速挪车不会丢。（回写：原文还要求位移 < 精度半径，但抖动偶尔会超出半径，停车一小时里程会慢慢变多。位移超过 50 米仍然计入。）停车场挪车这种低速段允许少量误差，优先保证静止不涨里程。
- 信号中断（隧道）超过 10 秒：按直线距离补上。（回写：丢弃会少算整段隧道。）
- 最高速度：连续两次定位都达到才算，避免单点尖峰。（回写）
- 预期精度：高速误差 < 1%，市区高楼/隧道段靠滤波兜底。里程同时用速度积分交叉校验，偏差大时以距离累加为准并在日志里记一笔（调试期）。

### 4.2 油耗（记账法，最准）
- 只在两次「加满」之间结算：区间 MPG = 两次加满间的里程（odometer 差优先，GPS 里程兜底）÷ 第二次加满加入的加仑数。中间的非加满记录并入区间。
- 累计 MPG = 总里程 ÷ 总加油量（首尾加满法）。
- 每英里成本 = 区间油费 ÷ 区间里程。
- 录入校验：odometer 必须递增，异常时警告但允许保存（作者可能填错，数据可编辑）。

## 5. 数据模型（Room）

- `Vehicle(id, name, tankCapacityGal, odometerOffset)`——v1 只建一辆大侯爵，表结构预留多车。
- `Trip(id, vehicleId, startTime, endTime, distanceMi, maxSpeedMph, avgSpeedMph, note, purpose, startLat/Lon, endLat/Lon)`
- 回写：`Trip` 另有 `movingMs`（行驶时间）、`pausedMs`、`pausedAt`、`segment`（每次暂停加一，轨迹不跨暂停连线）、`speedDistanceMi`（速度积分，用来校验）。记录中 `endTime` 为空，每个定位点都落盘，进程被杀后 30 分钟内自动接着记。
- `TrackPoint(id, tripId, segment, timestamp, lat, lon, speedMph, bearing, accuracyM)`——tripId 索引；长行程约 3600 点/小时，存储无压力。
- `FuelRecord(id, vehicleId, timestamp, gallons, totalCost, odometerMi, isFullTank, stationNote)`
- `MaintenanceItem(id, vehicleId, name, intervalMi, intervalMonths, lastDoneOdometerMi, lastDoneDate)`
- 全部数据可导出（CSV/GPX）也可整库备份（复制 Room 数据库文件经分享菜单），换手机不丢账。

## 6. 权限与保活（最大的坑，重点）

- 运行时权限：`ACCESS_FINE_LOCATION`、`ACCESS_BACKGROUND_LOCATION`（安卓 11+ 必须引导用户去设置页手动选「始终允许」，App 内弹窗给不了）、`POST_NOTIFICATIONS`（安卓 13+）、自动记录需要 `BLUETOOTH_CONNECT`。
- 前台服务通知常驻，显示里程和速度——既是系统要求，也是防杀手段。
- **Flyme 特有**：国产 ROM 后台管理激进。必须引导作者手动开：应用管理→自启动允许、后台运行允许、耗电管理设为「不限制」，并加入电池优化白名单。保活检查页（§3.6）逐项检测+跳转；检测不到的（Flyme 私有开关）给图文说明。
- 屏幕常亮：记录中用 `FLAG_KEEP_SCREEN_ON`（支架上插着电用），设置可关。
- 验收标准：一次 2 小时以上真实驾驶（含切到 Google Maps 导航、锁屏一段时间）行程记录完整不断。模拟器测不了这个，必须真机长测迭代。

## 7. 开发顺序建议

1. 项目骨架 + 权限引导 + 主仪表盘（速度/里程实时显示）——第一个晚上，真机上看到数字跳。
2. 前台服务 + 行程记录 + 历史列表——保活在这一步真机长测。
3. 加油记账 + 油耗/续航显示。
4. 轨迹回放、导出、保养提醒、停车位置、保活检查页。
5. 自动记录（蓝牙触发）放最后，它是锦上添花不是核心。

## 8. 将来 v2（不在 v1 范围，勿提前做）

- 蓝牙 ELM327 OBD：转速、水温、电压、故障码、MAF 推算瞬时 MPG。注意适配器自动休眠防亏电、与车机蓝牙双连接。
- HUD 模式、超速提醒、急加速/急刹记录。
- 与 Kia 共用多车切换。

---

*规格由圆头耄耋于 2026-12-27 与作者讨论后整理。*

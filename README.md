# Signaling

**Android cellular signaling replay viewer · Android 蜂窝信令回放工具**

在手机上查看一段 4G/5G 会话中的无线参数、信令消息和关键事件。打开内置的合成 5G 样例即可上手，也可以导入自己的结构化 JSON 回放。

Explore radio parameters, signaling messages, and key events from a 4G/5G session on your phone. Start with the built-in synthetic 5G session or import a structured JSON replay.

[中文](#中文) · [English](#english) · [空口信令采集 / Live capture](#live-capture)

## 界面预览 / Screenshots

<p>
  <a href="docs/screenshots/params.png"><img src="docs/screenshots/params.png" width="220" alt="Params screen showing radio access, RRC state, SS-RSRP, SS-SINR, and downlink throughput"></a>
  <a href="docs/screenshots/signals.png"><img src="docs/screenshots/signals.png" width="220" alt="Signals screen showing synthetic RRC and NAS messages with direction and replay time"></a>
  <a href="docs/screenshots/events.png"><img src="docs/screenshots/events.png" width="220" alt="Events screen showing synthetic connection, registration, and throughput milestones"></a>
</p>

参数、信令和事件页面均使用内置合成数据，在 Android 14 模拟器上实拍。

The Params, Signals, and Events screens use the built-in synthetic session, captured on an Android 14 emulator.

## 中文

Signaling 把一份已结构化的蜂窝信令记录放进同一条时间轴，便于对照「发生了什么」和「当时的无线参数是多少」。公开版适用于查看现场导出的回放、演示连接与注册流程，以及用合成数据复现分析过程。普通 Android 手机即可运行，无需 root，回放在本机离线完成。

### 功能

| 页面或操作 | 用途 |
| --- | --- |
| **Params 参数** | 查看播放位置上的最新无线参数，例如接入制式、RRC 状态、信号强度和吞吐量。可回拖时间轴，查看参数在某个信令发生前后的差异。 |
| **Signals 信令** | 按时间查看 RRC、NAS 等消息。样例展示上行与下行方向，支持在当前页搜索和点开详情。 |
| **Events 事件** | 查看会话中的关键节点，例如 RRC 连接建立、5G 注册完成。可用同一条时间轴与信令、参数对照。 |
| **Demo、Play** | 打开内置样例。默认定位到会话末尾，便于浏览完整记录。点 **Play** 从头播放，也可以拖动进度条定位。 |
| **Import、Export** | 通过 Android 系统文件选择器打开或保存 JSON。导出保存当前打开的完整会话，方便在另一部手机上复现。 |

### 技术与数据格式

- 应用使用 Java 和 Android SDK 原生界面，支持 Android 8.0（API 26）及以上版本。
- 应用将内置样例和导入文件交给同一个 JSON 解析器，再按时间戳更新参数、信令和事件视图。
- 回放格式使用相对毫秒时间戳。参数按键更新，信令和事件作为时间轴条目保留。可按格式编写自己的数据转换脚本。 [回放格式说明](docs/replay-format.md) · [合成样例 JSON](app/src/main/assets/demo.json)

### 从源码构建

安装 JDK 11 或 17、Android SDK Platform 31。用 Android Studio 打开仓库根目录，或配置 `JAVA_HOME` 和 `ANDROID_HOME` 后运行仓库自带的 Gradle Wrapper。

```sh
# macOS / Linux
./gradlew :app:assembleDebug

# Windows
.\gradlew.bat :app:assembleDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。打开应用后选择 **Demo** 即可体验。

## English

Signaling places structured cellular signaling on a shared timeline so you can correlate messages and milestones with radio parameters at a selected point in time. The open-source viewer can be used to review exported field sessions, demonstrate connection and registration flows, or reproduce an analysis with synthetic data. Replay runs offline on a standard Android phone and requires no root access.

### Features

| Screen or control | What it shows |
| --- | --- |
| **Params** | The latest values at the selected playback position, such as radio access technology, RRC state, signal strength, and throughput. Scrub the timeline to compare values before and after a message. |
| **Signals** | Timestamped messages such as RRC and NAS. The demo includes uplink and downlink examples. Filter the current page or tap a row to inspect it. |
| **Events** | Session milestones such as RRC connection setup and 5G registration. Correlate them with the Signals and Params screens on the same timeline. |
| **Demo and Play** | Load the built-in example. It opens at the end so the complete session is immediately available. Tap **Play** to start from the beginning or scrub to a specific point. |
| **Import and Export** | Open or save a JSON document through the Android file picker. Export preserves the complete open session for replay on another device. |

### Technology and replay format

- The app is built with Java and native Android SDK views and supports Android 8.0 (API 26) or newer.
- Built-in and imported sessions use the same JSON parser and timestamp-driven view updates.
- The versioned replay format uses relative timestamps in milliseconds. Parameters update by key, while signals and events remain timeline entries. Use the schema to build an adapter for your own data. [Format specification](docs/replay-format.md) · [Synthetic example JSON](app/src/main/assets/demo.json)

### Build from source

Install JDK 11 or 17 and Android SDK Platform 31. Open the repository root in Android Studio, or set `JAVA_HOME` and `ANDROID_HOME` and run the included Gradle wrapper.

```sh
# macOS / Linux
./gradlew :app:assembleDebug

# Windows
.\gradlew.bat :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Open the app and select **Demo** to try it.

<a name="live-capture"></a>

## 实时空口信令采集 / Live Android air-interface capture

**如果你需要从 Android 手机上采集和读取空口信令，欢迎联系我。** 沟通时可以附上手机型号、芯片平台、Android 或 ROM 版本，以及你想采集的信令类型或指标，方便判断设备适配和可用的采集方案。 [GitHub @limings](https://github.com/limings) · [提交咨询](https://github.com/limings/signaling/issues/new)

**If you need to capture and read air-interface signaling directly from an Android phone, get in touch.** Include the phone model, chipset, Android or ROM version, and the messages or metrics you need so we can discuss device compatibility and capture options. [GitHub @limings](https://github.com/limings) · [Open an inquiry](https://github.com/limings/signaling/issues/new)

## 许可证 / License

[MIT](LICENSE) · [Gradle Wrapper third-party notice / 第三方许可说明](THIRD_PARTY_NOTICES.md)

# Signaling

Signaling is an Android viewer for structured cellular signaling sessions. Replay
a built-in synthetic 5G session or open a JSON document from your device. The app
runs offline and requires no root access or Android permissions.

Signaling 是 Android 信令回放工具。可以用内置的合成 5G 会话体验三个
页面，也可以导入结构化 JSON 在本机查看。应用无需 root 或额外权限。

## Use the app

- **Demo** opens the included synthetic session. The screen starts at the end so
  you can explore all three pages immediately.
- **Params** shows the latest value of each parameter at the selected time.
  **Signals** and **Events** show entries up to that point in reverse order.
- Use **Play** or drag the timeline to move through the session. Tap a row for
  details or use the filter to search the current page.
- **Import** opens a JSON replay through the Android document picker. **Export**
  saves the complete open session regardless of the active tab or filter.

See the [replay format](docs/replay-format.md) and the
[demo JSON](app/src/main/assets/demo.json) to write your own adapter or fixture.

## Build from source

Install JDK 11 or 17 and Android SDK Platform 31. Set `JAVA_HOME` and
`ANDROID_HOME` or open the repo directly in Android Studio and select the SDK
there. Run the checked-in Gradle wrapper from the repository root.

```sh
./gradlew :app:assembleDebug
```

On Windows run `gradlew.bat :app:assembleDebug`. The installable debug APK is
written to `app/build/outputs/apk/debug/app-debug.apk` and supports Android 8
(API 26) or newer.

## License

[MIT](LICENSE). The [Gradle wrapper notice](THIRD_PARTY_NOTICES.md) covers the
checked-in build tooling.

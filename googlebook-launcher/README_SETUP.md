# Googlebook OS Launcher (Android 11–16+)

## 1. Gemini API Key Setup
1. Copy `local.properties.example` to `local.properties`.
2. Set `GEMINI_API_KEY=your_actual_key` (leave `sdk.dir` pointing to your Android SDK).
3. Sync & build in Android Studio (`compileSdk = 35`, `minSdk = 30`, `targetSdk = 35`).

## 2. Required Android Permissions
- `QUERY_ALL_PACKAGES`: Declared in `AndroidManifest.xml` so `LauncherApps` can enumerate all installed user & work profile apps on Android 11+.
- `SYSTEM_ALERT_WINDOW`: Grant via **Settings > Apps > Googlebook OS Launcher > Display over other apps** (or from Quick Settings -> Overlays). Enables cross-app **Magic Pointer** region selection and the floating **Window Chrome** pill.
- `BIND_APPWIDGET`: Standard launcher flow uses `AppWidgetManager.ACTION_APPWIDGET_BIND` per widget, or grant once via ADB for instant one-click pinning:
  ```bash
  adb shell appops set com.googlebook.launcher BIND_APPWIDGET allow
  ```
- `PACKAGE_USAGE_STATS` (Optional, for **Continue on** recent app ordering): Grant in **Settings > Apps > Special app access > Usage access**.
- `RECORD_AUDIO`, `READ_EXTERNAL_STORAGE` (Android 11–12), & `READ_MEDIA_IMAGES` (Android 13+): Prompted automatically when opening **Rambler** voice dictation or **Quick Insert -> Files**.

## 3. Enabling True Freeform Multi-Window Mode (Android 11–16+)
On Android 11–16+ devices, enable freeform desktop windows in **Developer Options** OR run these ADB commands:
```bash
adb shell settings put global enable_freeform_support 1
adb shell settings put global force_resizable_activities 1
# Android 12+ only (harmlessly ignored on Android 11):
adb shell settings put global enable_non_resizable_multi_window 1
adb shell appops set com.googlebook.launcher SYSTEM_ALERT_WINDOW allow
adb reboot
```
On Android 15 QPR1+ / Android 16 devices with **Desktop Windowing** on external displays or tablets, also enable **Enable freeform windows on secondary display** in Developer Options.

<!-- GLOW-LABS-README:START -->
<div align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=rect&height=210&color=0%3A052E2B%2C55%3A0F766E%2C100%3A14B8A6&text=FINANCE%20PRO&fontSize=56&fontColor=FFFFFF&fontAlignY=42&desc=Your%20money.%20Your%20clarity.&descAlignY=68&animation=fadeIn" alt="Finance Pro — Your money. Your clarity." />

  <h3>A native Android workspace for everyday personal finance.</h3>
  <p>Track what comes in, understand what goes out, and keep your financial life organised.</p>

  <p>
    <a href="https://github.com/Vvixek-Personal/Finance-Pro"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Finance-Pro?style=flat-square&logo=github&label=stars" alt="Stars"></a>
    <img src="https://img.shields.io/github/commit-activity/t/Vvixek-Personal/Finance-Pro?style=flat-square&logo=git&label=commits" alt="Commit activity">
    <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Finance-Pro?style=flat-square&logo=github&label=updated" alt="Last commit">
    <img src="https://img.shields.io/github/languages/top/Vvixek-Personal/Finance-Pro?style=flat-square&label=language" alt="Primary language">
  </p>
  <p>
    <a href="https://github.com/Vvixek-Personal/Finance-Pro/releases">Releases</a> ·
    <a href="https://github.com/Vvixek-Personal/Finance-Pro/issues">Report a bug</a> ·
    <a href="https://github.com/Vvixek-Personal">More from Glow Labs</a>
  </p>
  <sub><strong>Vivek Singh · Glow Labs</strong></sub>
</div>
<!-- GLOW-LABS-README:END -->

---

## At a glance

| | |
|---|---|
| **Platform** | Android |
| **Language** | Kotlin |
| **UI** | Jetpack Compose · Material 3 |
| **Local data** | Room / SQLite |
| **Preferences** | DataStore |
| **Minimum Android** | Android 7.0 · API 24 |
| **Current app config** | Version 1.32 · Version code 32 (Gradle defaults) |
| **Application ID** | `com.agon.app` |

## What it helps you manage

Finance Pro brings common money-management workflows together:

- **Income and expenses** — record transactions and review day-to-day activity.
- **Accounts and balances** — keep account information and balances organised.
- **Budgets** — define spending limits and follow category usage.
- **Savings goals** — set targets and monitor progress.
- **Recurring transactions** — keep repeating entries in view.
- **Bills and reminders** — track upcoming payment items.
- **Analytics** — review spending patterns and cash flow.
- **Calendar** — browse financial activity by date.
- **Personalisation** — adjust appearance and app preferences.
- **Privacy and data tools** — biometric-related components, screenshot protection, and local data recovery/export utilities.

The exact availability of a feature can depend on the current build, Android version, device hardware, and permissions.

## The experience

The app is built as a native Android application rather than a web wrapper. Jetpack Compose powers the interface, while ViewModels and Kotlin Coroutines connect screen state to the local data layer.

## Technology

| Layer | Implementation |
|---|---|
| App language | Kotlin |
| UI toolkit | Jetpack Compose |
| Design components | Material 3 |
| Persistence | Room / SQLite |
| Preferences | DataStore Preferences |
| State and async work | Android ViewModel, Flow, Coroutines |
| Background scheduling | WorkManager |
| Image loading | Coil 3 |
| Serialization | Kotlinx Serialization |
| Build | Gradle Kotlin DSL |
| Tests | JUnit, Robolectric, Compose UI testing |

## Run it locally

### Prerequisites

- Android Studio with Android SDK support
- JDK 17
- Android SDK Platform 36
- An emulator or Android device running Android 7.0 (API 24) or newer

### Clone

~~~bash
git clone https://github.com/Vvixek-Personal/Finance-Pro.git
cd Finance-Pro
~~~

Open the project in Android Studio and let Gradle sync. Select the app run configuration and launch it on an emulator or connected device.

### Build a debug APK

Linux / macOS:

~~~bash
./gradlew assembleDebug
~~~

Windows:

~~~bat
gradlew.bat assembleDebug
~~~

The debug APK is normally written to:

~~~text
app/build/outputs/apk/debug/
~~~

## Version configuration

The app module currently uses:

| Gradle setting | Value |
|---|---:|
| Application ID | `com.agon.app` |
| Minimum SDK | 24 |
| Compile SDK | 36 |
| Target SDK | 36 |
| Default version name | 1.32 |
| Default version code | 32 |

The version name and code can be overridden with the Gradle properties `releaseVersionName` and `releaseVersionCode`.

## Publishing an Android release

Finance Pro's APK publishing workflow is **manual**. It does not publish a new APK just because code is pushed.

1. Open **GitHub → Actions → Manual Android Release**.
2. Choose **Run workflow**.
3. Enter a new release version name, such as `1.32.1`.
4. Enter a positive version code higher than the previously distributed build.
5. Start the workflow and review its result in Actions.

The workflow validates the version and tag, sets up the Android build environment, runs unit tests, builds a signed release APK, verifies its signature, and publishes the APK with release notes.

Release signing requires these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Keep the same signing key for future updates. If the signing identity changes, Android may refuse to install an update over an existing installation. Never commit a keystore or signing password.

- [Latest release](https://github.com/Vvixek-Personal/Finance-Pro/releases/latest)
- [All releases](https://github.com/Vvixek-Personal/Finance-Pro/releases)
- [Manual release workflow](https://github.com/Vvixek-Personal/Finance-Pro/actions/workflows/manual-release.yml)

## Data, privacy and safety

Finance data is stored locally through the Room-backed database. Keep your own backups of important records, and verify exported data before clearing app storage, reinstalling, or moving to another device.

The Android manifest declares network, notification, vibration and biometric-related permissions. Some hardware features are optional, and runtime permission behaviour depends on Android and the device.

Finance Pro is a personal tracking tool. It is not financial, tax, or investment advice.

## Project layout

~~~text
Finance-Pro/
├── app/
│   ├── build.gradle.kts
│   ├── schemas/
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/agon/app/
│       └── res/
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
├── gradlew
└── gradlew.bat
~~~

## Contributing

Bug reports and focused improvement suggestions are welcome. Please check existing issues before opening a duplicate.

- [Open an issue](https://github.com/Vvixek-Personal/Finance-Pro/issues)
- [Browse the source](https://github.com/Vvixek-Personal/Finance-Pro)

---

<div align="center">
  <strong>Made by Vivek Singh · Glow Labs</strong><br>
  <a href="https://github.com/Vvixek-Personal">GitHub profile</a> ·
  <a href="https://github.com/Vvixek-Personal/Finance-Pro">Finance Pro repository</a>
  <br><sub>README reviewed against the main branch · 26 December 2026</sub>
</div>

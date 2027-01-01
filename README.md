<p align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=waving&height=190&section=header&color=0%3A064E3B%2C100%3A0D9488&text=Finance%20Pro&fontSize=52&fontColor=FFFFFF&fontAlignY=38&desc=A%20focused%20Android%20workspace%20for%20understanding%20your%20money.&descAlignY=60&animation=fadeIn" alt="Finance Pro banner">
</p>
<p align="center"><a href="https://github.com/Vvixek-Personal/Finance-Pro"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Finance-Pro?style=flat-square&logo=github&label=stars" alt="GitHub stars"></a>
  <img src="https://img.shields.io/github/commit-activity/m/Vvixek-Personal/Finance-Pro?style=flat-square&logo=git&label=commit%20activity" alt="Monthly commit activity">
  <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Finance-Pro?style=flat-square&logo=github&label=last%20updated" alt="Last commit">
  <a href="https://github.com/Vvixek-Personal/Finance-Pro">Repository</a> · <a href="https://github.com/Vvixek-Personal/Finance-Pro/issues">Issues and feedback</a>
</p>

<div align="center">

# Finance Pro

### A focused Android workspace for understanding your money.

**Vivek Singh · Glow Labs**

</div>

---

## Overview

Finance Pro is a native Android personal-finance application built with Kotlin and Jetpack Compose. It uses a local Room database for financial records and DataStore for preferences, with a ViewModel-based state layer connecting data and screens.

The app brings everyday money management into one place: track transactions, organise accounts, set budgets, plan savings and review spending patterns.

| Project detail | Current configuration |
|---|---|
| Platform | Android |
| Language | Kotlin |
| UI | Jetpack Compose · Material 3 |
| Local database | Room · SQLite |
| Preferences | DataStore |
| Minimum Android | Android 7.0 · API 24 |
| Compile / target SDK | 36 / 36 |

## Feature highlights

- **Transactions:** record income and expenses, organise entries and review activity.
- **Accounts:** keep account balances and related transactions together.
- **Budgets:** set spending limits and monitor category usage.
- **Savings goals:** define targets and track contributions.
- **Recurring entries:** organise repeating transactions.
- **Bills and reminders:** keep due items and upcoming payments visible.
- **Assets and net worth:** review asset groups, balances and liabilities.
- **Insights:** explore analytics and spending trends across selected periods.
- **Preferences:** adjust appearance, currency, date/time formats, language and other app settings.
- **Data tools:** create local recovery snapshots and use available export/restore utilities.

Biometric-related controls and notifications depend on the device, Android version and granted permissions.

## Technology

| Layer | Tools |
|---|---|
| Language | Kotlin |
| UI toolkit | Jetpack Compose |
| Design system | Material 3 |
| Architecture and state | ViewModel · Kotlin Coroutines · Flow |
| Local persistence | Room · SQLite |
| Preferences | DataStore Preferences |
| Background work | WorkManager |
| Image loading | Coil 3 |
| Serialization | Kotlinx Serialization |
| Tests | JUnit · Robolectric · Compose UI testing |

## Requirements

- Android Studio with Android SDK Platform 36.
- JDK 17.
- An emulator or physical device running Android 7.0 (API 24) or newer.

## Build and run

Clone the repository:

~~~bash
git clone https://github.com/Vvixek-Personal/Finance-Pro.git
cd Finance-Pro
~~~

Build a debug APK:

~~~bash
./gradlew :app:assembleDebug
~~~

On Windows:

~~~bat
gradlew.bat :app:assembleDebug
~~~

The debug APK is generated at <code>app/build/outputs/apk/debug/app-debug.apk</code>.

To install on a connected device:

~~~bash
./gradlew :app:installDebug
~~~

## Project structure

~~~text
app/
└── src/
    ├── main/       # Android application source and resources
    ├── test/       # Local unit tests
    └── androidTest/ # Instrumented Android tests
gradle/             # Wrapper and version catalog
build.gradle.kts    # Root Gradle configuration
settings.gradle.kts # Project modules and repositories
~~~

## Data, privacy and recovery

- Financial records are stored locally using Room.
- Recovery snapshots are local files, not cloud backups.
- Local snapshots may be lost when app data is cleared or the app is uninstalled.
- Review exported reports before sharing; they may contain sensitive financial information.
- Grant notification and biometric permissions only when needed.

Keep a separate copy of important records before reinstalling or changing devices. Finance Pro is a personal tracking tool, not financial, tax or investment advice.

## Releases

Check the [GitHub Releases page](https://github.com/Vvixek-Personal/Finance-Pro/releases) for published builds and their notes. Verify the package identity, version code and signing certificate before installing an APK over an existing app.

---

## Connect with me

- **Developer:** Vivek Singh
- **Studio:** Glow Labs
- **GitHub:** [@Vvixek-Personal](https://github.com/Vvixek-Personal)
- **Project:** [Finance-Pro](https://github.com/Vvixek-Personal/Finance-Pro)

_No LICENSE file is currently included in this repository._


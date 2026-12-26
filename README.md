<!-- GLOW-LABS-README-HERO:START -->
<p align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=waving&height=220&section=header&color=0%3A064E3B%2C100%3A0F766E&text=Finance%20Pro&fontSize=54&fontColor=FFFFFF&fontAlignY=36&desc=Take%20control%20of%20your%20money&descAlignY=60&animation=fadeIn" alt="Finance Pro banner" />
</p>
<p align="center">
  <a href="https://github.com/Vvixek-Personal/Finance-Pro"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=github&label=stars" alt="GitHub stars" /></a>
  <img src="https://img.shields.io/github/commit-activity/t/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=git&label=commit%20activity" alt="Commit activity" />
  <img src="https://img.shields.io/github/forks/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=github&label=forks" alt="Forks" />
  <img src="https://img.shields.io/github/issues/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=github&label=issues" alt="Open issues" />
  <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Finance-Pro/main?style=for-the-badge&logo=github&label=last%20commit" alt="Last commit" />
  <img src="https://img.shields.io/github/contributors/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=github&label=contributors" alt="Contributors" />
  <img src="https://img.shields.io/github/repo-size/Vvixek-Personal/Finance-Pro?style=for-the-badge&label=repository%20size" alt="Repository size" />
  <img src="https://img.shields.io/github/languages/top/Vvixek-Personal/Finance-Pro?style=for-the-badge&label=primary%20language" alt="Primary language" />
</p>
<p align="center">
  <a href="https://github.com/Vvixek-Personal/Finance-Pro"><img src="https://img.shields.io/badge/EXPLORE-REPOSITORY-161B22?style=for-the-badge&logo=github&logoColor=white" alt="Explore repository" /></a>
  <a href="https://github.com/Vvixek-Personal/Finance-Pro/issues"><img src="https://img.shields.io/badge/REPORT-AN_ISSUE-E5322D?style=for-the-badge" alt="Report an issue" /></a>
  <a href="https://github.com/Vvixek-Personal/Finance-Pro/releases"><img src="https://img.shields.io/badge/VIEW-RELEASES-238636?style=for-the-badge&logo=github&logoColor=white" alt="View releases" /></a>
</p>
<p align="center"><strong>Vivek Singh · Glow Labs</strong> &nbsp; <img src="https://img.shields.io/badge/DOCS-26%20DEC%202026-64748B?style=flat-square" alt="Documentation refreshed 26 December 2026" /></p>
<!-- GLOW-LABS-README-HERO:END -->

<div align="center">

# Financer Pro

### A thoughtful Android app for understanding and managing your personal finances.

Track income and expenses, organize your money, set goals, and explore your financial activity in one place.

<br/>

<img src="https://img.shields.io/badge/PLATFORM-ANDROID-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
<img src="https://img.shields.io/badge/LANGUAGE-KOTLIN-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
<img src="https://img.shields.io/badge/UI-JETPACK_COMPOSE-4285F4?style=for-the-badge" alt="Jetpack Compose" />
<img src="https://img.shields.io/badge/DATABASE-ROOM-59666C?style=for-the-badge" alt="Room" />

<br/><br/>

<a href="https://github.com/Vvixek-Personal/Finance-Pro"><img src="https://img.shields.io/badge/EXPLORE-REPOSITORY-161B22?style=for-the-badge&logo=github&logoColor=white" alt="Explore repository" /></a>
<a href="https://github.com/Vvixek-Personal/Finance-Pro/issues"><img src="https://img.shields.io/badge/REPORT-AN_ISSUE-E5322D?style=for-the-badge" alt="Report an issue" /></a>
<a href="https://github.com/Vvixek-Personal/Finance-Pro/releases"><img src="https://img.shields.io/badge/VIEW-RELEASES-238636?style=for-the-badge&logo=github" alt="View releases" /></a>

<br/><br/>

**Built by Vivek Singh · Glow Labs**

</div>

---

## About

Financer Pro is a native Android personal-finance application. It is written in Kotlin and uses Jetpack Compose for its interface. The app opens a local finance ledger and uses a repository and ViewModel-based structure to connect stored data with the UI.

The goal is simple: make everyday money tracking easier to understand, maintain, and review.

## Features

The project includes functionality for:

- **Income and expenses** — record and organize everyday transactions.
- **Accounts and balances** — keep financial account information together.
- **Budgets** — set spending limits and monitor category usage.
- **Savings goals** — define targets and follow progress.
- **Recurring transactions** — manage repeating financial entries.
- **Bills and reminders** — keep track of upcoming payment items.
- **Analytics and insights** — review spending patterns and cash flow.
- **Calendar views** — navigate financial activity by date.
- **Personalization** — configure app appearance and preferences.
- **Privacy controls** — includes biometric-related components and screenshot protection.
- **Data tools** — local finance data and recovery/export-related utilities.

Feature availability can depend on the current app build, Android version, device capabilities, and granted permissions.

## Tech stack

| Area | Technology |
| --- | --- |
| Programming language | Kotlin |
| UI toolkit | Jetpack Compose |
| Design system | Material 3 |
| Local persistence | Room / SQLite |
| Preferences | DataStore |
| App state | Android ViewModel and Kotlin Coroutines |
| Background tasks | WorkManager |
| Image loading | Coil 3 |
| Serialization | Kotlinx Serialization |
| Build system | Gradle with Kotlin DSL |
| Tests | JUnit, Robolectric and Compose UI testing |

## Requirements

- Android Studio with Android SDK support for API 36.
- JDK 17.
- Android SDK Platform 36.
- Android 7.0 (API 24) or newer to install the app.

Current Android app configuration:

| Setting | Value |
| --- | --- |
| Application ID | `com.agon.app` |
| Namespace | `com.agon.app` |
| Minimum SDK | 24 |
| Target SDK | 36 |
| Compile SDK | 36 |
| Version name | 1.32 (default; can be overridden with Gradle properties) |
| Version code | 32 (default; can be overridden with Gradle properties) |

## Get started

Clone the repository:

```bash
git clone https://github.com/Vvixek-Personal/Finance-Pro.git
cd Finance-Pro
```

Open the project in Android Studio and allow Gradle to sync. Make sure the required Android SDK and JDK are installed, then select the `app` run configuration and launch it on an emulator or a connected Android device.

The repository includes Gradle wrapper configuration. On systems with the wrapper scripts available, you can build the debug APK with:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The debug APK is normally generated under `app/build/outputs/apk/debug/`.

## Data and privacy

The app uses a local Room-backed finance ledger. Keep your own backups of important financial records and verify exported data before deleting app data, reinstalling, or moving to another device.

The Android manifest declares network, notification, vibration, and biometric-related permissions. Camera and fingerprint hardware features are declared as optional. Android may ask for permissions at runtime, and availability varies by device and OS version.

This project is a personal finance tracking tool. It does not provide professional financial, tax, or investment advice.

## Repository layout

The Android application source is under:

```text
app/
├── build.gradle.kts
├── schemas/
└── src/
    └── main/
        ├── AndroidManifest.xml
        ├── java/com/agon/app/
        └── res/
```

The project uses Gradle Kotlin DSL files at the repository root and a Gradle wrapper configuration under `gradle/wrapper/`.

## Latest published Android build

The [latest GitHub release](https://github.com/Vvixek-Personal/Finance-Pro/releases/latest) contains the currently published APK and its release notes. Check that page for the exact tag, app version, build number and attached asset before installing. The repository's documented release workflow is manually triggered; source pushes alone should not be treated as an APK publication.



## Manual Android releases

Finance Pro uses a manually triggered workflow at [`.github/workflows/manual-release.yml`](.github/workflows/manual-release.yml). To publish an APK, open **GitHub → Actions → Manual Android Release → Run workflow** and provide:

- **Release version name:** a version such as `1.32` or `1.32.1`. Use a new version whose `vX.Y.Z` tag does not already exist.
- **Release version code:** a positive integer higher than the version code of the previously distributed APK.

The workflow validates the version format, positive version code and tag uniqueness; sets up JDK 17, Android SDK and Gradle; runs unit tests; builds a signed release APK; verifies its signature; and publishes the APK with release notes to GitHub Releases.

Publishing requires the existing persistent signing credentials in repository Actions secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Keep using the same signing key for future updates so Android can install the new APK over the existing app.

This release workflow is **manual only**; ordinary pushes and pull requests do not publish APKs. Browse the [GitHub Releases page](https://github.com/Vvixek-Personal/Finance-Pro/releases) for existing published builds.

## Contributing

Bug reports and practical improvement suggestions are welcome. Before opening an issue, check whether a similar report already exists.

- [Open an issue](https://github.com/Vvixek-Personal/Finance-Pro/issues)
- [Browse the source](https://github.com/Vvixek-Personal/Finance-Pro)

## Maintainer & project links

> **Documentation refreshed:** 26 December 2026. This README was checked against the current `main` branch; use the linked Releases page to confirm which packaged builds are published.

Maintained by **Vivek Singh** · **Glow Labs**.

- **Repository:** [Finance-Pro](https://github.com/Vvixek-Personal/Finance-Pro)
- **Issues and feedback:** [Open an issue](https://github.com/Vvixek-Personal/Finance-Pro/issues)
- **Releases:** [View all releases](https://github.com/Vvixek-Personal/Finance-Pro/releases)
- **GitHub profile:** [@Vvixek-Personal](https://github.com/Vvixek-Personal)

© 2026 Vivek Singh · Glow Labs.

## Connect with me

- **GitHub:** [@Vvixek-Personal](https://github.com/Vvixek-Personal)
- **Studio:** Glow Labs

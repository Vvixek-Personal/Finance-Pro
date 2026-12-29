<div align="center">
  <img width="100%" src="https://capsule-render.vercel.app/api?type=rect&height=220&color=0%3A052E2B%2C52%3A0F766E%2C100%3A14B8A6&text=FINANCE%20PRO&fontSize=58&fontColor=FFFFFF&fontAlignY=42&desc=Your%20money.%20Your%20clarity.&descAlignY=68&animation=fadeIn" alt="Finance Pro — Your money. Your clarity." />

  <br/><br/>
  <img src="https://raw.githubusercontent.com/Vvixek-Personal/Finance-Pro/main/app/src/main/res/drawable/app_logo_modern.png" width="104" alt="Finance Pro app icon" />

  <h1>Finance Pro</h1>
  <p><strong>A thoughtful Android workspace for everyday personal finance.</strong></p>
  <p>Track income and spending, organise accounts, plan budgets, follow savings goals, and understand your financial activity from one place.</p>

  <p>
    <a href="https://github.com/Vvixek-Personal/Finance-Pro"><img src="https://img.shields.io/github/stars/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=github&label=stars" alt="GitHub stars" /></a>
    <img src="https://img.shields.io/github/last-commit/Vvixek-Personal/Finance-Pro?style=for-the-badge&logo=github&label=last%20commit" alt="Last commit" />
    <img src="https://img.shields.io/github/languages/top/Vvixek-Personal/Finance-Pro?style=for-the-badge&label=language" alt="Primary language" />
    <img src="https://img.shields.io/badge/ANDROID-API%2024%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android API 24 and newer" />
    <img src="https://img.shields.io/badge/KOTLIN-NATIVE-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  </p>

  <p>
    <a href="https://github.com/Vvixek-Personal/Finance-Pro/releases">Releases</a> ·
    <a href="https://github.com/Vvixek-Personal/Finance-Pro/actions">GitHub Actions</a> ·
    <a href="https://github.com/Vvixek-Personal/Finance-Pro/issues">Report a bug</a> ·
    <a href="https://github.com/Vvixek-Personal">GitHub profile</a>
  </p>
  <p><strong>Vivek Singh · Glow Labs</strong></p>
</div>

---

## Contents

- [Overview](#overview)
- [Feature highlights](#feature-highlights)
- [Technology](#technology)
- [Requirements](#requirements)
- [Build and run](#build-and-run)
- [Project structure](#project-structure)
- [Data, privacy and recovery](#data-privacy-and-recovery)
- [Manual Android releases](#manual-android-releases)
- [Contributing](#contributing)
- [License](#license)
- [Maintainer](#maintainer)

## Overview

Finance Pro is a native Android personal-finance application built with **Kotlin** and **Jetpack Compose**. The app uses a local **Room** database for financial records and a ViewModel-based state layer to keep the interface and data in sync.

The project focuses on the everyday cycle of personal finance: record transactions, organise accounts, set spending limits, plan savings, and review where money is going.

| Project detail | Current configuration |
|---|---|
| Platform | Android |
| Language | Kotlin |
| UI | Jetpack Compose · Material 3 |
| Local database | Room · SQLite |
| Preferences | DataStore |
| Application ID | `com.agon.app` |
| Minimum Android | Android 7.0 · API 24 |
| Compile / target SDK | 36 / 36 |
| Default version | `1.32` · version code `32` |

The version values shown above are the **Gradle defaults**. The manual release workflow can supply different version values when publishing a build.

## Feature highlights

<table>
  <tr>
    <td align="center" width="25%">
      <img src="app/src/main/res/drawable/art_wallet.png" width="112" alt="Wallet illustration" /><br/>
      <strong>Accounts</strong><br/>
      <sub>Keep balances and transactions organised.</sub>
    </td>
    <td align="center" width="25%">
      <img src="app/src/main/res/drawable/art_budget.png" width="112" alt="Budget illustration" /><br/>
      <strong>Budgets</strong><br/>
      <sub>Set limits and review category spending.</sub>
    </td>
    <td align="center" width="25%">
      <img src="app/src/main/res/drawable/art_goal.png" width="112" alt="Savings goal illustration" /><br/>
      <strong>Savings goals</strong><br/>
      <sub>Track targets and progress over time.</sub>
    </td>
    <td align="center" width="25%">
      <img src="app/src/main/res/drawable/art_bills.png" width="112" alt="Bills illustration" /><br/>
      <strong>Bills</strong><br/>
      <sub>Keep upcoming payments in view.</sub>
    </td>
  </tr>
</table>

### Money and day-to-day activity

- **Transactions:** record income and expenses, organise entries by category, and review financial activity.
- **Accounts:** maintain account information and follow balances across the app.
- **Calendar:** browse transactions and scheduled items by date.
- **Recurring entries:** manage repeating transactions without having to recreate each entry manually.

### Planning and commitments

- **Budgets:** set spending limits and monitor category usage.
- **Savings goals:** create targets and track contributions.
- **Bills and reminders:** keep due items and upcoming payments visible.
- **Assets and net worth:** review asset groups, balances, and liabilities in one place.

### Insights and control

- **Analytics and spending trends:** explore financial summaries and changes over selected periods.
- **Personalisation:** adjust appearance, currency, date and time formats, language, and other preferences.
- **Data tools:** create local recovery snapshots and use the available export and restore utilities.
- **Device-aware options:** biometric-related controls and notification features depend on Android version, device hardware, and granted permissions.

Feature availability can change as the project evolves. The source code on the default branch is the reference for what is implemented.

## Technology

| Layer | Tools |
|---|---|
| Language | Kotlin |
| UI toolkit | Jetpack Compose |
| Design system | Material 3 |
| Architecture and state | ViewModel · Kotlin Coroutines · Flow |
| Local persistence | Room · SQLite |
| Preferences | DataStore Preferences |
| Background tasks | WorkManager |
| Image loading | Coil 3 |
| Serialization | Kotlinx Serialization |
| Build system | Gradle Kotlin DSL · Android Gradle Plugin |
| Testing | JUnit · Robolectric · Compose UI testing |

## Requirements

To build the project locally, install:

- **Android Studio** with Android SDK support.
- **JDK 17**.
- **Android SDK Platform 36**.
- An emulator or physical device running **Android 7.0 (API 24) or newer** to install and run the app.

## Build and run

### 1. Clone the repository

```bash
git clone https://github.com/Vvixek-Personal/Finance-Pro.git
cd Finance-Pro
```

### 2. Open in Android Studio

Open the cloned folder in Android Studio, allow the Gradle sync to complete, and run the **app** configuration on an emulator or connected Android device.

### 3. Build a debug APK

**Linux / macOS**
```bash
./gradlew assembleDebug
```

**Windows**
```bat
gradlew.bat assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 4. Run the unit tests

**Linux / macOS**
```bash
./gradlew testDebugUnitTest
```

**Windows**
```bat
gradlew.bat testDebugUnitTest
```

Debug builds are intended for development and testing. They are not a substitute for a properly signed production release.

## Project structure

The Android application code is organised under `app/src/main/java/com/agon/app/`:

```text
com/agon/app/
├── api/             # API and integration code
├── data/            # Room database, models, repositories and preferences
└── ui/
    ├── charts/      # Chart and analytics helpers
    ├── components/  # Reusable interface and data components
    ├── screens/     # Home, transactions, accounts, budgets and other screens
    ├── settings/    # Preference and settings screens
    └── theme/       # App theme, colours and typography
```

Room schema snapshots are stored in `app/schemas/`. Database changes should include the corresponding migration and updated schema snapshot so existing user data remains compatible.

## Data, privacy and recovery

- **Local records:** financial records are stored using the Room database on the device.
- **Recovery snapshots:** the app includes local snapshot creation and restore tools. Automatic daily snapshots can be enabled in the app's settings.
- **On-device storage:** local snapshots are not cloud backups. They can be lost when app data is cleared or the app is uninstalled.
- **Exports:** review exported reports and files before sharing them; they may contain sensitive financial information.
- **Permissions:** Android controls access to notifications, biometrics, and other device capabilities. Availability varies by Android version and hardware.

Keep a separate copy of important financial records before reinstalling the app, changing devices, or clearing app storage. Finance Pro is a personal tracking tool, not financial, tax, or investment advice.

## Manual Android releases

APK publishing is **manual**. A normal push or README edit does not publish a release.

To publish a build:

1. Open [GitHub Actions](https://github.com/Vvixek-Personal/Finance-Pro/actions/workflows/manual-release.yml).
2. Select **Manual Android Release**, then choose **Run workflow**.
3. Enter a new version name and a version code higher than the one used by the previous distributed build.
4. Start the workflow and review the run.

The workflow runs the unit tests, builds a release APK, verifies its signature, generates release notes, and publishes the APK to GitHub Releases. It also checks the version format and prevents reuse of an existing `v<version>` tag.

### Required repository secrets

Release signing requires these GitHub Actions secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Use the same persistent signing key for future updates. Android may reject an update if the signing certificate does not match the app already installed on the device. Never commit a keystore or signing passwords to the repository.

- [Latest release page](https://github.com/Vvixek-Personal/Finance-Pro/releases/latest)
- [All releases](https://github.com/Vvixek-Personal/Finance-Pro/releases)
- [Manual Android Release workflow](https://github.com/Vvixek-Personal/Finance-Pro/actions/workflows/manual-release.yml)

**Before installing an older published APK**, check its release notes, version information, and signing identity. Do not assume every existing release asset was built from the current `main` branch.

## Contributing

Bug reports and focused improvement suggestions are welcome.

- Search [existing issues](https://github.com/Vvixek-Personal/Finance-Pro/issues) before opening a duplicate.
- Include your Android version, device details, and clear reproduction steps when reporting a bug.
- Keep database migrations and exported Room schema snapshots in sync when changing persisted models.

## License

No `LICENSE` file is currently present. Unless a license is added, all rights remain with the respective copyright holder.

## Maintainer

<div align="center">
  <strong>Vivek Singh · Glow Labs</strong><br/>
  <a href="https://github.com/Vvixek-Personal">GitHub profile</a> ·
  <a href="https://github.com/Vvixek-Personal/Finance-Pro">Finance Pro repository</a> ·
  <a href="https://github.com/Vvixek-Personal/Finance-Pro/issues">Feedback and issues</a>
  <br/><sub>Built with care at Glow Labs.</sub>
</div>

---

## Additional data integrity notes

Keep amounts, currencies, dates, categories and balance calculations consistent across transaction, account and planning areas. Prefer precise decimal representations for money and define rounding rules. Keep Room entities, DAOs, repositories and schema snapshots aligned, and add tested migrations when persisted structures change.

Verify summaries against known sample data, including empty accounts and date-range boundaries. Test export, restore and recovery with disposable records. Local snapshots are not an independent backup; retain a separate copy of important exports. Preserve the same signing key and increase the version code for distributed updates.

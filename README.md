# Behisebe

**Behisebe** (Amharic/Bengali for "accountant") is a native Android expense tracker built with Kotlin and Jetpack Compose. All data is stored locally using Room (SQLite). The app has no network access and no accounts. If Android's own device backup is turned on, it may include the app's data.

## Features

- Add, edit, and delete expenses (swipe to delete, with undo)
- Expenses grouped by day, with daily and monthly totals
- Assign expenses to categories (with emoji icon and color)
- Stats screen with a last-7-days bar chart, a monthly donut chart and per-category breakdown
- Browse past months on the Home and Stats screens
- Search all expenses by note, category or amount
- Investments kept in their own list, never counted as spending
- "Add expense" shortcut when long-pressing the app icon
- Create, edit, and delete custom categories
- Back up everything to a file you choose and restore it later, with undo and a monthly reminder
- Light and dark themes that follow the system setting
- Works fully offline — data is stored on-device with SQLite

## Backups

Use the menu on the Home screen to back up or restore. Restoring replaces all data in the app; "Undo last restore" is available for 7 days afterwards.

A backup is a plain JSON file, not encrypted: anyone who has the file can read your expenses. Keep it somewhere private.

If the app ever finds its data file damaged, it keeps a copy, starts with an empty one and tells you. Restore your latest backup then.

## Tech Stack

| Layer | Technology |
|-------|------------|
| Language | Kotlin |
| UI | Jetpack Compose + Material3 |
| Database | Room (SQLite) |
| Architecture | MVVM |
| Navigation | Navigation Compose |
| Build | Gradle (Kotlin DSL) |

## Getting Started

### Prerequisites
- Android Studio or a JDK + Android SDK setup
- A connected Android device or emulator (API 26+)

### Build & Run

```bash
# Install debug APK on connected device
./gradlew installDebug

# Build a debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Run the unit tests (no device needed)
./gradlew testDebugUnitTest

# Clean
./gradlew clean
```

Debug builds are called "Behisebe Debug" and install next to the release app, with data of their own.

### Release builds

Release builds must be signed with your own key. Create it once, in a terminal:

```bash
./scripts/create-release-key.sh
```

It asks for a password without showing it, and creates `~/.android-keys/behisebe-release.p12` and `keystore.properties`. Neither is committed. Keep a second copy of the key file and the password somewhere safe: without them you cannot update an installed app.

```bash
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

Android refuses to install an app over a copy signed with a different key. If that happens, back up in the app and copy the backup file off the phone **before** uninstalling the old copy, because uninstalling deletes its data. Then install the release and restore the backup.

### VS Code Tasks
Two tasks are configured in `.vscode/tasks.json`:
- **Run on Device (Debug)** (`Ctrl+Shift+B`) — builds and installs on connected device
- **Build Release APK & Export** — builds the signed release and copies it to `~/Behisebe.apk`

## Project Structure

```
scripts/create-release-key.sh   # Creates the release signing key

app/src/main/kotlin/com/nil/behisebe/
├── BehisebeApp.kt           # Application class (lazy singletons)
├── MainActivity.kt
├── AddExpenseShortcut.kt    # Launcher shortcut
├── data/
│   ├── backup/              # Backup file format, backup and restore
│   ├── db/                  # Room DAOs, AppDatabase, migrations
│   ├── model/               # Category, Expense, Investment entities
│   └── repository/          # DAO access that guards against stale writes
├── ui/
│   ├── components/          # Shared composables (rows, badges, charts, ...)
│   ├── navigation/          # AppNavigation (bottom tabs + other screens)
│   ├── screens/
│   │   ├── home/            # Month total + expenses grouped by day
│   │   ├── addedit/         # Add / edit expense form
│   │   ├── find/            # Search
│   │   ├── investments/     # Money put into savings or funds
│   │   ├── stats/           # Weekly bars, donut chart + category breakdown
│   │   └── categories/      # Category management
│   └── theme/               # Color, Type, Shape, Theme
└── utils/
    └── FormatUtils.kt       # Date & currency formatting
```

## License

MIT

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**Behisebe** (Amharic/Bengali for "accountant") is a native Android expense tracker built with Kotlin and Jetpack Compose. It works fully offline: all data is stored on-device in Room (SQLite), and the manifest requests no permissions, not even `INTERNET`. `allowBackup` is on, so Android's own device backup can include the database.

## Commands

Requires JDK 17+ and an Android SDK (`compileSdk` 35), located via `ANDROID_HOME` or an untracked `local.properties`.

```bash
./gradlew assembleDebug    # → app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug     # install on connected device/emulator (API 26+)
adb shell am start -n com.nil.behisebe.debug/com.nil.behisebe.MainActivity
./gradlew assembleRelease  # R8-minified and signed → app/build/outputs/apk/release/app-release.apk
./gradlew lint             # stock Android lint; no ktlint/detekt configured
./gradlew testDebugUnitTest                                      # all unit tests
./gradlew testDebugUnitTest --tests '*AppDatabaseTest'           # one class
./gradlew testDebugUnitTest --tests '*ActiveMonthTest.keeps*'    # one test, by method name
./gradlew clean
```

Tests are JVM-only, in `app/src/test`: plain JUnit 4 for the pure functions and Robolectric for the database, backups and whole-app flows (`AppFlowTest` drives the real activity through its semantics), pinned to SDK 30 in `src/test/resources/robolectric.properties`. The first Robolectric run downloads its Android image. There are no instrumented tests; do not run `connectedAndroidTest` on a phone with real data, because Gradle can uninstall the app afterwards.

## Architecture

Single-module MVVM under `app/src/main/kotlin/com/nil/behisebe/`:

```
UI (Compose Screens)  →  AndroidViewModel  →  Repository  →  Room DAO  →  SQLite
```

- **No DI framework.** `BehisebeApp` holds lazy singletons for the database and repositories. ViewModels extend `AndroidViewModel` and get them via `(app as BehisebeApp).expenseRepository`, so the default `viewModel()` factory works; the constructor may take only `Application`, or `Application` and `SavedStateHandle` in that order (as `AddEditViewModel` and `FindViewModel` do). The handle also receives the arguments of the navigation route.
- **Reactive reads, suspend writes.** DAO list queries return `Flow`, which ViewModels expose with `stateIn(viewModelScope, WhileSubscribed(5_000), ...)`. After a write the UI refreshes through these flows; don't reload manually. The exception is `AddEditViewModel`, which holds form state in a `MutableStateFlow`, loads the expense once, and mirrors the form into its `SavedStateHandle` so it survives process death.
- **Month selection.** Home and Stats each keep their own `selectedMonth` (not shared). The months offered are those with expenses plus always the current one (`withMonth()` in `FormatUtils.kt`), newest first, so "previous month" is index **+1**. An empty selection means the current month; `monthSelection()` stores the current month that way, so the app moves on when the month changes. Saving an expense makes Home show its month, through `savedMonth` in the back stack entry's `savedStateHandle`. The "Last 7 days" chart on Stats ignores the selected month: it covers today and the six days before it.
- **Today.** Screens get the local date from `rememberToday()`, which refreshes on resume; Home and Stats pass it to their ViewModels with `setToday()`, for the default month and the seven-day window.
- **Navigation.** `ui/navigation/AppNavigation.kt` has one `NavHost` with string routes. The bottom bar shows only on Home, Stats and Categories. Add and edit share the `add_edit?expenseId={expenseId}` route, where `-1` means a new expense. `find` is the search screen, also opened from a Stats breakdown row with a month and category preset. Categories and investments are added and edited in bottom sheets built on `EditorSheet`, not routes.
- **Launcher shortcut.** `AddExpenseShortcut.kt` publishes "Add expense" at app start. Its intent returns to the running activity; don't add `CLEAR_TASK`, which would discard a half-filled form.
- **Insets.** Every screen has its own `Scaffold` that handles the system bars. The outer one in `AppNavigation` only makes room for the bottom bar and consumes that padding; don't apply system bar insets there again.

### Data

- **Money is `Long` paise** (`amountMinor`); never use floating point for it. Format with `toCurrency()` (Indian digit grouping) and parse input with `toAmountMinorOrNull()`. Expense amounts can be zero or negative in old rows.
- `investments` is a separate table so that investments can never count as spending; never mix them into expense queries. A positive amount is money put in, a negative one is money taken out. Stats links to their own screen.
- `expenses.date` is an ISO `yyyy-MM-dd` string. Month filtering (`LIKE 'yyyy-MM%'`), month listing (`substr`) and sorting all depend on that format; write it with `LocalDate.toIso()`.
- `expenses.categoryId` is a nullable FK with `ON DELETE SET NULL`: deleting a category keeps its expenses, so UI code must handle `ExpenseWithCategory.category == null`. Use `displayName`, `displayIcon` and `displayColor` from `ui/components/CategoryBadge.kt`, which cover that case.
- `Category.color` is an ARGB `Int`; `icon` is an emoji string.
- `KeepDamagedDatabaseFactory` opens the database. Android's default is to silently delete a file SQLite reports as corrupt; this first copies it to `noBackupFilesDir/damaged-<time>` and does not delete it if the copy fails. Home then tells the user once.
- Default categories are seeded with plain SQL in `AppDatabase`'s `onCreate` callback, inside the creation transaction, so changes to them only affect fresh installs. A schema change to `categories` must update that SQL.
- The database is at version 2; `Migrations.kt` holds the migrations and `MigrationTest` opens real old files through them. Never use `fallbackToDestructiveMigration`. An entity change needs a version bump and a `Migration`, or existing installs will crash on open. KSP exports the schema of each version to `app/schemas/`; commit those files and never edit an already released one.
- Saving via `insert` uses `OnConflictStrategy.REPLACE`. Use `update` for existing categories: replacing one deletes the old row, which clears `categoryId` on its expenses.

### Backup and restore

- `data/backup/`: `BackupCodec` converts to and from the JSON file and validates all of it on reading; `BackupRepository` does the file access and transactions. The file format has its own version, independent of the database version. A new column or table must be added to the codec, `snapshot()` and `restore()`, or it is silently left out of backups.
- Restore replaces everything in one transaction, which also writes a safety copy of the old data to `noBackupFilesDir` for "Undo last restore".
- `AppDatabase.generation` changes on every restore. Undo of a delete must check it in a transaction (see `ExpenseRepository.undoDelete`).
- An id kept in saved state can belong to another record after a restore. `update` and `delete` in `ExpenseRepository` and `InvestmentRepository` therefore take the record as it was opened and write nothing if the stored one differs.

### UI

- Light and dark color schemes (`ui/theme/Color.kt`) follow the system setting; there is no dynamic color. The surface colors are repeated as `window_background` in `res/values` and `res/values-night` for the launch window, so change them together.
- Use theme roles for color; category colors are the only other ones, and never for text. Show amounts with `TextStyle.tabular`, and use `FittingText` for large ones.
- `ExtendedFloatingActionButton` hides its text from TalkBack, so its icon needs the content description.
- The logo paths exist twice, in `ic_launcher_foreground.xml` and `ic_logo.xml`; change them together.
- Format dates and currency with `utils/FormatUtils.kt`. The currency is hardcoded to ₹ in `Long.toCurrency()` and in the amount input prefix in `AmountField.kt`.
- The Stats charts (`WeekBarChart.kt` and `DonutChart.kt` in `ui/components/`) are drawn by hand on a Compose `Canvas`.

## Build notes

- Debug builds have the application id `com.nil.behisebe.debug` and the name "Behisebe Debug", so they install next to the release app and never touch its data. The namespace has no suffix, so class names stay `com.nil.behisebe.*`.
- Release signing reads the untracked `keystore.properties` (`storeFile`, `keyAlias`, `password`), which the user creates with `scripts/create-release-key.sh`. Without it only release packaging fails, through the `checkReleaseSigning` task. Never commit, print or replace the key or the password: an app signed with another key can only be installed after uninstalling the old one, which deletes its data.
- Raise `versionCode` in `app/build.gradle.kts` for every release.
- Dependency versions live in `gradle/libs.versions.toml`. The KSP version is tied to the Kotlin version (`2.0.21-1.0.28` for Kotlin `2.0.21`); upgrade them together.
- `.vscode/tasks.json` has a build-install-launch task (the default build task) and one that exports the signed release APK to `$HOME/Behisebe.apk`.

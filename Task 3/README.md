# RecipeBook — Task 3

This Android application extends Task 2 with Room persistence, Navigation Compose, complete CRUD, and a multi-step cooking journal. The existing peach-and-cream design, starter recipes, search, category filters, favorites, adding and deleting recipes are retained.

## Features

- Recipe list with stable IDs, search, category and favorites filters.
- Recipe detail screen and validated create/edit forms (name, category, ingredients, cooking time).
- Delete confirmation showing that linked cooking history is also removed.
- Persistent recipe collection, favorites, cooking sessions and history.
- Clear empty states, validation messages and action feedback.
- Cooking journal: preparation checklist → cooking → rate and complete; resume incomplete sessions and view completed history and average rating.

### Cooking journal workflow

1. Open a recipe and tap **Start cooking session**.
2. Check every ingredient. **Begin cooking** remains disabled until all ingredients are ready.
3. Begin cooking and select a rating (1–5). Tap **Finish & save to journal**.
4. Open **Cooking journal** from the recipe list. The completed session appears in history, and statistics update automatically.
5. Start a new session and close the app during preparation. Reopen it to resume the saved checklist. Cancelling an active session requires confirmation.

Recipe and ingredient snapshots are stored with each session so editing the recipe does not alter the recorded preparation checklist/history. Deleting a recipe removes its linked sessions via a foreign key.

## Architecture

```text
Compose screens / Navigation Compose
        ↓ user actions         ↑ collectAsStateWithLifecycle
RecipeViewModel (StateFlow<RecipeUiState>)
        ↓                       ↑ Room Flows
RecipeRepository
        ↓                       ↑
RecipeDao + CookingDao / RecipeDatabase
        ↓
SQLite (Recipe, CookingSession)
```

- The ViewModel exposes observable state and handles all data-changing actions.
- The Repository validates requests and runs cooking state transitions in Room transactions.
- DAOs provide CRUD and observable queries. Database changes automatically update all screens.
- The initial four recipes are inserted only when the database is first created.
- Form and filter inputs use rememberSaveable; stored data survives application restart.

## Run in Android Studio

1. Open the **Task 3** directory (not the parent repository).
2. Set Gradle JDK to 17 and install Android SDK 35. Sync Gradle.
3. Start an emulator (API 26 or newer; API 35 recommended) and click Run.
4. Task 3 installs separately from Task 2.

### Build and tests (Windows PowerShell)

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

The instrumented persistence test creates an isolated test database and checks CRUD, favorites, ingredient prerequisites, persisted progress, completing sessions, and cascading deletion. A separate UI test performs the cooking workflow and captures screenshots on the emulator.

## Screenshots — additional feature

Run `powershell -ExecutionPolicy Bypass -File .\capture-screenshots.ps1` with one emulator running to capture the three real application screenshots, then commit the generated PNGs in `screenshots/`. Alternatively, capture them manually during the steps above and use the same filenames. The images are not included until captured on a live device.

<!-- Once the PNGs are captured, remove this comment and enable the three Markdown image lines below.
### 1. Preparation checklist
![Preparation checklist](screenshots/01-preparation.png)

### 2. Cooking and rating
![Cooking and rating](screenshots/02-cooking.png)

### 3. Cooking journal and history
![Cooking journal and history](screenshots/03-journal.png)
-->

## Technologies

Kotlin, Jetpack Compose, Material 3, Navigation Compose, Android ViewModel, StateFlow, Room, KSP, SQLite, Gradle.

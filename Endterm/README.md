# AstraLite — Mobile Programming Endterm

AstraLite is an Android application for personal reflection and astrology-themed entertainment. It combines personalized daily and weekly horoscope readings, a private mood journal, and optional daily forecast notifications. It extends the Midterm project using Kotlin, Jetpack Compose and real remote services.

## Application features

| Feature | Description |
| --- | --- |
| Authentication | Register with email and password, sign in, sign out and restore the authenticated session on restart. Input validation, loading indicators and error feedback are provided. |
| Guest mode | Calculate a zodiac sign from a birth date without an account; return to the authentication screen at any time. |
| Profile | Read and edit name, birth date, optional birth time and birth city. The authenticated profile is stored in Cloud Firestore. City autocomplete supplies coordinates and an IANA time zone via Open-Meteo Geocoding (GeoNames). |
| Forecast | Personalized daily and weekly readings from FreeAstroAPI through an authenticated REST backend, including an insight, theme, available transit interpretations and weekly details. |
| Saved forecasts | Browse cached forecast dates, switch periods and manually refresh. Network errors preserve a matching saved forecast when available. |
| Journal | Create, read, edit and delete private journal entries, optionally add a mood, filter by date, and see changes automatically through Room Flow. |
| Daily notifications | Opt in to local notifications with a real forecast insight. A background worker can fetch or reuse today's forecast. A manual **Check forecast now** action exercises the same worker. |

Astrology content is intended for reflection and entertainment.

## User roles

| Functionality | Guest | Authenticated user |
| --- | --- | --- |
| Zodiac lookup without registration | Yes | — |
| Register or sign in | Yes | — |
| Remote editable birth profile | No | Yes |
| Personal daily and weekly forecasts | No | Yes |
| Saved forecast archive | No | Yes |
| Private offline journal | No | Yes |
| Daily forecast alerts | No | Yes |

The application starts at authentication when there is no saved session. Guest mode does not create an anonymous Firebase user. Signed-in users navigate between Forecast, Journal and Profile. Signing out returns to authentication and prevents access to private screens.

## Screenshots

Actual Android device screenshots (18 December 2026). Personal profile values have been masked for privacy.

| Sign in | Guest mode |
| :---: | :---: |
| <img src="screenshots/sign-in.webp" width="240" alt="AstraLite sign-in screen with registration and guest options"> | <img src="screenshots/guest-mode.webp" width="240" alt="Guest zodiac lookup with birth day and month input"> |

| Daily forecast and cached data | Private journal |
| :---: | :---: |
| <img src="screenshots/daily-forecast.webp" width="240" alt="Daily horoscope with saved data, insight and transit section"> | <img src="screenshots/journal.webp" width="240" alt="Journal entries with date filter, create, read, edit and delete actions"> |

| Profile and notification settings | Received forecast notification |
| :---: | :---: |
| <img src="screenshots/profile.webp" width="240" alt="Profile form and daily forecast alerts settings, personal values masked"> | <img src="screenshots/notification.webp" width="240" alt="Android notification containing today's forecast insight"> |

## Architecture

The application uses MVVM and the Repository pattern. Compose screens observe immutable UI state from ViewModels using lifecycle-aware StateFlow collection; ViewModels launch asynchronous work in Coroutines. Repositories coordinate network and local data sources, while Room DAO Flow streams update the journal and forecast archive automatically.

```mermaid
flowchart TD
    UI[Jetpack Compose UI] --> VM[ViewModels / StateFlow]
    VM --> AR[AuthRepository]
    VM --> FR[ForecastRepository]
    VM --> JR[JournalRepository]
    UI --> LR[LocationRepository]
    AR --> FA[Firebase Authentication]
    AR --> FS[Cloud Firestore]
    LR --> OM[Open-Meteo Geocoding]
    FR --> DB[(Room / SQLite)]
    JR --> DB
    FR --> RET[Retrofit / HTTPS]
    RET --> PROXY[Flask proxy on Render]
    PROXY --> ADMIN[Firebase Admin token verification]
    PROXY --> API[FreeAstroAPI]
    WM[WorkManager] --> W[DailyForecastWorker]
    W --> AR
    W --> FR
    W --> N[Android local notification]
```

### Main project structure

```text
Endterm/
  app/
    src/main/java/com/example/astralite/
      MainActivity.kt
      background/         WorkManager and notifications
      data/local/         Room entities, DAOs and migration
      data/remote/        Retrofit API and response DTO
      data/repository/    Authentication, forecasts, location, journal
      domain/model/       Profile, location, forecast result and insight
      ui/screens/         Auth, forecast, journal and profile
      ui/viewmodel/       Screen state and actions
      ui/theme/           Material 3 theme
    src/androidTest/      Room DAO instrumentation tests
  firestore.rules
  gradle/
  server/                 Flask backend and deployment guide
  screenshots/
  README.md
```

## Network integration

- Firebase Authentication handles email/password registration, sign-in and persisted authentication sessions. Passwords are not stored by the application.
- Cloud Firestore stores user profile documents under `users/{uid}`. The supplied rules restrict access to the owner.
- Open-Meteo Geocoding uses a city-name query to provide selectable locations with latitude, longitude and time zone; it does not require GPS access.
- Retrofit sends HTTPS POST requests to the Flask proxy at `/forecast/daily` or `/forecast/weekly` with a Firebase ID token in the Authorization header and a JSON body containing the birth details and requested date or week.
- Firebase Admin verifies the token; the proxy calls FreeAstroAPI with its server-side secret key. The proxy accepts only supported forecast periods and limits requests to 20 per verified user per hour per process.
- A forecast is fetched when the requested date/profile/period has no matching cache entry or when the user explicitly refreshes it. Loading, errors, retries and cached-data fallback are handled by the client.

Backend origin configured in the app: https://astralite-api.onrender.com

See [backend setup instructions](server/README.md) for the server configuration, authentication contract and deployment procedure.

## Room database and offline functionality

The local SQLite database is named `astralite_journal.db`. Room schema version 2 has a non-destructive migration from version 1.

| Table | Purpose |
| --- | --- |
| journal_owners | Local account identity |
| journal_entries | Journal date, title, text, optional mood and modification time; foreign key to the owner |
| forecast_cache | Account-scoped daily or weekly JSON payload, forecast date, birth-input fingerprint and fetch time |

Journal CRUD operations are scoped by Firebase UID. The journal is available without the internet after authentication, and entries remain after restarting the application. Forecasts previously fetched for matching profile/date/period are available offline and can be viewed through the saved forecast archive. Cache entries are bounded to 60 per account; successful refreshes replace the matching entry, and failures preserve an existing entry.

Firestore profile reads use the server first, with local cache fallback when the network is unavailable. The journal and forecast archive are **device-local**, not cloud-synchronized across phones. Profile information is stored remotely. Signing out hides account-scoped data but does not delete Room entries; accessing the same local data requires the same account on the same device.

## Notifications and background work

- Users opt in through Profile. Android 13 and later require notification permission; the app creates a dedicated daily forecast notification channel.
- WorkManager schedules unique periodic work every 24 hours and supports a one-time check. Work requires network connectivity and non-low battery; temporary failures use exponential backoff and bounded retries.
- The worker verifies the active account, complete profile, permission and opt-in state, then retrieves today's forecast using ForecastRepository.
- A short insight is extracted from actual forecast data. Android posts a local notification and records the most recent notified date to prevent duplicates for the same account/day.
- Disabling alerts or signing out cancels associated work. Android determines the actual execution time; this is not an exact-time alarm or an FCM push notification.

## Technologies

- Kotlin, Jetpack Compose, Material 3, Navigation Compose
- MVVM, Repository, ViewModel, StateFlow, Flow, Kotlin Coroutines
- Firebase Authentication and Cloud Firestore SDK
- Retrofit, OkHttp, JSON, HTTPS REST
- Room 2.7.2, SQLite, KSP, explicit database migration
- WorkManager 2.10.1, NotificationCompat
- Python, Flask, Firebase Admin SDK, Gunicorn, Render
- FreeAstroAPI and Open-Meteo Geocoding

## Installation and configuration

### Android project

1. Clone the repository and select the Endterm branch:

   ```bash
   git clone --branch endterm https://github.com/bessonovagalina/Mobile-Programming.git
   cd Mobile-Programming/Endterm
   ```

2. Open `Endterm` (the folder containing `settings.gradle.kts`) in Android Studio. Use a compatible Android Studio version, Android SDK 37 as configured in the project, and Gradle JDK 21. The included Gradle wrapper manages the Gradle version. Minimum device API level is 26.

3. Set up Firebase:
   - For the existing deployed backend, use the Android client configuration for the same Firebase project, `astralite-fc90f`. Obtain the authorized configuration from the project owner; the file is intentionally not tracked in Git.
   - Alternatively create your own Firebase project, register the Android package `com.example.astralite`, enable Email/Password authentication and create a Cloud Firestore database.
   - Download the Android client `google-services.json` and place it in `Endterm/app/`. This is not the server service-account JSON.
   - Publish the rules in [firestore.rules](firestore.rules) in the Firestore Rules tab. If using your own Firebase project, deploy your own proxy with the matching Firebase project ID and update the URL as described below.

4. For the existing Firebase project, the public proxy URL is already configured in `app/src/main/res/values/forecast_config.xml`. To use another backend, set this resource to its HTTPS origin and follow [server/README.md](server/README.md). Never place the upstream API key or Firebase Admin private key in Android or GitHub.

5. Sync Gradle and build:

   Windows PowerShell:
   ```powershell
   .\gradlew.bat :app:assembleDebug --no-daemon --no-configuration-cache --max-workers=1 --console=plain
   ```

   macOS/Linux:
   ```bash
   bash gradlew :app:assembleDebug --no-daemon --no-configuration-cache --max-workers=1
   ```

6. Connect an Android device with USB debugging or use an emulator, then run the app from Android Studio. Register your own account, save the birth date and a selected birth city, and open Forecast. Allow notifications if you enable daily alerts.

No shared demo user or credentials are provided. A clean checkout requires the Firebase Android configuration before it can build successfully.

### Backend

The Python source and dependencies are in [server/](server/). Deploy on Render or another HTTPS Python hosting service with the Firebase project ID, a private Firebase Admin credential and FreeAstroAPI key. The deployed proxy URL is configured in Android. Full instructions: [server/README.md](server/README.md).

## Verification

The following steps can be used for manual testing:
1. Open the app as a guest, calculate a zodiac sign, and return to authentication.
2. Register a personal account and verify sign-in, invalid-input feedback, profile save and session restoration after restart.
3. Fetch daily and weekly forecasts; manually refresh and open a saved forecast.
4. Create, edit, filter and delete journal entries. Turn off internet access and confirm previously saved data and journal operations are available.
5. Restore connectivity, enable daily alerts and grant Android permission. Use **Check forecast now** and inspect the notification; repeated checks on the same day should not duplicate an alert.
6. Sign out and check that private screens are inaccessible. Verify that a different account cannot see previous account data.

Room instrumentation test sources `JournalDaoTest` and `ForecastDaoTest` cover CRUD, cache updates and account isolation. With a device connected and the project configured, run:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

The included device screenshots show sign-in, guest zodiac lookup, forecast display, journal, profile and a delivered notification. They do not constitute a full automated test report.

## Privacy and limitations

The upstream key and Firebase Admin credential remain on the server. Birth data necessary for forecasts is sent through the proxy to the forecast provider; journal content is not sent to it. No sample account credentials are published. Local data relies on Android app-private storage; there is no additional application-level database encryption. Forecast availability depends on internet connectivity, the running proxy and external provider quotas. The application's rate limit is per proxy process, not a distributed production quota.

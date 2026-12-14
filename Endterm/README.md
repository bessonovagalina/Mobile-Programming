# AstraLite — Endterm development, profile and journal milestone

This is the original Midterm Android Studio project updated with Firebase email/password authentication, guest mode and a remotely stored editable user profile. Zodiac lookup is retained; the previous Mood/History screens are replaced in navigation by a persistent journal. Random prediction generation was removed. This is not yet the complete Endterm submission.

## Setup
1. Open the folder containing `settings.gradle.kts` in Android Studio. Keep your existing Android SDK and Gradle JDK configuration.
2. Copy the `google-services.json` downloaded for your Firebase Android app (`com.example.astralite`) into `app/`. It is intentionally not included or tracked in Git.
3. Enable Email/Password authentication and create the default Firestore database in Firebase Console. Publish the rules from `firestore.rules` in the Rules tab.
4. Sync Gradle and run on an emulator or device with internet access. On Windows, run ` .\gradlew.bat assembleDebug` from the project root to check compilation.
5. Register a new account through the app. Do not use a shared demo account. Open Profile and save your birth details. Choose a birth city from the search results; coordinates and IANA timezone are filled automatically.

## Architecture
Compose UI -> AuthViewModel (StateFlow, viewModelScope) -> AuthRepository -> Firebase Authentication / Cloud Firestore. Firestore profile documents are stored at `users/{uid}`. Profile reload can recover a missing document after partial registration failure. Firebase persists the sign-in session. Guest mode permits zodiac lookup, not the journal or profile. Journal data is scoped by Firebase UID.

## Manual verification
- Guest can calculate zodiac sign and return to sign-in.
- Register, open Profile, save valid fields, reload and confirm Firestore document.
- Invalid email/password and mismatched passwords display feedback.
- Restart and verify the session survives. Sign out and verify guest cannot see private screens.
- Register a different account and verify separate profile data.
- Disconnect internet and check profile error and retry.

## Still to implement for Endterm
Room forecast caching, FreeAstroAPI via secure backend/Retrofit, daily and weekly forecasts, WorkManager and notifications, final screenshots and defense documentation. This update has not been compiled or run in the archive creation environment (no Android SDK or Firebase configuration).

## Update 2 — Profile and Journal
- Birth city autocomplete uses Open-Meteo Geocoding (GeoNames), with explicit selection of a matching city and automatic latitude, longitude and IANA timezone. Only the city query is sent to this service. https://open-meteo.com/en/docs/geocoding-api
- Native date and time pickers; unknown birth time is supported. Existing saved coordinates remain usable until the city is changed.
- Journal replaces the old Mood/History tabs. Room stores entries locally, with a foreign key to a local owner UID and UID-scoped queries. Create, read/edit and delete (confirmation), optional mood, date filtering; Flow updates the list. No cloud journal sync or encryption beyond Android app storage isolation. Existing in-memory moods cannot be migrated after process death. Do not uninstall if you wish to retain journal data.
- Room 2.7.2 + KSP added; previously working Firebase/Compose versions unchanged. Schema version 1, generated schema in app/schemas; future changes require explicit migrations.
- Test: create two accounts, save a birth city, check coordinates in Firestore, create/edit/delete journal entries, switch accounts and verify isolation, enable airplane mode after signing in and verify local CRUD after restart. City search and cloud profile refresh need internet. Forecasts and notifications are not implemented yet.
- Update the existing working project, retaining app/google-services.json and local.properties. Run Gradle sync and assembleDebug before deploying. No API key required for city search.

Automated instrumentation test: `JournalDaoTest` checks CRUD and cross-account isolation; run `./gradlew connectedDebugAndroidTest` with a device connected. Test source is included but not executed in the archive creation environment.

## Update 3 — Personal forecasts
Signed-in users have a Forecast tab with daily/weekly selection, clickable transit interpretations, refresh, loading/error states and a bounded private local cache. Guest zodiac lookup remains available. The client uses Retrofit and a Firebase-authenticated Python proxy. See server/README.md for deployment and configure the HTTPS origin in forecast_config.xml. The upstream key must never be embedded in Android. This code is not yet tested against a deployed proxy or compiled on the device. Notifications remain a later milestone.

## Update 4 — Room forecast cache
Database version 2 adds forecast_cache with an explicit non-destructive migration from version 1. The existing journal tables are unchanged. Cached forecasts are scoped to account, birth details, period and date. A successful refresh upserts the row; a failed refresh preserves it. Saved dates are observed through Room Flow; the Forecast screen can open saved dates, including offline. Previous preference entries are imported lazily when their exact key is requested. Firestore profile reads fall back to its persistent local cache on network unavailability, without creating a new profile offline. Offline access requires prior successful sign-in and cached profile/forecast. Test by fetching daily and weekly, creating a journal entry, closing the app, enabling airplane mode, reopening, switching periods, opening saved forecasts and verifying journal data remains. ForecastDaoTest covers cache refresh and isolation. Migration and device testing remain to be performed. Notifications remain a later milestone.

## Update 5 — Background work and notifications
The Profile screen has an opt-in daily forecast alert and a Check forecast now action. Notification permission is requested on Android 13+, and a daily forecast notification channel is created. The setting is local to this device and Firebase UID. WorkManager schedules unique periodic work every 24 hours and a one-time check, requiring network connectivity and non-low battery, with exponential backoff and up to three retries on temporary errors. The worker retrieves the profile, reuses today's valid Room forecast or fetches it via Retrofit and saves it, then posts a notification. It never sends journal data and avoids duplicate alerts per account/day. Sign-out or disabling alerts cancels private work; the worker also checks account and opt-in before retrieving and notifying. Android controls timing, so this is not an exact alarm. Opening a notification starts the Forecast screen. Network DTO, API interface, Room entity and forecast result are in separate packages; variable interpretation blocks retain JSON representation.

### Notification verification
1. Save a complete birth profile. Enable Daily forecast alerts in Profile and grant permission. A one-time worker runs when constraints allow.
2. Verify a real forecast is saved and a notification appears. Tap it to open AstraLite. Check forecast now can exercise the same background operation during the defense. A second run on the same day does not duplicate the notification.
3. Disable internet and request a background check; it should remain queued until connected. Re-enable network. On a low battery device, connect a charger. Check errors and retries in Android Studio Background Task Inspector.
4. Disable alerts or sign out and verify pending work is cancelled. Test permission denial and account switching. Do not claim exact delivery times.

Build, instrumentation tests, notification permission and background delivery require device verification. Final submission screenshots and defense preparation remain outstanding.

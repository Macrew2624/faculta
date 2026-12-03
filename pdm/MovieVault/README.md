# MovieVault

MovieVault is a native Android application for managing a personal movie collection. The Android client is written in Kotlin with Jetpack Compose and Material 3. It uses a Node.js/Express REST API backed by SQLite for real accounts and movie data.

## Features

- Register and sign in with an email and password.
- Store the JWT encrypted in Preferences DataStore, with its AES key protected by Android Keystore; persist account identity and restore the session after restart.
- Save the theme choice, movie notification preference, and last successful movie synchronization time in Preferences DataStore.
- Open Settings to change preferences, view the last sync time, and sign out.
- Attach the JWT to protected API calls and clear it on sign out.
- List, search, filter by genre, and sort movies by title, year, or rating.
- View, create, edit, delete, and mark movies watched or unwatched.
- Show loading, empty, validation, and API/network error states.
- Load the movie collection from Room first and keep it available without a connection.
- Queue offline creates, edits, and deletes in a durable Room outbox; WorkManager uploads them when connectivity returns.
- Show whether the collection is synchronized, waiting for connectivity, or has a failed change that needs attention.
- Post permission-aware notifications for completed/failed synchronization and restored internet access.
- Scope all movie access to the authenticated user on the server.

## Project layout

```text
app/src/main/java/com/movievault/app/
  data/local/       Room movie entity, DAO, database migration, outbox, and mappers
  data/remote/       Retrofit API interfaces and JSON models
  data/secure/       AES-GCM JWT encryption backed by Android Keystore
  data/preferences/  Preferences DataStore for session and app settings
  domain/model/      Movie and movie input models
  navigation/        Navigation Compose graph and destinations
  network/           Retrofit/OkHttp, JWT interceptor, connectivity, and WorkManager sync
  notifications/     Notification channel and permission-aware notification helper
  repository/        Auth and movie API access/error mapping
  ui/auth/           Login/register screens and AuthViewModel
  ui/details/        Movie details screen and ViewModel
  ui/form/           Reusable add/edit form and ViewModel
  ui/home/           Movie list screen and ViewModel
  ui/settings/       Settings screen and preferences ViewModel
  ui/theme/          Dark/light cinematic Material 3 palettes
backend/
  src/               Express routes, validation, SQLite, JWT middleware
  test/              HTTP integration tests using a temporary SQLite database
```

The Android presentation uses MVVM: composables render state and send user actions, ViewModels coordinate coroutines and screen state, repositories call Retrofit, and the backend owns persistence and user-level authorization. PreferencesRepository exposes DataStore values as Flows and performs writes with suspending operations. It keeps the JWT encrypted using the existing Android Keystore key, and stores no passwords or authentication secrets in Room. Room holds user-scoped movie data and a separate durable operation outbox. Server refreshes merge around outbox entries so pending edits and delete tombstones are not replaced by stale responses. WorkManager uses a connected-network constraint; rejected or uncertain operations remain marked failed until the user retries them.

## Android2 implementation

### Room Database

`MovieDatabase` stores the authenticated user's downloaded movie rows in `movies`. `MovieDao` exposes those rows as Flow, and the movie list observes that Flow as its UI source. API refreshes merge server rows into Room, while pending local operations protect their rows and deletion tombstones from stale server responses. The `pending_movie_operations` table is a durable per-user outbox for offline creates, edits, and deletes. Room version 2 migrates existing version 1 installations without dropping cached movies. Credentials and JWT values are never stored in Room.

### DataStore

`PreferencesRepository` uses Preferences DataStore for the AES-GCM encrypted JWT, user ID, username, logged-in state, theme, notification setting, last successful sync time, last known network state, and notification event deduplication keys. The JWT encryption key remains in Android Keystore. Authentication data is cleared on logout while user preferences remain saved.

### WorkManager

`MovieSyncScheduler` registers unique periodic synchronization every 15 minutes with a connected-network constraint. It also queues unique one-time work after local changes, on connectivity restoration, after login, or from Settings with **Sync Now**. `MovieSyncWorker` uses `CoroutineWorker`, uploads the current account's Room outbox, refreshes movies from Retrofit, saves them into Room, and records a successful timestamp. Transient IO and server failures use WorkManager retry with backoff; missing, expired, or rejected authentication leaves the outbox intact. Permanent movie conflicts remain recorded for a later retry. A process mutex keeps periodic and one-time workers from uploading concurrently.

### Connectivity monitoring

`NetworkMonitor` uses `ConnectivityManager.registerDefaultNetworkCallback`. A network counts as online only when its active capabilities include both `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`; Wi-Fi state alone is not used. Its Flow filters duplicate states and unregisters its callback when collection ends. `MovieVaultApplication` observes transitions while the app is backgrounded, requests one unique sync when connectivity returns, and the list ViewModel shows Online/Offline status plus short connection lost/restored messages. Room continues serving the collection offline.

### Notifications

`NotificationHelper` creates the `movievault_updates` channel and posts notifications with `NotificationCompat` and a dedicated monochrome movie icon. Android 13+ permission is requested when notifications are enabled from Settings. Every notification checks both the persisted preference and the current OS permission; denied permission is handled without crashing. DataStore event keys suppress duplicate sync notifications across worker retries and duplicate connection callbacks.

### How to test Android2 features

Run the backend first (`npm start` from `backend`), then open the project in Android Studio and run the `app` configuration on an emulator or device. Log in with a test account; use a second account to confirm movie ownership remains isolated.

1. **Room persistence and live UI:** Open Collection while online, wait for movies to load, then force stop and reopen MovieVault. The downloaded movies should appear from Room immediately and the list should reflect a movie after add/edit/delete without restarting. Confirm the corresponding changes are present through the backend API or after refreshing online.
2. **Offline mode and outbox:** With movies downloaded, enable Airplane mode. Open the cached collection, add a movie, edit a cached movie, and delete another. The list should remain usable and show Offline/pending status. Force stop and reopen while still offline; the rows and pending operations should remain. Disable Airplane mode and wait for the unique sync work; pending changes should upload and the list should converge with the backend.
3. **DataStore and logout:** In Settings, change the theme and notification preference, force stop and reopen, and confirm both choices remain. Log out and verify the app returns to Login; sign back in and confirm the token-backed session restores protected movie access. Account preferences should remain saved.
4. **WorkManager periodic and manual work:** In Android Studio, open **App Inspection > Background Task Inspector** and inspect `movievault-periodic-sync` and `movievault-one-time-sync`. Confirm there is one unique periodic chain with a 15-minute interval and connected constraint. Tap **Sync Now** in Settings to enqueue the one-time worker. Android may delay periodic execution for battery and scheduling policy, so use Sync Now for an immediate check.
5. **Retry behavior:** Keep a pending offline change, restore network access, then temporarily stop the backend before the one-time worker runs. WorkManager should show the worker retrying; start the backend again and verify the outbox drains on a later attempt. Permanent API validation/ownership errors remain visible as failed outbox entries rather than being discarded.
6. **Connectivity transitions:** With the app open, toggle Airplane mode or disconnect/reconnect the emulator network. The movie screen should change between Online and Offline and briefly display the lost/restored message. On restoration, one unique connected-network sync should be queued; duplicate network callbacks should not create duplicate chains.
7. **Notifications and Android 13 permission:** On API 33+, enable Movie notifications in Settings and grant the system prompt. Run Sync Now and verify a MovieVault sync notification; stop the backend or cause a retained failed operation to verify the failure notification. Toggle Wi-Fi/Airplane mode to test the connection-restored notification. Disable the app preference and repeat; no MovieVault notifications should appear. Deny `POST_NOTIFICATIONS` and confirm the app remains usable without a crash. On Android 12 and older, the runtime prompt is not required.
8. **Android1 authentication and movie CRUD:** Register a new account, sign in, attempt an invalid login, and exercise list, details, add, edit, watched state, and delete with the backend running. Verify a second account cannot see or modify the first account's movies.

The backend API integration test can also be run independently with `npm test` from `backend`; it covers registration/login, invalid login, owner-scoped CRUD, validation, and cross-account access.

## Android3: sensors, animations, and location/maps

The Android app module uses AndroidX Compose Animation, Google Play Services Location, the coroutine Task `await()` adapter, and Google Maps Compose. These features are integrated with the existing MVVM, Room, and Navigation Compose layers.

### SensorManager and accelerometer

`sensors/SensorManagerDataSource` and `SensorRepository` use the actual `SensorManager` accelerometer (`TYPE_ACCELEROMETER`). The repository compares three-axis acceleration changes against a configurable threshold and applies a cooldown so one shake does not trigger repeatedly. `ShakeToDiscoverViewModel` chooses a random movie from the signed-in user's locally stored Room collection; it does not fabricate movie or sensor readings. Collection starts only while the Discover screen is started and stops with its lifecycle. Devices with no accelerometer show a supported unavailable state; an empty local collection gets its own message.

### Rotation Vector sensor

`OrientationRepository` reads `TYPE_ROTATION_VECTOR`, converts its rotation matrix to pitch and roll, smooths and bounds the values, and exposes them through `StateFlow`. The Discover UI uses this live sensor output for a subtle tilt indicator and limited poster parallax. The listener is registered only while Discover is active and unregistered on stop. The screen remains usable when the rotation-vector sensor is absent.

### Jetpack Compose animations

Compose Animation provides reusable fade-and-slide Navigation Compose transitions, entrance animation for movie cards, a poster fade after Coil loads its image, animated watched labels, and animated changes to the shaken movie selection. The UI uses normal Compose state and keeps cards and buttons interactive during animation. Existing `CircularProgressIndicator` components animate while loading.

### FusedLocationProviderClient and runtime permissions

`LocationProvider` wraps `FusedLocationProviderClient` for a one-time, balanced-power current-location request. Location is requested only after the user selects **Record cinema visit** or requests recentering on the map; no continuous or background location is requested. The runtime permission flow accepts approximate or precise foreground location. Denial, unavailable location services, and a missing location result are surfaced as retryable UI states, and no visit is saved until permission and a real coordinate are available.

### Google Maps integration

`CinemaMapScreen` observes saved visits through `CinemaMapViewModel` and shows a marker for each saved coordinate. Selecting a marker reveals its cinema, associated movie, visit date, and description, with a route to that movie's details. The map can center on the current device location after permission is granted; without permission the saved markers remain visible. Supply a restricted Maps SDK for Android key in the ignored root `local.properties` file as `MAPS_API_KEY=your_restricted_key`. Gradle passes it through a manifest placeholder; it is not stored in source. Without a key, the app builds and shows setup guidance in place of map tiles.

### Cinema visit storage in Room

`CinemaVisitEntity`, its DAO, and schema version 3 persist cinema name, movie/user association, real latitude/longitude, optional description, and visit time locally. The repository scopes reads and deletes to the signed-in user and joins movie titles for the map and **My Cinema Visits** list. Room Flows update the list and map markers after creation or deletion. A visit whose movie is unavailable remains safe to display and delete. Cinema visit coordinates are local-only and are not sent to the backend.

To verify Android3, use the following checks in addition to the Android1/Android2 checks above:

1. **Shake and sensors:** Download movies while signed in, open Discover, and gently shake an Android device with an accelerometer. Confirm a locally saved random movie appears and its Details action navigates correctly. Confirm unavailable-sensor and empty-collection messages on an appropriate device/state. Tilt the device and check the restrained poster parallax. Leave Discover and return to confirm sensor listeners track the screen lifecycle.
2. **Location permission and services:** From movie details choose **Record cinema visit** and grant approximate location. Save a cinema name and optional description, then confirm the visit is present after restarting. Repeat after denying permission and verify no visit is written. Disable system Location services and retry; confirm the app explains the failure without crashing. Re-enable services and confirm a location can be requested.
3. **Visits and map:** Open **My Cinema Visits**, verify the cinema, movie, date, and coordinates, open the visit through the map intent, open its associated movie, and delete it. Confirm the visit disappears from the list and map marker after Room emits its change. Configure a Maps API key to test actual map tiles; tap a marker and verify its visit details and movie navigation.
4. **Animations:** Run the app normally, scroll the collection, open movie details, and toggle watched state. Confirm cards enter, posters fade in, status labels transition, navigation animates, and buttons remain responsive.

The supplied development environment has no attached Android device. An emulator can validate app startup and basic UI/lifecycle behavior, but emulator-injected motion is not a physical-device shake test. For the real accelerometer shake and location-provider behavior, use an Android device. Google Map tile rendering additionally requires a valid restricted Maps SDK key.

The manifest declares foreground approximate and precise location permissions. It does not request background location. The Maps Compose screen reads saved `CinemaVisit` rows through `CinemaVisitRepository` and a user-scoped Room join to movie titles, displays a marker for each recorded visit, and shows the selected cinema, movie, visit time, description, and a details link. With permission, a one-shot Fused Location read centers the map on the device; without permission, all saved markers remain available and the location button can request access. The map API key is configured in the ignored root `local.properties` file using `MAPS_API_KEY=your_restricted_key`; it is passed through a manifest placeholder and is never placed in Kotlin source. The debug build works without a key, but the map screen displays setup guidance until a valid Maps SDK for Android key is provided.

**My Cinema Visits** is a Room-backed screen with a user-scoped live list, visit date and real coordinates, an external `geo:` map action, a link to the associated movie, and confirmation before deleting. The Room Flow also feeds the Cinema Map, so deleting a visit removes its marker automatically. If a movie was removed, the saved visit still appears with an unavailable-movie label and its map/delete actions remain usable.

To test the map, add a Maps SDK for Android key restricted to the MovieVault Android application in `local.properties`, rebuild, sign in, and open **Cinema Map** from the bottom navigation or the map button on the Collection screen. Record visits for one or more movies and check that every saved cinema appears as a marker. Tap a marker to verify its movie title, visit date, description, and **Open movie details** action. Also test the empty collection state and deny location permission; saved markers should still appear, while the location button can request permission again. A granted permission centers the map on the current device location.

## Android dependencies

- Android Gradle Plugin `9.5.3`, Kotlin `2.2.21`, Gradle `9.6.0`, Java target `17`.
- Jetpack Compose BOM `2025.10.00` and Material 3 for the native UI.
- Navigation Compose `2.9.5` for login, register, list, details, and add/edit routes.
- AndroidX Lifecycle `2.9.4` and Kotlin Coroutines `1.10.2` for ViewModels and asynchronous state.
- Room `2.8.5` with KSP for persistent, user-scoped movie caching.
- WorkManager `2.12.0` for unique 15-minute periodic sync, one-time sync, and queued offline changes.
- Retrofit `3.0.0`, Gson converter `3.0.0`, and OkHttp `4.12.0` for REST calls and the JWT interceptor.
- Preferences DataStore `1.2.1` and Android Keystore for encrypted session and saved app preferences.
- Coil `3.3.0` with OkHttp networking for movie posters.
- Google Play Services Location `21.4.0`, Maps Compose `6.12.0`, and Coroutines Play Services `1.10.2` for Android3 location/maps foundations.
- Compose Animation from the existing Compose BOM for screen transitions, card entrance, poster fades, watched status, and selection changes.

The backend uses Express `5.1.0`, Node's built-in SQLite, `bcryptjs` `3.0.3`, `jsonwebtoken` `9.0.2`, and Zod `4.1.12`.

## Requirements

- Android Studio with Android SDK 36 and a Java 17 runtime (Android Studio's bundled JBR is suitable).
- Node.js 22.13 or newer and npm for the backend (Node's built-in `node:sqlite` is used).
- An Android emulator or a physical Android device.

## Start the backend

From the `backend` directory:

```powershell
npm install
Copy-Item .env.example .env
```

Set `JWT_SECRET` in `backend/.env` to a private random secret of at least 32 characters. For example, generate one with:

```powershell
node -e "console.log(require('node:crypto').randomBytes(48).toString('hex'))"
```

Then start the API:

```powershell
npm start
```

The API listens on `http://localhost:3000` by default and creates `backend/data/movievault.sqlite`. The Android emulator reaches the host computer through `http://10.0.2.2:3000/`; this is the debug build's default API address. For a physical device, set the address to the computer's LAN IP and ensure both devices can reach one another.

Backend API integration tests use a disposable database and do not touch the development database:

```powershell
npm test
```

## Open and run the Android app

1. Open the project root (`MovieVault`) in Android Studio and allow Gradle sync to finish.
2. Start the backend before using authentication or movie features.
3. Select an emulator or connected device and run the `app` configuration.

The application ID and package name are `com.movievault.app`; the launcher name is **MovieVault**. Debug builds allow HTTP for local development. Release builds require HTTPS.

To use a different API host, pass a Gradle property with a trailing slash, for example:

```powershell
./gradlew.bat assembleDebug -PmovieVaultApiBaseUrl=http://192.168.1.20:3000/
```

To build a debug APK from Android Studio, choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**. The command-line equivalent is:

```powershell
./gradlew.bat assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Backend API

| Method | Endpoint | Access |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Public |
| `POST` | `/api/auth/login` | Public |
| `GET` | `/api/movies` | JWT required |
| `GET` | `/api/movies/:id` | JWT required; owner only |
| `POST` | `/api/movies` | JWT required |
| `PUT` | `/api/movies/:id` | JWT required; owner only |
| `DELETE` | `/api/movies/:id` | JWT required; owner only |

Movie data is never seeded or mocked in the Android app. All movie screens use the backend API.

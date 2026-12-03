# Android2 project plan

MovieVault already has the Android and backend features from the first assignment. This plan extends that project in-place and preserves its repositories, domain models, ViewModels, and Compose screens.

## Existing code to reuse

- `app/src/main/java/com/movievault/app/data/secure/TokenStore.kt` already persists the JWT in Preferences DataStore and encrypts it with an Android Keystore key. Keep this as the session store; do not introduce a second token store.
- `app/src/main/java/com/movievault/app/domain/model/Movie.kt` contains the existing movie model. Add a separate Room entity rather than putting Room annotations on the Retrofit/domain model.
- `app/src/main/java/com/movievault/app/repository/MovieRepository.kt` is the integration point for local cache reads/writes and remote synchronization.
- Existing `MovieListViewModel`, `MovieDetailsViewModel`, and `MovieFormViewModel` remain responsible for screen state and should use the repository rather than Room or Retrofit directly.
- `app/src/main/java/com/movievault/app/network/NetworkModule.kt` remains the Retrofit/OkHttp setup. Connectivity monitoring can use Android's `ConnectivityManager` without an additional library.
- `MainActivity.kt` / Compose app entry is where a notification permission request can be integrated once the notification flow is defined.

## Planned implementation files

| Area | New files | Existing files to modify |
| --- | --- | --- |
| Local database | **Implemented:** `data/local/MovieEntity.kt`, `MovieDao.kt`, `MovieDatabase.kt`, `MovieMappers.kt` | **Implemented:** `repository/MovieRepository.kt` and `navigation/MovieVaultApp.kt` provide the database and observe/sync through Room |
| Preferences | None required for JWT; add `data/preferences/AppPreferencesStore.kt` only for app settings such as sync preferences | `data/secure/TokenStore.kt` remains the existing JWT DataStore implementation |
| Background sync | `worker/MovieSyncWorker.kt`, `MovieSyncScheduler.kt` | Repository sync operations; application startup only if explicit scheduling is required |
| Connectivity | `network/ConnectivityObserver.kt` | `AndroidManifest.xml` for `ACCESS_NETWORK_STATE`; repository/ViewModels/work scheduling consume the observer as needed |
| Notifications | `notifications/MovieNotificationManager.kt` | `AndroidManifest.xml` for `POST_NOTIFICATIONS`; Activity or Compose entry for the Android 13+ runtime permission request |

Room uses KSP for Kotlin code generation and is now the movie list's observable local source. The repository refreshes the active user's Room rows after a successful backend response and updates local rows after successful CRUD calls. Cached rows remain available after app restart and are scoped by the JWT subject. WorkManager uses its coroutine-capable `work-runtime` artifact. AndroidX Core is already present and supplies notification compatibility APIs; connectivity uses platform services. The manifest permissions are declared, while worker scheduling, connectivity observation, runtime notification permission prompting, and notification channel behavior remain for their feature implementation steps.

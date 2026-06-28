# Architecture

## Stack

- Kotlin
- Jetpack Compose and Material 3
- Firebase Authentication
- Cloud Firestore
- Credential Manager and Google ID
- Firebase AI Logic with Gemini Developer API (optional)

## Main source files

| File | Responsibility |
| --- | --- |
| `MainActivity.kt` | Compose theme, navigation, screens, forms, charts, dialogs, and presentation logic |
| `AuthManager.kt` | Google/email authentication and Firebase/public profile creation |
| `AppStore.kt` | UID binding, realtime Firestore listeners, state, validation, calculations, and persistence |
| `FitnessAiCoach.kt` | Fitness-domain gate, anonymized record context, Gemini system instruction, and AI requests |
| `firestore.rules` | User data isolation and authenticated social collection access |

## Navigation

The five main destinations are hosted in a `HorizontalPager`:

1. Dashboard
2. Workouts
3. Nutrition
4. Progress
5. Profile/More

Bottom navigation animates the pager. Finger swipes update the selected bottom item. Coach and Friends are secondary screens opened from Dashboard/Profile.

## Authentication and state lifecycle

1. Firebase restores or creates an authenticated user.
2. `AppStore.bindUser(uid)` clears previous in-memory state before attaching listeners.
3. Fitness data is read only from `users/{uid}/fitness/summary`.
4. Sign out removes listeners and clears state so records cannot leak to another account.
5. Mutations update Compose state and write the complete bounded summary document.

## Data limits

- Workout history: latest 100 sessions
- Weight history: latest 365 entries
- AI context: only summary counts and up to 12 recent exercise names
- Name, email, user ID, and friend data are not sent to the AI model

## Known structural improvement

`MainActivity.kt` is intentionally still a compact prototype implementation. The next major refactor should separate screens, ViewModels, repositories, models, and navigation into dedicated packages. See [OPTIMIZATION_ROADMAP.md](OPTIMIZATION_ROADMAP.md).

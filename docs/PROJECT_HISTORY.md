# FitAI Project History

Last updated: 2026-06-28

## Initial implementation

- Created a Kotlin/Jetpack Compose Android app from the supplied FitAI reference screens.
- Added Dashboard, Workouts, Coach, Nutrition, Progress, Friends, and onboarding UI.
- Added launcher icon resources and a debug APK build.

## Firebase integration

- Added Firebase Authentication with Google Credential Manager and email/password flows.
- Registered package `com.fitai.app` and configured `app/google-services.json`.
- Added Cloud Firestore and user-scoped security rules.
- Added debug signing SHA-1 and SHA-256 configuration.
- Added Android internet permission.

## Removal of prototype data

- Removed `Alex`, example friends, fixed meals, fixed weights, fabricated health metrics, and preset workout results.
- Replaced shared preferences containing sample defaults with a Firebase UID-bound store.
- Added schema version `2`; old prototype summary documents are cleared once instead of being treated as user records.
- New authenticated users now begin with empty records.

## Functional tracking

- Added workout creation, active timer, exercise sets, set completion, history, calories, streak calculation, and personal records.
- Completed workout logs now retain the names of exercises actually completed.
- Added daily meals, calories, protein, carbohydrates, fat, calorie goals, water, weight history, and health entries.
- Added real progress charts, consistency grid, sharing, invite codes, authenticated friends, and challenges.

## Account and usability

- Dashboard greeting uses current local time and Google/Firebase display name.
- Avatar opens Profile & Settings with name, email, user ID, theme, guide, friends, and sign out.
- Added persistent light/dark mode including system bars.
- Added a first-run guide showing exercise and meal examples without saving demo records.
- Added finger-swipe navigation synchronized with the five bottom destinations.
- Combined Nutrition and Health into one destination with internal switching, record-based charts, and no fabricated wearable metrics.

## Scoring and AI

- Fitness score is calculated from recent workouts, streak, meal logging, and tracking activity.
- Tapping the score opens the exact point breakdown.
- Weight card shows latest direction and recent average instead of an entry count.
- Added optional Firebase AI Logic integration with a local fitness-topic filter and fitness-only system instruction.

## Verification history

- Google OAuth client entries and generated `default_web_client_id` were verified.
- Multiple `assembleDebug` builds passed after Firebase and data-store changes.
- Android Lint was attempted; the current Kotlin/UAST pairing crashes in Compose collection detectors, so only the crashing detector IDs are disabled in Gradle.

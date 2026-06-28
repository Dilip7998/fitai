# FitAI Android

FitAI is a native Android fitness tracker built with Kotlin, Jetpack Compose, Material 3, Firebase Authentication, Cloud Firestore, and optional Firebase AI Logic.

## Current features

- Google and email/password authentication
- Per-user Firestore records isolated by Firebase UID
- Time-aware greeting and authenticated profile details
- Swipeable Dashboard, Workouts, Nutrition, Progress, and More screens
- Workout timer, exercises, sets, completion, history, calories, streaks, and personal records
- Combined Nutrition/Health destination with daily meals, macros, health history, sleep, heart-rate and weekly-weight cards
- Explainable fitness score calculated only from user records
- Weight direction, latest change, average, and history chart
- Friends, invite codes, connections, and challenges
- First-run workout and meal walkthrough that does not insert sample data
- Persistent light/dark theme
- Optional fitness-only Gemini coach through Firebase AI Logic

New users start with empty records. Prototype sample data is not displayed or copied between accounts.

## Documentation

- [Project history](docs/PROJECT_HISTORY.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Firestore data model](docs/FIRESTORE_DATA_MODEL.md)
- [AI coach setup](docs/AI_COACH_SETUP.md)
- [Optimization roadmap](docs/OPTIMIZATION_ROADMAP.md)
- [Firebase setup](FIREBASE_SETUP.md)
- [Privacy policy](docs/index.md)

## Run

1. Open this folder in Android Studio.
2. Use JDK 17 and Android SDK 36.
3. Complete [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
4. Select a device or Google Play-enabled emulator and run `app`.

Terminal build:

```bash
./gradlew assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

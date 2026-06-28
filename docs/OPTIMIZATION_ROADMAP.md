# Optimization Roadmap

## High priority

- Split `MainActivity.kt` into screen files and reusable components.
- Introduce ViewModels with `StateFlow` and lifecycle-aware collection.
- Move Firebase operations behind repository interfaces.
- Replace the single summary document with subcollections for meals, workouts, weights, and health records to avoid document growth and write contention.
- Add server timestamps and timezone-aware daily aggregation.
- Add unit tests for streaks, score calculation, topic filtering, and Firestore decoding.
- Add Compose UI tests for sign-in, swipe navigation, first-run guide, logging, and account switching.

## Security and production

- Enable Firebase App Check with Play Integrity.
- Add separate Firebase projects for development and production.
- Add release signing and register release SHA fingerprints.
- Configure Remote Config for the AI model name and response limits.
- Add rate limiting/usage monitoring for AI.
- Review health-data privacy requirements and add consent/export/delete-account flows.

## User experience

- Replace text glyphs with Material vector icons.
- Add snackbars and field-level validation instead of silent invalid submissions.
- Add confirmation for workout deletion, meal deletion, and sign out.
- Add Health Connect integration so supported metrics can be imported with permission.
- Add exercise search/catalog, muscle groups, reusable workout templates, and editable history.
- Add meal history by date and customizable macro targets.
- Add offline/sync indicators and conflict handling.

## Performance

- Use lazy/filtered Firestore queries instead of loading all social data.
- Paginate long workout and meal histories.
- Cache derived score and chart datasets with `derivedStateOf`.
- Upgrade the Compose BOM and Activity libraries after regression testing.

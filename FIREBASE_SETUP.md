# Firebase, Google Sign-In, and AI setup

Google/email authentication and cloud sync require a Firebase project. The package name is `com.fitai.app`.

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Add an Android app with package name `com.fitai.app`.
3. Add this machine's debug SHA-1 and SHA-256 fingerprints:

   ```bash
   ./gradlew signingReport
   ```

4. In **Authentication → Sign-in method**, enable **Google** and **Email/Password**.
5. Download the updated `google-services.json` and place it at:

   ```text
   app/google-services.json
   ```

6. Create a Cloud Firestore database and deploy the included user-scoped rules:

   ```bash
   firebase deploy --only firestore:rules
   ```

7. Sync and rebuild the project. The Gradle script detects `google-services.json` automatically and enables the Google Services plugin.

The current rules also cover authenticated public profiles, friend connections, and challenges. Publish the rules again whenever [firestore.rules](firestore.rules) changes.

## Optional fitness-only AI coach

The app includes the Firebase AI Logic client, but the API must be enabled in your Firebase project:

1. Open **Firebase Console → AI Logic**.
2. Click **Get started**.
3. Select **Gemini Developer API**. It supports no-cost Spark-plan development; Vertex AI requires billing.
4. Do not manually place a Gemini API key in Kotlin or `google-services.json`.
5. During development, verify the coach works, then enable **Firebase App Check → Play Integrity** before production.
6. Rebuild and ask a fitness-related question from the Coach screen.

The app rejects clearly unrelated questions before calling Gemini and also applies a fitness-only system instruction. See [docs/AI_COACH_SETUP.md](docs/AI_COACH_SETUP.md).

Do not commit `google-services.json` to a public repository.

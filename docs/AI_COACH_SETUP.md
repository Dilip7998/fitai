# Fitness-Only AI Coach

## Provider choice

FitAI uses Firebase AI Logic with the Gemini Developer API. Firebase documents this provider as available on the no-cost Spark plan for development; Vertex AI requires Blaze billing.

Official references:

- [Firebase AI Logic Android setup](https://firebase.google.com/docs/ai-logic/get-started)
- [System instructions](https://firebase.google.com/docs/ai-logic/system-instructions)
- [Production checklist](https://firebase.google.com/docs/ai-logic/production-checklist)
- [Gemini Developer API pricing](https://ai.google.dev/gemini-api/docs/pricing)

## Enable it

1. Open Firebase Console for `workoutmonitoring`.
2. Select **AI Logic → Get started**.
3. Choose **Gemini Developer API**.
4. Keep the Firebase-generated key out of the source code.
5. Rebuild the app.
6. Before production, enable App Check with Play Integrity and restrict Firebase API keys to the Android application.

## Scope enforcement

The implementation uses defense in depth:

1. `FitnessAiCoach.isFitnessQuestion()` blocks clearly unrelated questions locally, before network usage.
2. A system instruction restricts Gemini to fitness, workouts, nutrition, hydration, recovery, sleep, and tracked progress.
3. The prompt includes only fitness summaries. It excludes name, email, UID, and friend data.
4. Medical diagnosis, medication advice, and certainty about injuries are prohibited.

No generative model can provide an absolute guarantee against every jailbreak. The local topic gate is therefore required even when system instructions are present.

## Free-tier caveats

- Free model availability and quotas can change.
- Free-tier content may be used by Google to improve products; review current pricing/data terms before production.
- If the Firebase project is linked to billing, Firebase documentation states Gemini Developer API usage may become pay-as-you-go.

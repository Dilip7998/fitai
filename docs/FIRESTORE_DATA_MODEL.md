# Firestore Data Model

## Private user documents

```text
users/{uid}
users/{uid}/fitness/summary
```

Only the authenticated matching UID can read or write these paths.

`users/{uid}` contains profile metadata:

- `name`
- `email`
- `updatedAt`

`fitness/summary` currently contains:

- `schemaVersion`
- `waterMl`, `calorieGoal`
- `heartRate`, `dailySteps`, `sleepMinutes`, `bodyFatPercent`
- `bloodPressureSystolic`, `bloodPressureDiastolic`
- `healthHistory[]` for real chart readings
- `activeWorkoutName`, `workoutStartedAt`, `activeWorkoutSets[]`
- `workoutHistory[]`, including actual `exercises[]`
- `meals[]`
- `weightHistory[]`
- `personalRecords{}`
- `invitesSent`, `updatedAt`

## Social collections

```text
publicProfiles/{uid}
connections/{sortedUidPair}
challenges/{challengeId}
```

- Public profiles expose only a display name to authenticated users.
- A connection has exactly two participant UIDs.
- A challenge has two participant UIDs, sender, recipient, type, status, and timestamp.
- Firestore rules require the signed-in user to be one of the participants.

## Record maps

Meal:

```text
id, name, description, calories, proteinGrams, carbsGrams, fatGrams
```

Workout set:

```text
id, exercise, weightKg, reps, complete
```

Workout log:

```text
id, name, finishedAt, durationSeconds, calories, setCount, exercises[]
```

Weight entry:

```text
recordedAt, weightKg
```

Health entry:

```text
recordedAt, heartRate, steps, sleepMinutes, bodyFatPercent, systolic, diastolic
```

## Migration rule

Documents with `schemaVersion < 2` came from the preview build containing sample defaults. They are reset to clean version-2 data on first load.

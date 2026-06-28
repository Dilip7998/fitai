package com.fitai.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Calendar

data class MealEntry(
    val id: Long,
    val name: String,
    val description: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int
)

data class WorkoutSetEntry(
    val id: Long,
    val exercise: String,
    val weightKg: Float,
    val reps: Int,
    val complete: Boolean
)

data class WorkoutLog(
    val id: Long,
    val name: String,
    val finishedAt: Long,
    val durationSeconds: Int,
    val calories: Int,
    val setCount: Int,
    val exercises: List<String>
)

data class WeightEntry(val recordedAt: Long, val weightKg: Float)
data class HealthEntry(
    val recordedAt: Long,
    val heartRate: Int,
    val steps: Int,
    val sleepMinutes: Int,
    val bodyFatPercent: Float,
    val systolic: Int,
    val diastolic: Int
)
data class FriendProfile(val uid: String, val name: String)
data class ChallengeEntry(val id: String, val fromUid: String, val toUid: String, val type: String, val createdAt: Long)

class AppStore(context: Context) {
    private val firebaseApp = FirebaseApp.getApps(context).firstOrNull()
    private var listener: ListenerRegistration? = null
    private var connectionsListener: ListenerRegistration? = null
    private var challengesListener: ListenerRegistration? = null

    var userId by mutableStateOf(""); private set
    var isLoading by mutableStateOf(false); private set
    var loadError by mutableStateOf(""); private set
    var waterMl by mutableIntStateOf(0); private set
    var calorieGoal by mutableIntStateOf(0); private set
    var activeWorkoutName by mutableStateOf(""); private set
    var workoutStartedAt by mutableStateOf(0L); private set
    var invitesSent by mutableIntStateOf(0); private set
    var friendMessage by mutableStateOf(""); private set
    var heartRate by mutableIntStateOf(0); private set
    var dailySteps by mutableIntStateOf(0); private set
    var sleepMinutes by mutableIntStateOf(0); private set
    var bodyFatPercent by mutableStateOf(0f); private set
    var bloodPressureSystolic by mutableIntStateOf(0); private set
    var bloodPressureDiastolic by mutableIntStateOf(0); private set

    val meals = mutableStateListOf<MealEntry>()
    val activeWorkoutSets = mutableStateListOf<WorkoutSetEntry>()
    val workoutHistory = mutableStateListOf<WorkoutLog>()
    val weightHistory = mutableStateListOf<WeightEntry>()
    val healthHistory = mutableStateListOf<HealthEntry>()
    val personalRecords = mutableStateMapOf<String, Float>()
    val friends = mutableStateListOf<FriendProfile>()
    val challenges = mutableStateListOf<ChallengeEntry>()

    val todayMeals get() = meals.filter { isToday(it.id) }
    val totalMealCalories get() = todayMeals.sumOf { it.calories }
    val totalProtein get() = todayMeals.sumOf { it.proteinGrams }
    val totalCarbs get() = todayMeals.sumOf { it.carbsGrams }
    val totalFat get() = todayMeals.sumOf { it.fatGrams }
    val caloriesBurned get() = workoutHistory.sumOf { it.calories }
    val completedSets get() = activeWorkoutSets.count { it.complete }
    val workoutActive get() = activeWorkoutName.isNotBlank() && workoutStartedAt > 0L
    val weightKg get() = weightHistory.maxByOrNull { it.recordedAt }?.weightKg
    val streakDays get() = calculateStreak(workoutHistory.map { it.finishedAt })

    fun bindUser(uid: String) {
        if (uid.isBlank() || (uid == userId && listener != null)) return
        listener?.remove()
        connectionsListener?.remove()
        challengesListener?.remove()
        resetState()
        userId = uid
        isLoading = true
        val app = firebaseApp
        if (app == null) {
            isLoading = false
            loadError = "Firebase is not configured."
            return
        }
        listener = FirebaseFirestore.getInstance(app)
            .collection("users").document(uid)
            .collection("fitness").document("summary")
            .addSnapshotListener { document, error ->
                isLoading = false
                if (error != null) {
                    loadError = error.localizedMessage ?: "Unable to load your data."
                    return@addSnapshotListener
                }
                loadError = ""
                if (document == null || !document.exists()) {
                    resetDataOnly()
                    return@addSnapshotListener
                }
                if ((document.getLong("schemaVersion") ?: 0L) < 2L) {
                    // Version 1 contained prototype sample values. Clear it once so existing test accounts are clean.
                    resetDataOnly()
                    syncCloud()
                    return@addSnapshotListener
                }
                waterMl = document.getLong("waterMl")?.toInt() ?: 0
                calorieGoal = document.getLong("calorieGoal")?.toInt() ?: 0
                activeWorkoutName = document.getString("activeWorkoutName").orEmpty()
                workoutStartedAt = document.getLong("workoutStartedAt") ?: 0L
                invitesSent = document.getLong("invitesSent")?.toInt() ?: 0
                heartRate = document.getLong("heartRate")?.toInt() ?: 0
                dailySteps = document.getLong("dailySteps")?.toInt() ?: 0
                sleepMinutes = document.getLong("sleepMinutes")?.toInt() ?: 0
                bodyFatPercent = document.getDouble("bodyFatPercent")?.toFloat() ?: 0f
                bloodPressureSystolic = document.getLong("bloodPressureSystolic")?.toInt() ?: 0
                bloodPressureDiastolic = document.getLong("bloodPressureDiastolic")?.toInt() ?: 0

                meals.replaceWith((document.get("meals") as? List<*>)?.mapNotNull { raw ->
                    val item = raw as? Map<*, *> ?: return@mapNotNull null
                    MealEntry(
                        id = item.long("id"), name = item.text("name"), description = item.text("description"),
                        calories = item.int("calories"), proteinGrams = item.int("proteinGrams"),
                        carbsGrams = item.int("carbsGrams"), fatGrams = item.int("fatGrams")
                    )
                }.orEmpty())
                activeWorkoutSets.replaceWith((document.get("activeWorkoutSets") as? List<*>)?.mapNotNull { raw ->
                    val item = raw as? Map<*, *> ?: return@mapNotNull null
                    WorkoutSetEntry(
                        id = item.long("id"), exercise = item.text("exercise"),
                        weightKg = item.float("weightKg"), reps = item.int("reps"),
                        complete = item["complete"] as? Boolean ?: false
                    )
                }.orEmpty())
                workoutHistory.replaceWith((document.get("workoutHistory") as? List<*>)?.mapNotNull { raw ->
                    val item = raw as? Map<*, *> ?: return@mapNotNull null
                    WorkoutLog(
                        id = item.long("id"), name = item.text("name"), finishedAt = item.long("finishedAt"),
                        durationSeconds = item.int("durationSeconds"), calories = item.int("calories"),
                        setCount = item.int("setCount"),
                        exercises = (item["exercises"] as? List<*>)?.filterIsInstance<String>().orEmpty()
                    )
                }.orEmpty().sortedByDescending { it.finishedAt })
                weightHistory.replaceWith((document.get("weightHistory") as? List<*>)?.mapNotNull { raw ->
                    val item = raw as? Map<*, *> ?: return@mapNotNull null
                    WeightEntry(item.long("recordedAt"), item.float("weightKg"))
                }.orEmpty().sortedBy { it.recordedAt })
                healthHistory.replaceWith((document.get("healthHistory") as? List<*>)?.mapNotNull { raw ->
                    val item = raw as? Map<*, *> ?: return@mapNotNull null
                    HealthEntry(
                        recordedAt = item.long("recordedAt"), heartRate = item.int("heartRate"),
                        steps = item.int("steps"), sleepMinutes = item.int("sleepMinutes"),
                        bodyFatPercent = item.float("bodyFatPercent"), systolic = item.int("systolic"),
                        diastolic = item.int("diastolic")
                    )
                }.orEmpty().sortedBy { it.recordedAt })
                personalRecords.clear()
                (document.get("personalRecords") as? Map<*, *>)?.forEach { (exercise, weight) ->
                    if (exercise is String && weight is Number) personalRecords[exercise] = weight.toFloat()
                }
            }
        listenForSocialData(uid)
    }

    fun clearUser() {
        listener?.remove()
        connectionsListener?.remove()
        challengesListener?.remove()
        listener = null
        connectionsListener = null
        challengesListener = null
        userId = ""
        isLoading = false
        loadError = ""
        resetState()
    }

    fun addWater(amount: Int = 250) {
        waterMl = (waterMl + amount).coerceIn(0, 5000)
        syncCloud()
    }

    fun updateCalorieGoal(goal: Int) {
        calorieGoal = goal.coerceIn(800, 6000)
        syncCloud()
    }

    fun addMeal(name: String, description: String, calories: Int, protein: Int, carbs: Int, fat: Int) {
        if (name.isBlank() || calories <= 0) return
        meals.add(
            MealEntry(
                System.currentTimeMillis(), name.trim(), description.trim(), calories.coerceAtMost(5000),
                protein.coerceIn(0, 500), carbs.coerceIn(0, 1000), fat.coerceIn(0, 500)
            )
        )
        syncCloud()
    }

    fun removeMeal(id: Long) {
        meals.removeAll { it.id == id }
        syncCloud()
    }

    fun startWorkout(name: String) {
        if (name.isBlank()) return
        activeWorkoutName = name.trim()
        workoutStartedAt = System.currentTimeMillis()
        activeWorkoutSets.clear()
        syncCloud()
    }

    fun addWorkoutSet(exercise: String, weightKg: Float, reps: Int) {
        if (!workoutActive || exercise.isBlank() || reps <= 0) return
        activeWorkoutSets.add(
            WorkoutSetEntry(System.currentTimeMillis(), exercise.trim(), weightKg.coerceIn(0f, 1000f), reps.coerceIn(1, 1000), false)
        )
        syncCloud()
    }

    fun toggleWorkoutSet(id: Long) {
        val index = activeWorkoutSets.indexOfFirst { it.id == id }
        if (index < 0) return
        val item = activeWorkoutSets[index]
        activeWorkoutSets[index] = item.copy(complete = !item.complete)
        syncCloud()
    }

    fun removeWorkoutSet(id: Long) {
        activeWorkoutSets.removeAll { it.id == id }
        syncCloud()
    }

    fun finishWorkout() {
        if (!workoutActive) return
        val now = System.currentTimeMillis()
        val duration = ((now - workoutStartedAt) / 1000L).toInt().coerceAtLeast(1)
        val completed = activeWorkoutSets.filter { it.complete }
        val calories = ((duration / 60f) * 6f).toInt().coerceAtLeast(1)
        workoutHistory.add(
            0,
            WorkoutLog(now, activeWorkoutName, now, duration, calories, completed.size, completed.map { it.exercise }.distinct())
        )
        completed.forEach { set ->
            if (set.weightKg > (personalRecords[set.exercise] ?: 0f)) personalRecords[set.exercise] = set.weightKg
        }
        activeWorkoutName = ""
        workoutStartedAt = 0L
        activeWorkoutSets.clear()
        syncCloud()
    }

    fun updateWeight(value: Float) {
        if (value !in 20f..400f) return
        weightHistory.add(WeightEntry(System.currentTimeMillis(), value))
        weightHistory.sortBy { it.recordedAt }
        syncCloud()
    }

    fun updateHealth(heartRate: Int, steps: Int, sleepMinutes: Int, bodyFat: Float, systolic: Int, diastolic: Int) {
        this.heartRate = heartRate.coerceIn(0, 250)
        dailySteps = steps.coerceIn(0, 200_000)
        this.sleepMinutes = sleepMinutes.coerceIn(0, 1_440)
        bodyFatPercent = bodyFat.coerceIn(0f, 80f)
        bloodPressureSystolic = systolic.coerceIn(0, 300)
        bloodPressureDiastolic = diastolic.coerceIn(0, 200)
        if (this.heartRate > 0 || dailySteps > 0 || this.sleepMinutes > 0 || bodyFatPercent > 0f || bloodPressureSystolic > 0 || bloodPressureDiastolic > 0) {
            healthHistory.add(
                HealthEntry(
                    System.currentTimeMillis(), this.heartRate, dailySteps, this.sleepMinutes,
                    bodyFatPercent, bloodPressureSystolic, bloodPressureDiastolic
                )
            )
        }
        syncCloud()
    }

    fun recordInvite() {
        invitesSent += 1
        syncCloud()
    }

    fun addFriend(inviteCode: String) {
        val app = firebaseApp ?: return
        val code = inviteCode.trim()
        if (code.isBlank() || code == userId) {
            friendMessage = if (code == userId) "You cannot add your own invite code." else "Enter an invite code."
            return
        }
        val db = FirebaseFirestore.getInstance(app)
        db.collection("publicProfiles").document(code).get().addOnSuccessListener { profile ->
            if (!profile.exists()) {
                friendMessage = "No FitAI user was found for that code."
                return@addOnSuccessListener
            }
            val connectionId = listOf(userId, code).sorted().joinToString("_")
            db.collection("connections").document(connectionId).set(
                mapOf("participants" to listOf(userId, code), "createdBy" to userId, "createdAt" to System.currentTimeMillis())
            ).addOnSuccessListener { friendMessage = "${profile.getString("name") ?: "Friend"} was added." }
                .addOnFailureListener { friendMessage = it.localizedMessage ?: "Unable to add friend." }
        }.addOnFailureListener { friendMessage = it.localizedMessage ?: "Unable to check invite code." }
    }

    fun sendChallenge(friendUid: String, type: String = "Workout streak") {
        val app = firebaseApp ?: return
        if (friendUid.isBlank() || userId.isBlank()) return
        FirebaseFirestore.getInstance(app).collection("challenges").add(
            mapOf(
                "participants" to listOf(userId, friendUid), "fromUid" to userId, "toUid" to friendUid,
                "type" to type, "status" to "active", "createdAt" to System.currentTimeMillis()
            )
        ).addOnSuccessListener { friendMessage = "Challenge sent." }
            .addOnFailureListener { friendMessage = it.localizedMessage ?: "Unable to send challenge." }
    }

    fun clearFriendMessage() { friendMessage = "" }

    private fun listenForSocialData(uid: String) {
        val app = firebaseApp ?: return
        val db = FirebaseFirestore.getInstance(app)
        connectionsListener = db.collection("connections").whereArrayContains("participants", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { friendMessage = error.localizedMessage ?: "Unable to load friends."; return@addSnapshotListener }
                val friendIds = snapshot?.documents.orEmpty().mapNotNull { document ->
                    (document.get("participants") as? List<*>)?.filterIsInstance<String>()?.firstOrNull { it != uid }
                }.distinct()
                friends.clear()
                friendIds.forEach { friendUid ->
                    db.collection("publicProfiles").document(friendUid).get().addOnSuccessListener { profile ->
                        val friend = FriendProfile(friendUid, profile.getString("name")?.takeIf { it.isNotBlank() } ?: "FitAI user")
                        if (friends.none { it.uid == friendUid }) friends.add(friend)
                    }
                }
            }
        challengesListener = db.collection("challenges").whereArrayContains("participants", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                challenges.replaceWith(snapshot?.documents.orEmpty().map { document ->
                    ChallengeEntry(
                        document.id, document.getString("fromUid").orEmpty(), document.getString("toUid").orEmpty(),
                        document.getString("type") ?: "Challenge", document.getLong("createdAt") ?: 0L
                    )
                }.sortedByDescending { it.createdAt })
            }
    }

    private fun syncCloud() {
        val app = firebaseApp ?: return
        val uid = userId.takeIf { it.isNotBlank() } ?: return
        FirebaseFirestore.getInstance(app).collection("users").document(uid)
            .collection("fitness").document("summary").set(
                mapOf(
                    "schemaVersion" to 2,
                    "waterMl" to waterMl,
                    "calorieGoal" to calorieGoal,
                    "activeWorkoutName" to activeWorkoutName,
                    "workoutStartedAt" to workoutStartedAt,
                    "invitesSent" to invitesSent,
                    "heartRate" to heartRate,
                    "dailySteps" to dailySteps,
                    "sleepMinutes" to sleepMinutes,
                    "bodyFatPercent" to bodyFatPercent,
                    "bloodPressureSystolic" to bloodPressureSystolic,
                    "bloodPressureDiastolic" to bloodPressureDiastolic,
                    "meals" to meals.map { meal ->
                        mapOf(
                            "id" to meal.id, "name" to meal.name, "description" to meal.description,
                            "calories" to meal.calories, "proteinGrams" to meal.proteinGrams,
                            "carbsGrams" to meal.carbsGrams, "fatGrams" to meal.fatGrams
                        )
                    },
                    "activeWorkoutSets" to activeWorkoutSets.map { set ->
                        mapOf(
                            "id" to set.id, "exercise" to set.exercise, "weightKg" to set.weightKg,
                            "reps" to set.reps, "complete" to set.complete
                        )
                    },
                    "workoutHistory" to workoutHistory.take(100).map { log ->
                        mapOf(
                            "id" to log.id, "name" to log.name, "finishedAt" to log.finishedAt,
                            "durationSeconds" to log.durationSeconds, "calories" to log.calories,
                            "setCount" to log.setCount, "exercises" to log.exercises
                        )
                    },
                    "weightHistory" to weightHistory.takeLast(365).map { entry ->
                        mapOf("recordedAt" to entry.recordedAt, "weightKg" to entry.weightKg)
                    },
                    "healthHistory" to healthHistory.takeLast(365).map { entry ->
                        mapOf(
                            "recordedAt" to entry.recordedAt, "heartRate" to entry.heartRate,
                            "steps" to entry.steps, "sleepMinutes" to entry.sleepMinutes,
                            "bodyFatPercent" to entry.bodyFatPercent, "systolic" to entry.systolic,
                            "diastolic" to entry.diastolic
                        )
                    },
                    "personalRecords" to personalRecords.toMap(),
                    "updatedAt" to System.currentTimeMillis()
                )
            ).addOnFailureListener { loadError = it.localizedMessage ?: "Unable to save your data." }
    }

    private fun resetState() {
        loadError = ""
        resetDataOnly()
        friends.clear()
        challenges.clear()
        friendMessage = ""
    }

    private fun resetDataOnly() {
        waterMl = 0
        calorieGoal = 0
        activeWorkoutName = ""
        workoutStartedAt = 0L
        invitesSent = 0
        heartRate = 0
        dailySteps = 0
        sleepMinutes = 0
        bodyFatPercent = 0f
        bloodPressureSystolic = 0
        bloodPressureDiastolic = 0
        meals.clear()
        activeWorkoutSets.clear()
        workoutHistory.clear()
        weightHistory.clear()
        healthHistory.clear()
        personalRecords.clear()
    }
}

private fun <T> MutableList<T>.replaceWith(values: List<T>) {
    clear()
    addAll(values)
}

private fun Map<*, *>.long(key: String) = (this[key] as? Number)?.toLong() ?: 0L
private fun Map<*, *>.int(key: String) = (this[key] as? Number)?.toInt() ?: 0
private fun Map<*, *>.float(key: String) = (this[key] as? Number)?.toFloat() ?: 0f
private fun Map<*, *>.text(key: String) = this[key] as? String ?: ""

private fun calculateStreak(timestamps: List<Long>): Int {
    if (timestamps.isEmpty()) return 0
    val workoutDays = timestamps.map { timestamp ->
        Calendar.getInstance().apply { timeInMillis = timestamp }.run {
            Triple(get(Calendar.YEAR), get(Calendar.DAY_OF_YEAR), timeInMillis)
        }
    }.distinctBy { it.first to it.second }.sortedByDescending { it.third }
    val cursor = Calendar.getInstance()
    val latest = workoutDays.first()
    val todayKey = cursor.get(Calendar.YEAR) to cursor.get(Calendar.DAY_OF_YEAR)
    cursor.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = cursor.get(Calendar.YEAR) to cursor.get(Calendar.DAY_OF_YEAR)
    if ((latest.first to latest.second) != todayKey && (latest.first to latest.second) != yesterdayKey) return 0
    var streak = 0
    cursor.timeInMillis = latest.third
    workoutDays.forEach { day ->
        val expected = cursor.get(Calendar.YEAR) to cursor.get(Calendar.DAY_OF_YEAR)
        if ((day.first to day.second) == expected) {
            streak++
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
    }
    return streak
}

private fun isToday(timestamp: Long): Boolean {
    val now = Calendar.getInstance()
    val value = Calendar.getInstance().apply { timeInMillis = timestamp }
    return now.get(Calendar.YEAR) == value.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == value.get(Calendar.DAY_OF_YEAR)
}

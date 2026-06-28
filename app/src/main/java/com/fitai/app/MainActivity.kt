package com.fitai.app

import android.os.Bundle
import android.app.Activity
import android.os.Build
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF1769FF)
private val Green = Color(0xFF00D68F)
private val Orange = Color(0xFFFFA000)
private val Purple = Color(0xFF9C4DFF)
private val Pink = Color(0xFFFF4778)

private data class FitPalette(
    val appBg: Color, val surface: Color, val surface2: Color, val line: Color,
    val blueSoft: Color, val textPrimary: Color, val textSecondary: Color
)

private val DarkPalette = FitPalette(
    Color(0xFF09090B), Color(0xFF17171A), Color(0xFF202024), Color(0xFF2A2A30),
    Color(0xFF183469), Color(0xFFF5F5F7), Color(0xFF92929B)
)
private val LightPalette = FitPalette(
    Color(0xFFF4F6FA), Color(0xFFFFFFFF), Color(0xFFE9EDF5), Color(0xFFD8DEE9),
    Color(0xFFDCE8FF), Color(0xFF141821), Color(0xFF667085)
)
private val LocalFitPalette = staticCompositionLocalOf { DarkPalette }
private val AppBg: Color @Composable get() = LocalFitPalette.current.appBg
private val Surface: Color @Composable get() = LocalFitPalette.current.surface
private val Surface2: Color @Composable get() = LocalFitPalette.current.surface2
private val Line: Color @Composable get() = LocalFitPalette.current.line
private val BlueSoft: Color @Composable get() = LocalFitPalette.current.blueSoft
private val TextPrimary: Color @Composable get() = LocalFitPalette.current.textPrimary
private val TextSecondary: Color @Composable get() = LocalFitPalette.current.textSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FitAIRoot() }
    }
}

@Composable
private fun FitAIRoot() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("fitai_ui", Context.MODE_PRIVATE) }
    var darkMode by remember { mutableStateOf(preferences.getBoolean("dark_mode", true)) }
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        val background = if (darkMode) DarkPalette.appBg else LightPalette.appBg
        window.statusBarColor = background.toArgb()
        window.navigationBarColor = background.toArgb()
        var flags = if (darkMode) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (!darkMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = flags
    }
    FitAITheme(darkMode) {
        FitAIApp(darkMode) { enabled ->
            darkMode = enabled
            preferences.edit().putBoolean("dark_mode", enabled).apply()
        }
    }
}

@Composable
private fun FitAITheme(darkMode: Boolean, content: @Composable () -> Unit) {
    val palette = if (darkMode) DarkPalette else LightPalette
    CompositionLocalProvider(LocalFitPalette provides palette) {
        MaterialTheme(
        colorScheme = if (darkMode) darkColorScheme(
            primary = Blue,
            background = palette.appBg,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        ) else lightColorScheme(
            primary = Blue,
            background = palette.appBg,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        ),
        typography = Typography(
            headlineSmall = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            titleMedium = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            bodyMedium = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp)
        ),
        content = content)
    }
}

private enum class Screen(val label: String, val glyph: String) {
    Dashboard("Dashboard", "⌂"), Workouts("Workouts", "⚯"), Nutrition("Nutrition", "♡"),
    Progress("Progress", "◇"), More("More", "☰"), Coach("Coach", "✦"), Friends("Friends", "♙"), Profile("Profile", "●")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FitAIApp(darkMode: Boolean, onDarkModeChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { AuthManager(context) }
    val store = remember { AppStore(context) }
    var signedIn by remember { mutableStateOf(auth.isSignedIn) }
    var authMessage by remember { mutableStateOf("") }
    var authLoading by remember { mutableStateOf(false) }
    val mainScreens = remember { listOf(Screen.Dashboard, Screen.Workouts, Screen.Nutrition, Screen.Progress, Screen.Profile) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { mainScreens.size })
    var overlayScreen by remember { mutableStateOf<Screen?>(null) }
    val guidePreferences = remember { context.getSharedPreferences("fitai_guides", Context.MODE_PRIVATE) }
    var showGuide by remember { mutableStateOf(false) }
    var guidePage by remember { mutableIntStateOf(0) }

    LaunchedEffect(signedIn) {
        if (signedIn) store.bindUser(auth.userId) else store.clearUser()
    }

    LaunchedEffect(store.userId, store.isLoading) {
        val uid = store.userId
        if (uid.isNotBlank() && !store.isLoading && store.workoutHistory.isEmpty() && store.meals.isEmpty() && !guidePreferences.getBoolean("guide_$uid", false)) {
            guidePage = 0
            showGuide = true
        }
    }

    fun closeGuide() {
        showGuide = false
        store.userId.takeIf { it.isNotBlank() }?.let { guidePreferences.edit().putBoolean("guide_$it", true).apply() }
    }

    fun navigateMain(destination: Screen) {
        val page = mainScreens.indexOf(destination)
        if (page >= 0) {
            overlayScreen = null
            scope.launch { pagerState.animateScrollToPage(page) }
        }
    }

    Surface(color = AppBg, modifier = Modifier.fillMaxSize()) {
        if (!signedIn) {
            WelcomeScreen(
                configured = auth.isConfigured,
                loading = authLoading,
                message = authMessage,
                onGoogle = {
                    scope.launch {
                        authLoading = true
                        val result = auth.signInWithGoogle()
                        authLoading = false
                        authMessage = result.message
                        signedIn = result.success
                    }
                },
                onEmail = { name, email, password, create ->
                    scope.launch {
                        authLoading = true
                        val result = if (create) auth.createAccount(name, email, password) else auth.signInWithEmail(email, password)
                        authLoading = false
                        authMessage = result.message
                        signedIn = result.success
                    }
                }
            )
        } else {
            Scaffold(
                containerColor = AppBg,
                bottomBar = {
                    BottomNavigation(selected = overlayScreen ?: mainScreens[pagerState.currentPage]) { chosen ->
                        navigateMain(if (chosen == Screen.More) Screen.Profile else chosen)
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when {
                        store.isLoading -> LoadingScreen()
                        store.loadError.isNotBlank() -> DataErrorScreen(store.loadError) { store.clearUser(); store.bindUser(auth.userId) }
                        overlayScreen == Screen.Coach -> CoachScreen(store, auth.displayName, openWorkout = { navigateMain(Screen.Workouts) })
                        overlayScreen == Screen.Friends -> FriendsScreen(store, auth.displayName) {
                            auth.signOut(); signedIn = false; overlayScreen = null
                        }
                        else -> HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                            when (mainScreens[page]) {
                                Screen.Dashboard -> DashboardScreen(
                                    store = store,
                                    displayName = auth.displayName,
                                    openWorkout = { navigateMain(Screen.Workouts) },
                                    openCoach = { overlayScreen = Screen.Coach },
                                    openProfile = { navigateMain(Screen.Profile) }
                                )
                                Screen.Workouts -> WorkoutScreen(store)
                                Screen.Nutrition -> NutritionScreen(store, openCoach = { overlayScreen = Screen.Coach })
                                Screen.Progress -> ProgressScreen(store)
                                Screen.Profile -> ProfileScreen(
                                    displayName = auth.displayName,
                                    email = auth.email,
                                    userId = auth.userId,
                                    darkMode = darkMode,
                                    onDarkModeChange = onDarkModeChange,
                                    onFriends = { overlayScreen = Screen.Friends },
                                    onGuide = { guidePage = 0; showGuide = true },
                                    onSignOut = { auth.signOut(); signedIn = false; overlayScreen = null }
                                )
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
    if (signedIn && showGuide) {
        FirstRunGuideDialog(
            page = guidePage,
            onPageChange = { guidePage = it.coerceIn(0, 2) },
            onDismiss = { closeGuide() },
            onOpenWorkout = { closeGuide(); navigateMain(Screen.Workouts) },
            onOpenNutrition = { closeGuide(); navigateMain(Screen.Nutrition) }
        )
    }
}

@Composable
private fun WelcomeScreen(
    configured: Boolean,
    loading: Boolean,
    message: String,
    onGoogle: () -> Unit,
    onEmail: (String, String, String, Boolean) -> Unit
) {
    var creating by remember { mutableStateOf(true) }
    var showEmail by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Blue.copy(.20f), AppBg, AppBg))).padding(horizontal = 26.dp),
        contentPadding = PaddingValues(top = 46.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF3A8BFF), Color(0xFF0753EA)))).border(1.dp, Color.White.copy(.18f), RoundedCornerShape(26.dp)), contentAlignment = Alignment.Center) {
                Text("⚯", fontSize = 42.sp, color = Color.White)
            }
            Spacer(Modifier.height(18.dp)); Text("Stronger every day.", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Your training, nutrition and recovery—guided by AI.", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("⚡ Smart plans", "◉ Track progress", "✦ AI coaching").forEach { feature ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Surface).padding(vertical = 13.dp), contentAlignment = Alignment.Center) { Text(feature, fontSize = 10.sp, color = TextPrimary) }
                }
            }
            Spacer(Modifier.height(26.dp))
            Button(onClick = onGoogle, enabled = !loading, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF16171A))) {
                Text("G", color = Blue, fontWeight = FontWeight.Bold, fontSize = 18.sp); Spacer(Modifier.width(12.dp)); Text(if (loading) "Connecting…" else "Continue with Google", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { showEmail = !showEmail }, enabled = !loading, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp), border = ButtonDefaults.outlinedButtonBorder) {
                Text(if (showEmail) "Hide email form" else "Continue with email", color = TextPrimary)
            }
            if (showEmail) {
                Spacer(Modifier.height(14.dp))
                AppCard {
                    Row(Modifier.fillMaxWidth()) {
                        listOf(true to "Create account", false to "Log in").forEach { (mode, label) -> Text(label, color = if (creating == mode) Blue else TextSecondary, modifier = Modifier.weight(1f).clickable { creating = mode }.padding(8.dp), fontWeight = FontWeight.SemiBold) }
                    }
                    if (creating) AuthField(name, { name = it }, "Name", KeyboardType.Text)
                    AuthField(email, { email = it }, "Email", KeyboardType.Email)
                    AuthField(password, { password = it }, "Password (6+ characters)", KeyboardType.Password, true)
                    Spacer(Modifier.height(10.dp)); PrimaryButton(if (creating) "Create my account" else "Log in") { onEmail(name, email, password, creating) }
                }
            }
            if (message.isNotBlank()) { Spacer(Modifier.height(12.dp)); Text(message, color = if (message == "Success") Green else Orange, fontSize = 12.sp) }
            if (!configured) {
                Spacer(Modifier.height(10.dp))
                Text("Firebase configuration is required before sign-in.", color = Orange, fontSize = 11.sp)
            }
            Spacer(Modifier.height(20.dp)); Text("By continuing, you agree to our Terms and Privacy Policy.", color = TextSecondary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AuthField(value: String, onChange: (String) -> Unit, label: String, type: KeyboardType, password: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None, keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Blue, unfocusedBorderColor = Line))
}

@Composable
private fun LoadingScreen() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Blue)
        Spacer(Modifier.height(12.dp)); Text("Loading your records…", color = TextSecondary)
    }
}

@Composable
private fun DataErrorScreen(message: String, retry: () -> Unit) = Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    AppCard {
        Text("Could not load your records", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp)); Text(message, color = TextSecondary)
        Spacer(Modifier.height(16.dp)); PrimaryButton("Try again", retry)
    }
}

@Composable
private fun DashboardScreen(store: AppStore, displayName: String, openWorkout: () -> Unit, openCoach: () -> Unit, openProfile: () -> Unit) {
    val firstName = displayName.trim().substringBefore(' ').ifBlank { "Athlete" }
    val score = calculateFitnessScore(store)
    var showScoreDetails by remember { mutableStateOf(false) }
    val workoutProgress = if (store.activeWorkoutSets.isEmpty()) 0f else store.completedSets.toFloat() / store.activeWorkoutSets.size
    val recentWeights = store.weightHistory.takeLast(7)
    val currentWeight = recentWeights.lastOrNull()?.weightKg
    val previousWeight = recentWeights.dropLast(1).lastOrNull()?.weightKg
    val weightChange = if (currentWeight != null && previousWeight != null) currentWeight - previousWeight else null
    val averageWeight = recentWeights.takeIf { it.isNotEmpty() }?.map { it.weightKg }?.average()?.toFloat()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${currentGreeting()}, $firstName 💪", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(currentDate(), color = TextSecondary, fontSize = 12.sp)
                }
                Avatar(initials(displayName), Modifier.clickable(onClick = openProfile))
            }
        }
        item {
            Pill(
                if (store.streakDays > 0) "🔥  ${store.streakDays}-Day Streak" else "Start your first workout streak",
                if (store.streakDays > 0) Orange else TextSecondary,
                if (store.streakDays > 0) Color(0xFF3A2309) else Surface2
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("🔥", "${store.caloriesBurned}", "kcal burned", Blue, Modifier.weight(1f))
                Box(Modifier.weight(1f).clickable { store.addWater() }) { MetricCard("💧", "${"%.1f".format(store.waterMl / 1000f)}L", "Tap +250 ml", Green, Modifier.fillMaxWidth()) }
                Box(Modifier.weight(1f).clickable(onClick = openWorkout)) { MetricCard("⚯", "${store.workoutHistory.size}", "Tap for exercises", Purple, Modifier.fillMaxWidth()) }
            }
        }
        item {
            AppCard {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(if (store.workoutActive) "Active Workout" else "Today's Workout", fontWeight = FontWeight.SemiBold)
                        Text(if (store.workoutActive) store.activeWorkoutName else "No workout started yet", color = TextSecondary, fontSize = 12.sp)
                    }
                    if (store.workoutActive) Pill("${(workoutProgress * 100).toInt()}%", Blue, BlueSoft)
                }
                if (store.workoutActive) {
                    Spacer(Modifier.height(16.dp)); ProgressBar(workoutProgress)
                    Text("${store.completedSets} of ${store.activeWorkoutSets.size} sets completed", color = TextSecondary, fontSize = 11.sp)
                }
                Spacer(Modifier.height(14.dp)); PrimaryButton(if (store.workoutActive) "▷  Continue Workout" else "＋  Start Workout", openWorkout)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppCard(Modifier.weight(1f).clickable { showScoreDetails = true }) {
                    Row { Text("Fitness Score", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text("ⓘ", color = Blue) }
                    Spacer(Modifier.height(8.dp)); ScoreRing(score.total)
                    Text(if (score.total == 0) "Tap to see how it grows" else "Tap for calculation", color = if (score.total == 0) TextSecondary else Green, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                AppCard(Modifier.weight(1f)) {
                    Text("Weight Progress", color = TextSecondary, fontSize = 12.sp)
                    Text(currentWeight?.let { "${formatWeight(it)} kg" } ?: "Not logged", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp)); Divider(color = Blue, thickness = 2.dp)
                    Spacer(Modifier.height(12.dp)); Text(
                        weightChange?.let { "${if (it > 0) "↑ +" else if (it < 0) "↓ " else "→ "}${formatWeight(it)} kg since last" } ?: "Add weight in Progress",
                        color = when { weightChange == null -> TextSecondary; weightChange < 0 -> Green; weightChange > 0 -> Orange; else -> Blue }, fontSize = 10.sp
                    )
                    if (averageWeight != null) Text("Recent average ${formatWeight(averageWeight)} kg", color = TextSecondary, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item {
            AppCard(Modifier.clickable(onClick = openCoach)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon("✦", Blue); Spacer(Modifier.width(12.dp))
                    Column { Text("AI Coach Tip", fontWeight = FontWeight.SemiBold); Text("Based on your records", color = TextSecondary, fontSize = 11.sp) }
                }
                Spacer(Modifier.height(12.dp)); Text(
                    when {
                        store.workoutActive -> "You have an active workout. Complete each set after you finish it."
                        store.workoutHistory.isEmpty() -> "Log your first workout to start receiving personalized guidance."
                        else -> "You have completed ${store.workoutHistory.size} workouts. Keep the next session consistent and controlled."
                    }, color = TextSecondary, fontSize = 13.sp
                )
            }
        }
    }
    if (showScoreDetails) FitnessScoreDialog(score) { showScoreDetails = false }
}

private data class FitnessScoreBreakdown(
    val workoutPoints: Int,
    val streakPoints: Int,
    val nutritionPoints: Int,
    val trackingPoints: Int
) { val total get() = workoutPoints + streakPoints + nutritionPoints + trackingPoints }

private fun calculateFitnessScore(store: AppStore): FitnessScoreBreakdown {
    val now = System.currentTimeMillis()
    val recentWorkouts = store.workoutHistory.count { it.finishedAt >= now - 28L * 86_400_000L }
    val recentMealDays = store.meals.filter { it.id >= now - 7L * 86_400_000L }.map { dayKey(it.id) }.distinct().size
    val healthTracked = store.heartRate > 0 || store.dailySteps > 0 || store.sleepMinutes > 0 || store.bodyFatPercent > 0
    return FitnessScoreBreakdown(
        workoutPoints = (recentWorkouts * 6).coerceAtMost(45),
        streakPoints = (store.streakDays * 4).coerceAtMost(20),
        nutritionPoints = (recentMealDays * 3).coerceAtMost(20),
        trackingPoints = (if (store.weightHistory.isNotEmpty()) 8 else 0) + (if (healthTracked) 7 else 0)
    )
}

@Composable
private fun FitnessScoreDialog(score: FitnessScoreBreakdown, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fitness Score: ${score.total}/100", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("The score uses only your records and is recalculated automatically.", color = TextSecondary, fontSize = 12.sp)
                ScoreDetailRow("Workouts in last 28 days", score.workoutPoints, 45)
                ScoreDetailRow("Current workout streak", score.streakPoints, 20)
                ScoreDetailRow("Meal logging in last 7 days", score.nutritionPoints, 20)
                ScoreDetailRow("Weight and health tracking", score.trackingPoints, 15)
                Text("Targets: 8 workouts, a 5-day streak, meals on 7 days, plus weight and health records.", color = TextSecondary, fontSize = 10.sp)
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } },
        containerColor = Surface
    )
}

@Composable private fun ScoreDetailRow(label: String, value: Int, maximum: Int) { Column { Row { Text(label, modifier = Modifier.weight(1f), fontSize = 12.sp); Text("$value/$maximum", color = Blue, fontWeight = FontWeight.SemiBold) }; Spacer(Modifier.height(5.dp)); ProgressBar(value.toFloat() / maximum) } }

@Composable
private fun WorkoutScreen(store: AppStore) {
    var workoutName by remember { mutableStateOf("") }
    var exercise by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf("") }
    var elapsed by remember(store.workoutStartedAt) { mutableIntStateOf(if (store.workoutActive) ((System.currentTimeMillis() - store.workoutStartedAt) / 1000L).toInt().coerceAtLeast(0) else 0) }
    var paused by remember { mutableStateOf(false) }
    var todayExpanded by remember { mutableStateOf(true) }
    var showHistory by remember { mutableStateOf(false) }
    val todayExercises = (
        store.activeWorkoutSets.filter { it.complete }.map { it.exercise } +
            store.workoutHistory.filter { isTodayTimestamp(it.finishedAt) }.flatMap { it.exercises }
        ).distinct()
    LaunchedEffect(paused, store.workoutActive) { while (!paused && store.workoutActive) { delay(1000); elapsed++ } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon("⚯", Surface2); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (store.workoutActive) store.activeWorkoutName else "Workout Tracker", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(if (store.workoutActive) "${store.activeWorkoutSets.size} sets added" else "Create and log your own workout", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
        item {
            AppCard(Modifier.clickable { todayExpanded = !todayExpanded }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Today's exercises", fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Text("Tap to ${if (todayExpanded) "hide" else "view"} completed exercises", color = TextSecondary, fontSize = 10.sp) }
                    Pill("${todayExercises.size} done", if (todayExercises.isEmpty()) TextSecondary else Green, Surface2)
                }
                if (todayExpanded) {
                    Spacer(Modifier.height(12.dp))
                    if (todayExercises.isEmpty()) Text("No exercises completed today. Check a set when you finish it.", color = TextSecondary, fontSize = 12.sp)
                    else todayExercises.forEach { name -> Text("✓  $name", color = Green, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
                }
            }
        }
        if (!store.workoutActive) {
            item {
                AppCard {
                    Text("Start a workout", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Example: name the session 'Leg Day', start it, then add exercises such as Squat with weight and reps.", color = TextSecondary, fontSize = 12.sp)
                    OutlinedTextField(workoutName, { workoutName = it }, label = { Text("Workout name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
                    PrimaryButton("Start workout") { store.startWorkout(workoutName) }
                }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("◉ ${formatDuration(elapsed)}", color = Blue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(if (paused) "▷ Resume" else "Ⅱ Pause", color = Blue, modifier = Modifier.clickable { paused = !paused })
                }
                Spacer(Modifier.height(12.dp)); Text("${store.completedSets} of ${store.activeWorkoutSets.size} sets complete", color = TextSecondary)
                Spacer(Modifier.height(8.dp)); ProgressBar(if (store.activeWorkoutSets.isEmpty()) 0f else store.completedSets.toFloat() / store.activeWorkoutSets.size)
            }
            item {
                AppCard {
                    Text("Add a set", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(exercise, { exercise = it }, label = { Text("Exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(weight, { weight = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Weight kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(reps, { reps = it.filter(Char::isDigit) }, label = { Text("Reps") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp)); PrimaryButton("Add set") {
                        store.addWorkoutSet(exercise, weight.toFloatOrNull() ?: 0f, reps.toIntOrNull() ?: 0)
                        if (exercise.isNotBlank() && (reps.toIntOrNull() ?: 0) > 0) { weight = ""; reps = "" }
                    }
                }
            }
            if (store.activeWorkoutSets.isEmpty()) {
                item { EmptyState("No sets added", "Add an exercise, weight and repetitions above.") }
            } else {
                items(store.activeWorkoutSets, key = { it.id }) { set ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (set.complete) "●" else "○", color = if (set.complete) Green else Blue, fontSize = 22.sp, modifier = Modifier.clickable { store.toggleWorkoutSet(set.id) })
                            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) {
                                Text(set.exercise, fontWeight = FontWeight.SemiBold)
                                Text("${formatWeight(set.weightKg)} kg × ${set.reps} reps", color = TextSecondary, fontSize = 12.sp)
                            }
                            Text("Remove", color = Pink, fontSize = 11.sp, modifier = Modifier.clickable { store.removeWorkoutSet(set.id) })
                        }
                    }
                }
            }
            item {
                PrimaryButton("Finish workout") { store.finishWorkout() }
                Text("Only checked sets count toward records.", color = TextSecondary, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
        item {
            AppCard(Modifier.clickable { showHistory = !showHistory }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Workout history", fontWeight = FontWeight.SemiBold); Text("Completed sessions and exercises", color = TextSecondary, fontSize = 10.sp) }
                    Text(if (showHistory) "Hide" else "View all", color = Blue, fontSize = 11.sp)
                }
            }
        }
        if (showHistory) {
            if (store.workoutHistory.isEmpty()) {
                item { EmptyState("No workout history", "Your first finished workout will appear here.") }
            } else {
                items(store.workoutHistory, key = { it.id }) { log ->
                    AppCard {
                        Row { Text(log.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text(formatDateTime(log.finishedAt), color = TextSecondary, fontSize = 10.sp) }
                        Spacer(Modifier.height(8.dp)); Text("${log.setCount} sets • ${formatDuration(log.durationSeconds)} • ${log.calories} kcal", color = TextSecondary, fontSize = 12.sp)
                        if (log.exercises.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(log.exercises.joinToString("  •  "), color = Green, fontSize = 11.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachScreen(store: AppStore, displayName: String, openWorkout: () -> Unit) {
    var input by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<Pair<String, Boolean>>() }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val aiCoach = remember { FitnessAiCoach() }
    var sending by remember { mutableStateOf(false) }
    val firstName = displayName.substringBefore(' ').ifBlank { "Athlete" }
    val submitMessage = {
        val question = input.trim()
        if (question.isNotBlank() && !sending) {
            messages += question to true
            input = ""
            focus.clearFocus()
            sending = true
            scope.launch {
                messages += aiCoach.answer(question, buildFitnessAiContext(store)) to false
                sending = false
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIcon("✦", Color(0xFF0E2046)); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text("FitAI Coach", fontSize = 18.sp, fontWeight = FontWeight.Bold); Text("● Online", color = Green, fontSize = 11.sp) }
            Text("□", color = TextSecondary)
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                CoachBubble(
                    when {
                        store.workoutActive -> "Hi $firstName. Your ${store.activeWorkoutName} session is active with ${store.completedSets} completed sets. Ask me about pacing, form, or recovery."
                        store.workoutHistory.isEmpty() -> "Hi $firstName. Your account is ready. Log a workout or meal, then I can respond using those records."
                        else -> "Hi $firstName. I can see ${store.workoutHistory.size} completed workouts and ${store.meals.size} meals in your records. What would you like to improve?"
                    }, false
                )
            }
            items(messages) { message -> CoachBubble(message.first, message.second) }
            if (sending) item { CoachBubble("Reviewing your fitness records…", false) }
            item { TextButton(onClick = openWorkout) { Text(if (store.workoutActive) "Open active workout" else "Start a workout", color = Blue) } }
        }
        OutlinedTextField(
            value = input, onValueChange = { input = it }, singleLine = true, enabled = !sending,
            placeholder = { Text("Ask about your fitness records...", color = TextSecondary) },
            trailingIcon = { Text(if (sending) "…" else "➤", color = Blue, modifier = Modifier.clickable(enabled = !sending, onClick = submitMessage)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submitMessage() }),
            shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Blue, unfocusedBorderColor = Line)
        )
    }
}

@Composable
private fun NutritionScreen(store: AppStore, openCoach: () -> Unit) {
    var healthSection by remember { mutableStateOf(false) }
    var showMealForm by remember { mutableStateOf(false) }
    var showGoalForm by remember { mutableStateOf(store.calorieGoal == 0) }
    var mealName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var calories by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }
    var showHealthForm by remember { mutableStateOf(false) }
    var heartRate by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var sleepHours by remember { mutableStateOf("") }
    var bodyFat by remember { mutableStateOf("") }
    var systolic by remember { mutableStateOf("") }
    var diastolic by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenHeader(if (healthSection) "Health" else "Nutrition", currentDate(), if (healthSection) "♡" else "♟") }
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface2).padding(4.dp)) {
                CombinedSectionButton("Nutrition", !healthSection, Modifier.weight(1f)) { healthSection = false }
                CombinedSectionButton("Health", healthSection, Modifier.weight(1f)) { healthSection = true }
            }
        }
        if (!healthSection) {
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    CompactCalorieRing(store.totalMealCalories, store.calorieGoal, Modifier.size(104.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Daily Calories", fontWeight = FontWeight.SemiBold)
                        Text(if (store.calorieGoal > 0) "${(store.calorieGoal - store.totalMealCalories).coerceAtLeast(0)} kcal remaining" else "Set your daily goal", color = TextSecondary, fontSize = 10.sp)
                        Spacer(Modifier.height(12.dp)); MacroProgress("Protein", store.totalProtein, 180, Blue)
                        MacroProgress("Carbs", store.totalCarbs, 250, Purple)
                        MacroProgress("Fat", store.totalFat, 70, Green)
                    }
                }
                Spacer(Modifier.height(12.dp)); TextButton(onClick = { showGoalForm = !showGoalForm }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(if (store.calorieGoal == 0) "Set daily calorie goal" else "Change ${store.calorieGoal} kcal goal", color = Blue) }
                if (showGoalForm) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(goal, { goal = it.filter(Char::isDigit) }, label = { Text("Daily kcal") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        Button(onClick = { goal.toIntOrNull()?.let(store::updateCalorieGoal); if ((goal.toIntOrNull() ?: 0) in 800..6000) showGoalForm = false }) { Text("Save") }
                    }
                }
            }
        }
        item {
            AppCard(Modifier.clickable(onClick = openCoach)) {
                Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon("✦", BlueSoft); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("AI Meal Suggestions", fontWeight = FontWeight.SemiBold); Text("Based only on your logged fitness nutrition", color = TextSecondary, fontSize = 10.sp) }; Text("Ask AI", color = Blue, fontSize = 11.sp) }
                Spacer(Modifier.height(10.dp)); Text(
                    when {
                        store.todayMeals.isEmpty() -> "Log a meal first, then ask for suggestions based on your remaining calories and macros."
                        store.calorieGoal == 0 -> "Set a calorie goal so suggestions can consider your remaining daily intake."
                        else -> "${(store.calorieGoal - store.totalMealCalories).coerceAtLeast(0)} kcal remain today. Ask the coach for a workout-focused meal idea."
                    }, color = TextSecondary, fontSize = 12.sp
                )
            }
        }
        item { SectionTitle("Today's Meals", "${store.totalMealCalories} kcal logged") }
        if (store.todayMeals.isEmpty()) {
            item { EmptyState("No meals logged today", "Add your first meal. Nothing is pre-filled for new accounts.") }
        } else {
            items(store.todayMeals, key = { it.id }) { meal ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon("🍴", Surface2); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) { Text(meal.name, fontWeight = FontWeight.SemiBold); Text(meal.description.ifBlank { "No description" }, color = TextSecondary, fontSize = 10.sp) }
                        Text("${meal.calories} kcal", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp)); Row { Text("P ${meal.proteinGrams}g  •  C ${meal.carbsGrams}g  •  F ${meal.fatGrams}g", color = TextSecondary, fontSize = 10.sp, modifier = Modifier.weight(1f)); Text("Remove", color = Pink, fontSize = 10.sp, modifier = Modifier.clickable { store.removeMeal(meal.id) }) }
                }
            }
        }
        item {
            PrimaryButton(if (showMealForm) "Close meal form" else "＋  Log Meal") { showMealForm = !showMealForm }
        }
        if (showMealForm) {
            item {
                AppCard {
                    Text("Meal details", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    OutlinedTextField(mealName, { mealName = it }, label = { Text("Meal name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    OutlinedTextField(description, { description = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(calories, { calories = it.filter(Char::isDigit) }, label = { Text("Calories") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Protein" to protein, "Carbs" to carbs, "Fat" to fat).forEach { (label, value) ->
                            OutlinedTextField(value, { newValue ->
                                val clean = newValue.filter(Char::isDigit)
                                when (label) { "Protein" -> protein = clean; "Carbs" -> carbs = clean; else -> fat = clean }
                            }, label = { Text("$label g") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(10.dp)); PrimaryButton("Save meal") {
                        store.addMeal(mealName, description, calories.toIntOrNull() ?: 0, protein.toIntOrNull() ?: 0, carbs.toIntOrNull() ?: 0, fat.toIntOrNull() ?: 0)
                        if (mealName.isNotBlank() && (calories.toIntOrNull() ?: 0) > 0) {
                            mealName = ""; description = ""; calories = ""; protein = ""; carbs = ""; fat = ""; showMealForm = false
                        }
                    }
                }
            }
        }
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon("✦", Color(0xFF42206E)); Spacer(Modifier.width(10.dp)); Text("Nutrition insight", fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(8.dp)); Text(
                    when {
                        store.todayMeals.isEmpty() -> "Log meals to receive guidance based on your actual intake."
                        store.calorieGoal == 0 -> "Set a daily calorie goal to compare it with your logged intake."
                        store.totalMealCalories < store.calorieGoal -> "You have ${store.calorieGoal - store.totalMealCalories} kcal remaining against today's goal."
                        else -> "You are ${store.totalMealCalories - store.calorieGoal} kcal above today's goal."
                    }, color = TextSecondary, fontSize = 12.sp
                )
            }
        }
        }
        if (healthSection) {
        item { HealthConnectionCard(store.healthHistory.isNotEmpty(), onAddData = { showHealthForm = !showHealthForm }) }
        item { HeartRateTodayCard(store.healthHistory.filter { isTodayTimestamp(it.recordedAt) && it.heartRate > 0 }) }
        item { SleepSummaryCard(store.sleepMinutes) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WearableMetricCard("▥", "—", "HRV", "Requires wearable", Blue, Modifier.weight(1f))
                WearableMetricCard("♨", "—", "VO₂ Max", "Requires wearable", Pink, Modifier.weight(1f))
            }
        }
        item { WeeklyWeightCard(store.weightHistory.takeLast(7)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HealthCard("♡", if (store.heartRate > 0) "${store.heartRate} bpm" else "—", "Heart Rate", Pink, Modifier.weight(1f))
                HealthCard("♟", if (store.dailySteps > 0) "${"%,d".format(store.dailySteps)}" else "—", "Daily Steps", Blue, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp)); PrimaryButton(if (showHealthForm) "Close health form" else "Update health data") { showHealthForm = !showHealthForm }
        }
        if (showHealthForm) {
            item {
                AppCard {
                    Text("Health details", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text("Enter only values you know. Blank values are stored as not recorded.", color = TextSecondary, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthInput(heartRate, { heartRate = it }, "Heart bpm", Modifier.weight(1f))
                        HealthInput(steps, { steps = it }, "Steps", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthInput(sleepHours, { sleepHours = it }, "Sleep hours", Modifier.weight(1f), decimal = true)
                        HealthInput(bodyFat, { bodyFat = it }, "Body fat %", Modifier.weight(1f), decimal = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthInput(systolic, { systolic = it }, "BP systolic", Modifier.weight(1f))
                        HealthInput(diastolic, { diastolic = it }, "BP diastolic", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp)); PrimaryButton("Save health data") {
                        store.updateHealth(
                            heartRate.toIntOrNull() ?: 0, steps.toIntOrNull() ?: 0,
                            (((sleepHours.toFloatOrNull() ?: 0f) * 60f).toInt()), bodyFat.toFloatOrNull() ?: 0f,
                            systolic.toIntOrNull() ?: 0, diastolic.toIntOrNull() ?: 0
                        )
                        showHealthForm = false
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ProgressScreen(store: AppStore) {
    var range by remember { mutableStateOf("Last 30 Days") }
    var weightInput by remember { mutableStateOf("") }
    val context = LocalContext.current
    val days = if (range == "Last 30 Days") 30 else 90
    val cutoff = System.currentTimeMillis() - days * 86_400_000L
    val weights = store.weightHistory.filter { it.recordedAt >= cutoff }
    val change = if (weights.size >= 2) weights.last().weightKg - weights.first().weightKg else null
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("My Progress", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Pill("▣  $range  ⌄", Blue, Color.Transparent, Modifier.clickable { range = if (range == "Last 30 Days") "Last 90 Days" else "Last 30 Days" })
            }
        }
        item {
            AppCard {
                SectionTitle("Weight History", range.lowercase())
                if (weights.isEmpty()) {
                    Spacer(Modifier.height(16.dp)); EmptyState("No weight records", "Add your current weight below to begin the chart.")
                } else {
                    Row(verticalAlignment = Alignment.Bottom) { Text(formatWeight(weights.last().weightKg), fontSize = 28.sp, fontWeight = FontWeight.Bold); Text(" kg latest", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp)) }
                    WeightChart(weights, Modifier.fillMaxWidth().height(150.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(weightInput, { weightInput = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Weight kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    Button(onClick = { weightInput.toFloatOrNull()?.let(store::updateWeight); if ((weightInput.toFloatOrNull() ?: 0f) in 20f..400f) weightInput = "" }) { Text("Add") }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("◇", change?.let { "${if (it > 0) "+" else ""}${formatWeight(it)} kg" } ?: "—", "Change", if ((change ?: 0f) <= 0) Green else Orange, Modifier.weight(1f))
                MetricCard("⚯", "${store.workoutHistory.count { it.finishedAt >= cutoff }}", "Workouts", Blue, Modifier.weight(1f))
                MetricCard("🔥", "${store.streakDays}", "Day streak", Orange, Modifier.weight(1f))
            }
        }
        item { SectionTitle("Workout Consistency", "Last 4 weeks") }
        item { AppCard { ConsistencyGrid(store.workoutHistory) } }
        item { Text("Personal Records", fontWeight = FontWeight.SemiBold) }
        if (store.personalRecords.isEmpty()) {
            item { EmptyState("No personal records", "Complete weighted sets to create records.") }
        } else {
            items(store.personalRecords.entries.sortedBy { it.key }) { record -> RecordRow(record.key, "${formatWeight(record.value)} kg") }
        }
        item { PrimaryButton("⇩  Share Progress Report") {
            val report = "FitAI Progress\nWeight: ${store.weightKg?.let { "${formatWeight(it)} kg" } ?: "Not logged"}\nWorkouts: ${store.workoutHistory.size}\nCalories burned: ${store.caloriesBurned}\nStreak: ${store.streakDays} days"
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, report) }, "Share FitAI report"))
        } }
    }
}

@Composable
private fun ProfileScreen(
    displayName: String,
    email: String,
    userId: String,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onFriends: () -> Unit,
    onGuide: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Profile & Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(BlueSoft), contentAlignment = Alignment.Center) { Text(initials(displayName), color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(16.dp)); Column(Modifier.weight(1f)) {
                        Text(displayName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(email.ifBlank { "No email available" }, color = TextSecondary, fontSize = 12.sp)
                        Text("Google/Firebase account", color = Green, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            AppCard {
                Text("Account details", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp)); DetailRow("Name", displayName)
                DetailRow("Email", email.ifBlank { "Not available" })
                DetailRow("User ID", userId.take(14) + if (userId.length > 14) "…" else "")
                TextButton(onClick = { copyText(context, "FitAI user ID", userId) }) { Text("Copy user ID", color = Blue) }
            }
        }
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(if (darkMode) "☾" else "☀", Surface2); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text("Night mode", fontWeight = FontWeight.SemiBold); Text(if (darkMode) "Dark theme is on" else "Light theme is on", color = TextSecondary, fontSize = 11.sp) }
                    Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
                }
            }
        }
        item {
            AppCard(Modifier.clickable(onClick = onGuide)) {
                Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon("?", Surface2); Spacer(Modifier.width(12.dp)); Column { Text("Getting started demo", fontWeight = FontWeight.SemiBold); Text("See how to add workouts and meals", color = TextSecondary, fontSize = 11.sp) } }
            }
        }
        item {
            AppCard(Modifier.clickable(onClick = onFriends)) {
                Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon("♙", Surface2); Spacer(Modifier.width(12.dp)); Column { Text("Friends & challenges", fontWeight = FontWeight.SemiBold); Text("Invitations, connections and challenges", color = TextSecondary, fontSize = 11.sp) } }
            }
        }
        item {
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(50.dp), border = ButtonDefaults.outlinedButtonBorder.copy(brush = Brush.linearGradient(listOf(Pink, Pink)))) {
                Text("Sign out", color = Pink, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FirstRunGuideDialog(
    page: Int,
    onPageChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenNutrition: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (page) { 0 -> "Welcome to FitAI"; 1 -> "Demo: add an exercise"; else -> "Demo: add a meal" }, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when (page) {
                        0 -> "Your account begins empty. This short guide shows how to create real records; the examples below are never saved."
                        1 -> "1. Open Workouts and enter a session name.\n2. Tap Start workout.\n3. Enter an exercise, weight and reps.\n4. Tap Add set, check it when done, then finish the workout."
                        else -> "1. Open Nutrition and tap Log Meal.\n2. Enter meal name, calories and optional macros.\n3. Tap Save meal.\n4. The totals and coach guidance update from your entry."
                    }, color = TextSecondary
                )
                if (page == 1) GuideExample("Example only", "Squat  •  40 kg × 10 reps")
                if (page == 2) GuideExample("Example only", "Breakfast  •  420 kcal  •  Protein 24g")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { repeat(3) { index -> Text(if (index == page) "●" else "○", color = if (index == page) Blue else TextSecondary, modifier = Modifier.padding(4.dp)) } }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Skip", color = TextSecondary) } },
        confirmButton = {
            Row {
                if (page > 0) TextButton(onClick = { onPageChange(page - 1) }) { Text("Back") }
                when (page) {
                    0 -> Button(onClick = { onPageChange(1) }) { Text("Start demo") }
                    1 -> { TextButton(onClick = onOpenWorkout) { Text("Open Workouts") }; Button(onClick = { onPageChange(2) }) { Text("Next") } }
                    else -> Button(onClick = onOpenNutrition) { Text("Open Nutrition") }
                }
            }
        },
        containerColor = Surface
    )
}

@Composable private fun GuideExample(label: String, value: String) { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Surface2).padding(12.dp)) { Text(label, color = Orange, fontSize = 10.sp); Text(value, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) } }
@Composable private fun DetailRow(label: String, value: String) { Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { Text(label, color = TextSecondary, modifier = Modifier.width(80.dp), fontSize = 12.sp); Text(value, modifier = Modifier.weight(1f), fontSize = 12.sp) } }

@Composable
private fun FriendsScreen(store: AppStore, displayName: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val inviteCode = store.userId
    var friendCode by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Friends", fontSize = 24.sp, fontWeight = FontWeight.Bold); Text("See progress, invite friends, and stay motivated together", color = TextSecondary, fontSize = 12.sp) }
                Pill("♙ Invite", TextPrimary, Surface2, Modifier.clickable { shareInvite(context, displayName, inviteCode); store.recordInvite() })
            }
            TextButton(onClick = onSignOut) { Text("Sign out", color = TextSecondary, fontSize = 11.sp) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("♙", "${store.friends.size}", "Friends", Blue, Modifier.weight(1f)); MetricCard("↗", "${store.invitesSent}", "Invites sent", Green, Modifier.weight(1f)); MetricCard("♟", "${store.challenges.size}", "Challenges", Blue, Modifier.weight(1f))
            }
        }
        item {
            AppCard {
                SectionTitle("Invite friends", "Your private code")
                Text("Share your FitAI invite code by message or email.", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp)); Text(inviteCode, color = Blue, fontSize = 11.sp)
                Spacer(Modifier.height(14.dp)); InviteRow("↗", "Share invitation", "Open the Android share sheet", "Share") { shareInvite(context, displayName, inviteCode); store.recordInvite() }
                Spacer(Modifier.height(10.dp)); InviteRow("▣", "Copy invite code", "Copy your code to the clipboard", "Copy") { copyInviteCode(context, inviteCode) }
            }
        }
        item {
            AppCard {
                Text("Add a friend", fontWeight = FontWeight.SemiBold)
                Text("Paste the invite code shared by another FitAI user.", color = TextSecondary, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(friendCode, { friendCode = it.trim() }, label = { Text("Invite code") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { store.addFriend(friendCode); friendCode = "" }) { Text("Add") }
                }
                if (store.friendMessage.isNotBlank()) {
                    Text(store.friendMessage, color = if (store.friendMessage.contains("added") || store.friendMessage.contains("sent")) Green else Orange, fontSize = 11.sp)
                }
            }
        }
        item { SectionTitle("Friends", "${store.friends.size} connected") }
        if (store.friends.isEmpty()) {
            item { EmptyState("No friends connected", "Share your code or add a code above. New accounts start with an empty friends list.") }
        } else {
            items(store.friends, key = { it.uid }) { friend ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(initials(friend.name)); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) { Text(friend.name, fontWeight = FontWeight.SemiBold); Text("FitAI friend", color = TextSecondary, fontSize = 10.sp) }
                        Button(onClick = { store.sendChallenge(friend.uid) }) { Text("Challenge", fontSize = 11.sp) }
                    }
                }
            }
        }
        if (store.challenges.isNotEmpty()) {
            item { SectionTitle("Challenges", "${store.challenges.size} active") }
            items(store.challenges, key = { it.id }) { challenge ->
                AppCard { Text(challenge.type, fontWeight = FontWeight.SemiBold); Text(if (challenge.fromUid == store.userId) "Sent challenge" else "Received challenge", color = TextSecondary, fontSize = 11.sp) }
            }
        }
    }
}

@Composable
private fun BottomNavigation(selected: Screen, onSelect: (Screen) -> Unit) {
    val tabs = listOf(Screen.Dashboard, Screen.Workouts, Screen.Nutrition, Screen.Progress, Screen.More)
    Surface(color = Surface, shadowElevation = 10.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp), horizontalArrangement = Arrangement.SpaceAround) {
            tabs.forEach { tab ->
                val active = selected == tab || (tab == Screen.More && (selected == Screen.Friends || selected == Screen.Profile))
                Column(Modifier.weight(1f).fillMaxHeight().clickable { onSelect(tab) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(tab.glyph, color = if (active) Blue else TextSecondary, fontSize = 19.sp)
                    Text(tab.label, color = if (active) Blue else TextSecondary, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable private fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface).border(1.dp, Line, RoundedCornerShape(14.dp)).padding(16.dp), content = content)

@Composable private fun CombinedSectionButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) { Box(modifier.clip(RoundedCornerShape(9.dp)).background(if (selected) Blue else Color.Transparent).clickable(onClick = onClick).padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text(text, color = if (selected) Color.White else TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) } }

@Composable private fun CompactCalorieRing(value: Int, goal: Int, modifier: Modifier) { val track = Surface2; Box(modifier, contentAlignment = Alignment.Center) { Canvas(Modifier.fillMaxSize()) { drawArc(track, -90f, 360f, false, style = Stroke(12f, cap = StrokeCap.Round)); if (goal > 0) drawArc(Orange, -90f, (360f * value / goal.toFloat()).coerceAtMost(360f), false, style = Stroke(12f, cap = StrokeCap.Round)) }; Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("$value", fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("kcal", color = TextSecondary, fontSize = 9.sp) } } }

@Composable private fun MacroProgress(label: String, value: Int, displayMax: Int, color: Color) { Row { Text(label, color = TextSecondary, fontSize = 9.sp, modifier = Modifier.weight(1f)); Text("${value}g", fontSize = 9.sp, fontWeight = FontWeight.SemiBold) }; Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Surface2)) { Box(Modifier.fillMaxWidth((value.toFloat() / displayMax).coerceIn(0f, 1f)).fillMaxHeight().background(color)) }; Spacer(Modifier.height(7.dp)) }

@Composable private fun HealthConnectionCard(hasData: Boolean, onAddData: () -> Unit) { AppCard { Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon(if (hasData) "✓" else "⌁", Surface2); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(if (hasData) "Health records available" else "No device connected", fontWeight = FontWeight.SemiBold); Text(if (hasData) "Add another reading or connect Health Connect later" else "Add health readings manually for now", color = TextSecondary, fontSize = 10.sp) }; Button(onClick = onAddData, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text(if (hasData) "Add" else "Enter", fontSize = 10.sp) } } } }

@Composable private fun HeartRateTodayCard(entries: List<HealthEntry>) { AppCard { Row { Text("Heart Rate — Today", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); entries.lastOrNull()?.let { Text("${it.heartRate} bpm", color = Pink, fontSize = 11.sp) } }; Spacer(Modifier.height(12.dp)); if (entries.isEmpty()) Box(Modifier.fillMaxWidth().height(130.dp), contentAlignment = Alignment.Center) { Text("No heart-rate readings today", color = TextSecondary, fontSize = 12.sp) } else HealthLineChart(entries.map { it.heartRate.toFloat() }, Pink, Modifier.fillMaxWidth().height(130.dp)) } }

@Composable private fun HealthLineChart(values: List<Float>, color: Color, modifier: Modifier) { val grid = Line; Canvas(modifier) { repeat(4) { index -> val y = index * size.height / 3f; drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f) }; if (values.isEmpty()) return@Canvas; val min = (values.minOrNull() ?: 0f) - 5f; val max = (values.maxOrNull() ?: min + 10f) + 5f; val range = (max - min).coerceAtLeast(1f); val path = Path(); values.forEachIndexed { index, value -> val x = if (values.size == 1) size.width / 2f else index * size.width / (values.size - 1); val y = size.height - ((value - min) / range * size.height); if (index == 0) path.moveTo(x, y) else path.lineTo(x, y) }; if (values.size > 1) drawPath(path, color, style = Stroke(3f, cap = StrokeCap.Round)); values.forEachIndexed { index, value -> val x = if (values.size == 1) size.width / 2f else index * size.width / (values.size - 1); val y = size.height - ((value - min) / range * size.height); drawCircle(color, 4f, Offset(x, y)) } } }

@Composable private fun SleepSummaryCard(minutes: Int) { AppCard { Row { Text("Last Night's Sleep", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text(if (minutes > 0) "${minutes / 60}h ${minutes % 60}m" else "—", color = Blue, fontWeight = FontWeight.SemiBold, fontSize = 11.sp) }; Spacer(Modifier.height(18.dp)); if (minutes == 0) Text("No sleep data recorded", color = TextSecondary, fontSize = 12.sp) else { ProgressBar((minutes / 480f).coerceIn(0f, 1f)); Spacer(Modifier.height(8.dp)); Text("${(minutes / 60f).let { "%.1f".format(it) }} hours logged • 8h reference", color = TextSecondary, fontSize = 10.sp) } } }

@Composable private fun WearableMetricCard(icon: String, value: String, label: String, subtitle: String, color: Color, modifier: Modifier) { AppCard(modifier) { Text(icon, color = color, fontSize = 20.sp); Spacer(Modifier.height(8.dp)); Text(value, fontSize = 23.sp, fontWeight = FontWeight.Bold); Text(label, color = TextSecondary, fontSize = 10.sp); Text(subtitle, color = color, fontSize = 9.sp, modifier = Modifier.padding(top = 6.dp)) } }

@Composable private fun WeeklyWeightCard(entries: List<WeightEntry>) { AppCard { Text("Weight — This Week", fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp)); if (entries.isEmpty()) Box(Modifier.fillMaxWidth().height(145.dp), contentAlignment = Alignment.Center) { Text("No weight readings this week", color = TextSecondary, fontSize = 12.sp) } else { Row(verticalAlignment = Alignment.Bottom) { Text(formatWeight(entries.last().weightKg), fontWeight = FontWeight.Bold, fontSize = 22.sp); Text(" kg latest", color = TextSecondary, fontSize = 10.sp, modifier = Modifier.padding(bottom = 4.dp)) }; WeightChart(entries, Modifier.fillMaxWidth().height(145.dp)) } } }

@Composable private fun PrimaryButton(text: String, onClick: () -> Unit) = Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text(text, fontWeight = FontWeight.SemiBold) }

@Composable private fun SocialButton(text: String, modifier: Modifier, onClick: () -> Unit) = OutlinedButton(onClick = onClick, modifier = modifier.height(48.dp), shape = RoundedCornerShape(10.dp), border = ButtonDefaults.outlinedButtonBorder.copy(brush = Brush.linearGradient(listOf(Line, Line)))) { Text(text, color = TextPrimary) }

@Composable private fun Pill(text: String, color: Color, bg: Color, modifier: Modifier = Modifier) = Box(modifier.clip(RoundedCornerShape(20.dp)).background(bg).padding(horizontal = 10.dp, vertical = 6.dp)) { Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }

@Composable private fun RoundIcon(text: String, color: Color) = Box(Modifier.size(38.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Text(text, color = if (color == Surface2) TextPrimary else Blue, fontSize = 18.sp) }

@Composable private fun Avatar(text: String, modifier: Modifier = Modifier) = Box(modifier.size(42.dp).clip(CircleShape).background(Surface2), contentAlignment = Alignment.Center) { Text(text, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

@Composable private fun ProgressBar(progress: Float) { val p by animateFloatAsState(progress, label = "progress"); Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Line)) { Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(Blue)) } }

@Composable private fun MetricCard(icon: String, value: String, label: String, color: Color, modifier: Modifier) { AppCard(modifier) { Text(icon, color = color, fontSize = 17.sp); Spacer(Modifier.height(6.dp)); Text(value, color = color.takeIf { it == Green || it == Orange } ?: TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp); Text(label, color = TextSecondary, fontSize = 10.sp) } }

@Composable private fun ScoreRing(score: Int) { val lineColor = Line; Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) { Canvas(Modifier.size(76.dp)) { drawArc(lineColor, -90f, 360f, false, style = Stroke(8f, cap = StrokeCap.Round)); drawArc(Blue, -90f, score * 3.6f, false, style = Stroke(8f, cap = StrokeCap.Round)) }; Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("$score", fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("/100", color = TextSecondary, fontSize = 9.sp) } } }

@Composable private fun CalorieRing(value: Int, goal: Int) { val lineColor = Line; Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) { Canvas(Modifier.size(124.dp)) { drawArc(lineColor, -90f, 360f, false, style = Stroke(12f, cap = StrokeCap.Round)); if (goal > 0) drawArc(Blue, -90f, (360f * value / goal.toFloat()).coerceAtMost(360f), false, style = Stroke(12f, cap = StrokeCap.Round)) }; Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${"%,d".format(value)}", fontSize = 27.sp, fontWeight = FontWeight.Bold); Text(if (goal > 0) "/ ${"%,d".format(goal)} kcal" else "Set a daily goal", color = TextSecondary, fontSize = 10.sp) } } }

@Composable private fun Nutrient(name: String, value: String, color: Color, modifier: Modifier) { Column(modifier.clip(RoundedCornerShape(10.dp)).background(Surface2).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("● $name", color = color, fontSize = 9.sp); Text(value, fontWeight = FontWeight.Bold, fontSize = 11.sp) } }

@Composable private fun HealthCard(icon: String, value: String, label: String, color: Color, modifier: Modifier) { AppCard(modifier) { Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { Text(icon, color = color); Text("⌁", color = color) }; Spacer(Modifier.height(12.dp)); Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp); Text(label, color = TextSecondary, fontSize = 10.sp) } }

@Composable private fun HealthInput(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier, decimal: Boolean = false) { OutlinedTextField(value, { input -> onChange(input.filter { it.isDigit() || (decimal && it == '.') }) }, label = { Text(label, fontSize = 10.sp) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number), modifier = modifier) }

@Composable private fun SectionTitle(title: String, trailing: String) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text(trailing, color = if (trailing == "View all") Blue else TextSecondary, fontSize = 11.sp) } }

@Composable private fun ScreenHeader(title: String, subtitle: String, icon: String) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(subtitle, color = TextSecondary, fontSize = 10.sp); Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold) }; RoundIcon(icon, Surface2) } }

@Composable private fun MealRow(title: String, subtitle: String, calories: String, done: Boolean, modifier: Modifier = Modifier) { AppCard(modifier) { Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon(title.take(1), Surface2); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(title.drop(2), fontWeight = FontWeight.SemiBold); Text(subtitle, color = TextSecondary, fontSize = 10.sp) }; Text(calories, fontWeight = FontWeight.SemiBold, fontSize = 12.sp); if (done) Text("  ◉", color = Green) } } }

@Composable private fun PlanRow(text: String) { Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp)).background(Surface2).padding(8.dp)) { Text(text, fontSize = 11.sp, color = TextSecondary) } }

@Composable private fun CoachBubble(text: String, mine: Boolean) { Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) { Box(Modifier.widthIn(max = 275.dp).clip(RoundedCornerShape(14.dp)).background(if (mine) Blue else Surface).padding(14.dp)) { Text(text, fontSize = 13.sp, color = if (mine) Color.White else TextPrimary) } } }

@Composable private fun WeightChart(entries: List<WeightEntry>, modifier: Modifier) { Canvas(modifier.padding(top = 12.dp)) { if (entries.isEmpty()) return@Canvas; val raw = entries.map { it.weightKg }; val min = raw.minOrNull() ?: 0f; val max = raw.maxOrNull() ?: min; val range = (max - min).takeIf { it > .01f } ?: 1f; val values = raw.map { if (raw.size == 1) .5f else .1f + .8f * (1f - (it - min) / range) }; val path = Path(); values.forEachIndexed { i, v -> val x = if (values.size == 1) size.width / 2f else i * size.width / (values.size - 1); val y = v * size.height; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }; if (values.size > 1) { val fill = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }; drawPath(fill, Brush.verticalGradient(listOf(Blue.copy(.32f), Color.Transparent))); drawPath(path, Blue, style = Stroke(4f, cap = StrokeCap.Round)) }; values.forEachIndexed { i, v -> drawCircle(Blue, 5f, Offset(if (values.size == 1) size.width / 2f else i * size.width / (values.size - 1), v * size.height)) } } }

@Composable private fun ConsistencyGrid(workouts: List<WorkoutLog>) { val dayStarts = (27 downTo 0).map { daysAgo -> Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis }; val filled = dayStarts.mapIndexedNotNull { index, start -> if (workouts.any { it.finishedAt in start until (start + 86_400_000L) }) index else null }.toSet(); Column(verticalArrangement = Arrangement.spacedBy(7.dp)) { repeat(4) { row -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { repeat(7) { col -> val i = row * 7 + col; Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(if (i in filled) Blue else Color(0xFF18305A))) } } } } }

@Composable private fun RecordRow(name: String, value: String) { AppCard { Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon("♜", Color(0xFF3B2909)); Spacer(Modifier.width(12.dp)); Text(name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Text(value, fontWeight = FontWeight.Bold) } } }

@Composable private fun InviteRow(icon: String, title: String, subtitle: String, action: String, onClick: () -> Unit) { Row(verticalAlignment = Alignment.CenterVertically) { RoundIcon(icon, Color(0xFF102550)); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(subtitle, color = TextSecondary, fontSize = 10.sp) }; Pill(action, if (action == "Show") Color.White else TextSecondary, if (action == "Show") Blue else Surface2, Modifier.clickable(onClick = onClick)) } }

@Composable private fun EmptyState(title: String, description: String) { AppCard { Text(title, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(6.dp)); Text(description, color = TextSecondary, fontSize = 12.sp) } }

private fun buildFitnessAiContext(store: AppStore) = FitnessAiContext(
    activeWorkout = store.activeWorkoutName.takeIf { store.workoutActive },
    activeCompletedSets = store.completedSets,
    completedWorkouts = store.workoutHistory.size,
    recentExercises = store.workoutHistory.take(5).flatMap { it.exercises }.distinct().take(12),
    latestWeightKg = store.weightKg,
    weightEntries = store.weightHistory.size,
    todayCalories = store.totalMealCalories,
    todayProteinGrams = store.totalProtein,
    streakDays = store.streakDays,
    sleepMinutes = store.sleepMinutes
)

private fun currentGreeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) { in 5..11 -> "Good Morning"; in 12..16 -> "Good Afternoon"; else -> "Good Evening" }
private fun currentDate(): String = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
private fun dayKey(timestamp: Long): String = SimpleDateFormat("yyyy-DDD", Locale.US).format(Date(timestamp))
private fun isTodayTimestamp(timestamp: Long): Boolean = dayKey(timestamp) == dayKey(System.currentTimeMillis())
private fun formatDateTime(value: Long): String = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(value))
private fun formatDuration(seconds: Int): String = if (seconds >= 3600) "%02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60) else "%02d:%02d".format(seconds / 60, seconds % 60)
private fun formatWeight(value: Float): String = if (value % 1f == 0f) value.toInt().toString() else "%.1f".format(value)
private fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }.ifBlank { "A" }

private fun shareInvite(context: Context, name: String, code: String) {
    val text = "$name invited you to FitAI. Install the app and enter this invite code:\n$code"
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }, "Share FitAI invitation"))
}

private fun copyInviteCode(context: Context, code: String) {
    copyText(context, "FitAI invite code", code)
}

private fun copyText(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
}

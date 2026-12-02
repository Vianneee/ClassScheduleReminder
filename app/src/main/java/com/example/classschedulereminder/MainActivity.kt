package com.example.classschedulereminder

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.classschedulereminder.ui.AccountScreen
import com.example.classschedulereminder.ui.AddClassScreen
import com.example.classschedulereminder.ui.ClassDetailsScreen
import com.example.classschedulereminder.ui.ClassViewModel
import com.example.classschedulereminder.ui.DashboardScreen
import com.example.classschedulereminder.ui.NotesScreen
import com.example.classschedulereminder.ui.OnboardingScreen
import com.example.classschedulereminder.ui.ReminderSettingsScreen
import com.example.classschedulereminder.ui.ScanCorScreen
import com.example.classschedulereminder.ui.ScanReviewScreen
import com.example.classschedulereminder.ui.ScheduleScreen
import com.example.classschedulereminder.ui.UserPrefs
import com.example.classschedulereminder.ui.theme.ClassScheduleReminderTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {

    private val vm: ClassViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            ClassScheduleReminderTheme {
                AppNavigation(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-sets every reminder (also picks up newly granted alarm permission)
        vm.rescheduleAll()
    }
}

@Composable
fun AppNavigation(vm: ClassViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val classes by vm.classes.collectAsState()

    var userName by remember { mutableStateOf(UserPrefs.name(context)) }
    val start = remember { if (UserPrefs.onboarded(context)) "home" else "onboarding" }

    // Ask for notification permission once (Android 13+)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun goToTab(route: String) {
        // The + button in the bottom bar opens Add on top of the current tab
        if (route == "add") {
            navController.navigate("add")
            return
        }
        navController.navigate(route) {
            popUpTo("home")
            launchSingleTop = true
        }
    }

    NavHost(navController = navController, startDestination = start) {

        composable("onboarding") {
            OnboardingScreen(onFinish = { name ->
                UserPrefs.finish(context, name)
                userName = name.trim()
                navController.navigate("home") {
                    popUpTo("onboarding") { inclusive = true }
                }
            })
        }

        composable("home") {
            DashboardScreen(
                classes = classes,
                userName = userName,
                onClassClick = { navController.navigate("details/${it.id}") },
                onAccountClick = { navController.navigate("account") },
                onNavigate = { goToTab(it) }
            )
        }

        composable("schedule") {
            ScheduleScreen(
                classes = classes,
                onNotes = { navController.navigate("notes/${it.id}") },
                onEdit = { navController.navigate("edit/${it.id}") },
                onDetails = { navController.navigate("details/${it.id}") },
                onNavigate = { goToTab(it) }
            )
        }

        composable("reminders") {
            val lead by vm.leadMinutes.collectAsState()
            ReminderSettingsScreen(
                classes = classes,
                leadMinutes = lead,
                onLeadChange = vm::setLeadMinutes,
                onToggleClass = vm::setReminderEnabled,
                onNavigate = { goToTab(it) }
            )
        }

        composable("account") {
            val acc by vm.account.collectAsState()
            AccountScreen(
                email = acc.email,
                name = acc.name,
                busy = acc.busy,
                status = acc.status,
                lastBackup = acc.lastBackup,
                autoBackup = acc.autoBackup,
                onSignIn = { vm.signIn(context) },
                onBackup = vm::backupNow,
                onRestore = vm::restoreNow,
                onSignOut = { vm.signOut(context) },
                onAutoBackupChange = vm::setAutoBackup,
                onBack = { navController.popBackStack() }
            )
        }

        composable("add") {
            AddClassScreen(
                existing = classes,
                onScanClick = { navController.navigate("scan") },
                onSave = { items ->
                    vm.addClasses(items)
                    // Show the result on the Schedule, whichever tab Add was opened from
                    if (!navController.popBackStack("schedule", false)) {
                        navController.navigate("schedule") { popUpTo("home") }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable("scan") {
            ScanCorScreen(
                onBack = { navController.popBackStack() },
                onManual = { navController.popBackStack() },
                onParsed = { items, raw ->
                    vm.setScan(items, raw)
                    navController.navigate("review")
                }
            )
        }

        composable("review") {
            val scanned by vm.scan.collectAsState()
            val raw by vm.scanRaw.collectAsState()
            ScanReviewScreen(
                initial = scanned,
                rawText = raw,
                onConfirm = { list ->
                    vm.saveScanned(list)
                    // Back to Schedule, even if Add was opened from Home or Alerts
                    if (!navController.popBackStack("schedule", false)) {
                        navController.navigate("schedule") { popUpTo("home") }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "details/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entry ->
            val id = entry.arguments?.getInt("id") ?: return@composable
            val item = classes.find { it.id == id }

            ClassDetailsScreen(
                item = item,
                allClasses = classes,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate("edit/$id") },
                onNotes = { navController.navigate("notes/$id") },
                onToggleReminders = { list, on -> list.forEach { vm.setReminderEnabled(it, on) } }
            )
        }

        composable(
            route = "notes/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entry ->
            val id = entry.arguments?.getInt("id") ?: return@composable
            val item = classes.find { it.id == id }
            // Notes are stored under the lowest-id row of the subject, so every day shares them
            val noteClassId = item?.let { c ->
                classes.filter { it.subject == c.subject && it.code == c.code }.minOf { it.id }
            } ?: id
            val notes by remember(noteClassId) { vm.notesFor(noteClassId) }
                .collectAsState(initial = emptyList())

            NotesScreen(
                item = item,
                classId = noteClassId,
                notes = notes,
                onBack = { navController.popBackStack() },
                onAddNote = vm::addNote,
                onDeleteNote = vm::deleteNote
            )
        }

        composable(
            route = "edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entry ->
            val id = entry.arguments?.getInt("id") ?: return@composable
            val item = classes.find { it.id == id }
            if (item != null) {
                AddClassScreen(
                    initial = item,
                    existing = classes,
                    onSave = { updated ->
                        vm.updateClass(updated.first())
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() },
                    onDelete = {
                        vm.deleteClass(item)
                        // leave Edit (and Details too, if we came through it)
                        if (!navController.popBackStack("details/{id}", true)) {
                            navController.popBackStack()
                        }
                    }
                )
            }
        }
    }
}
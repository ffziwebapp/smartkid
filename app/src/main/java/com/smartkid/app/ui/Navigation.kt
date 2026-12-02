package com.smartkid.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartkid.app.SmartKidApp
import com.smartkid.app.data.repository.AppSettings
import com.smartkid.app.ui.screens.CoachScreen
import com.smartkid.app.ui.screens.HomeScreen
import com.smartkid.app.ui.screens.LearnScreen
import com.smartkid.app.ui.screens.OnboardingScreen
import com.smartkid.app.ui.screens.ProfileScreen
import com.smartkid.app.ui.screens.ReliabilityScreen
import com.smartkid.app.ui.screens.ScheduleScreen
import com.smartkid.app.ui.screens.parent.ParentDashboardScreen
import com.smartkid.app.ui.screens.parent.ParentGateScreen
import com.smartkid.app.ui.screens.parent.ScheduleEditorScreen

object Routes {
    const val HOME = "home"
    const val SCHEDULE = "schedule"
    const val LEARN = "learn"
    const val COACH = "coach"
    const val PROFILE = "profile"
    const val RELIABILITY = "reliability"
    const val PARENT_GATE = "parent_gate"
    const val PARENT = "parent"
    const val EDITOR = "editor/{id}"
    fun editor(id: Long) = "editor/$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Filled.Home),
    Tab(Routes.SCHEDULE, "Jadwal", Icons.Filled.DateRange),
    Tab(Routes.LEARN, "Belajar", Icons.Filled.Create),
    Tab(Routes.COACH, "AI Coach", Icons.Filled.Face),
    Tab(Routes.PROFILE, "Profil", Icons.Filled.Person),
)

/** Sesi Parent Mode di memori; terkunci otomatis setelah 10 menit atau saat aplikasi ditutup. */
object ParentSession {
    private var unlockedUntil by mutableLongStateOf(0L)
    fun unlock() {
        unlockedUntil = System.currentTimeMillis() + 10 * 60_000L
    }
    fun lock() {
        unlockedUntil = 0L
    }
    val isUnlocked: Boolean get() = System.currentTimeMillis() < unlockedUntil
}

@Composable
fun SmartKidRoot() {
    val app = LocalContext.current.applicationContext as SmartKidApp
    val settings by app.container.settingsRepository.settings.collectAsState(initial = null)
    val s: AppSettings? = settings
    when {
        s == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        !s.onboardingDone -> OnboardingScreen()
        else -> MainScaffold()
    }
}

@Composable
private fun MainScaffold() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = tabs.any { it.route == current }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = { nav.navigateTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable(Routes.HOME) { HomeScreen(nav) }
            composable(Routes.SCHEDULE) { ScheduleScreen(nav) }
            composable(Routes.LEARN) { LearnScreen() }
            composable(Routes.COACH) { CoachScreen() }
            composable(Routes.PROFILE) { ProfileScreen(nav) }
            composable(Routes.RELIABILITY) { ReliabilityScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PARENT_GATE) {
                ParentGateScreen(
                    onBack = { nav.popBackStack() },
                    onUnlocked = {
                        ParentSession.unlock()
                        nav.navigate(Routes.PARENT) { popUpTo(Routes.PARENT_GATE) { inclusive = true } }
                    },
                )
            }
            composable(Routes.PARENT) {
                if (ParentSession.isUnlocked) {
                    ParentDashboardScreen(nav)
                } else {
                    ParentGateScreen(
                        onBack = { nav.popBackStack() },
                        onUnlocked = { ParentSession.unlock(); nav.navigate(Routes.PARENT) { popUpTo(Routes.PARENT) { inclusive = true } } },
                    )
                }
            }
            composable(
                Routes.EDITOR,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                if (ParentSession.isUnlocked) {
                    ScheduleEditorScreen(id = id, onDone = { nav.popBackStack() })
                } else {
                    ParentGateScreen(onBack = { nav.popBackStack() }, onUnlocked = { ParentSession.unlock() })
                }
            }
        }
    }
}

fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

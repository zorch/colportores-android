package software.facts.app

import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import software.facts.app.core.Role
import software.facts.app.core.User
import software.facts.app.feature.account.AccountScreen
import software.facts.app.feature.account.CalendarScreen
import software.facts.app.feature.account.DeleteAccountScreen
import software.facts.app.feature.account.MyScholarshipScreen
import software.facts.app.feature.account.ProfileScreen
import software.facts.app.feature.account.ProgramsScreen
import software.facts.app.feature.dailyreport.DailyReportScreen
import software.facts.app.feature.dailyreport.PendingReviewScreen
import software.facts.app.feature.dashboard.DashboardScreen
import software.facts.app.feature.livemap.LiveMapScreen
import software.facts.app.feature.location.LocationScreen
import software.facts.app.feature.manage.AdvancesScreen
import software.facts.app.feature.manage.AnalyticsScreen
import software.facts.app.feature.manage.ApplicationDetailScreen
import software.facts.app.feature.manage.ApplicationsScreen
import software.facts.app.feature.manage.BankDepositsScreen
import software.facts.app.feature.manage.BooksScreen
import software.facts.app.feature.manage.BudgetScreen
import software.facts.app.feature.manage.FlightsScreen
import software.facts.app.feature.manage.DonationsScreen
import software.facts.app.feature.manage.InvitationsScreen
import software.facts.app.feature.manage.ManageScreen
import software.facts.app.feature.manage.MemberDetailScreen
import software.facts.app.feature.manage.MembersScreen
import software.facts.app.feature.manage.OnlineOrdersScreen
import software.facts.app.feature.manage.ProgramAdvancesScreen
import software.facts.app.feature.manage.RentalsScreen
import software.facts.app.feature.manage.ProgramSettingsScreen
import software.facts.app.feature.manage.ScholarshipsScreen
import software.facts.app.feature.manage.StudentAccountsScreen
import software.facts.app.feature.manage.UsersScreen
import software.facts.app.feature.manage.VansScreen
import software.facts.app.feature.reports.MyReportsScreen
import software.facts.app.feature.today.TodayScreen
import software.facts.app.push.DeepLink
import software.facts.app.ui.LocalContainer
import software.facts.app.session.SessionViewModel
import androidx.annotation.StringRes

private class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector)

private val studentTabs = listOf(
    Tab("today", R.string.today, Icons.Default.WbSunny),
    Tab("my-reports", R.string.my_reports, Icons.Default.Description),
    Tab("location", R.string.location, Icons.Default.MyLocation),
)

private val managerTabs = listOf(
    Tab("dashboard", R.string.dashboard, Icons.Default.BarChart),
    Tab("daily-report", R.string.reports, Icons.Default.Description),
    Tab("live-map", R.string.live_map, Icons.Default.Map),
    Tab("manage", R.string.manage, Icons.Default.GridView),
)

private val accountTab = Tab("account", R.string.account, Icons.Default.AccountCircle)

@Composable
fun MainTabs(user: User, session: SessionViewModel, initialTab: Int, initialScreen: String? = null) {
    val tabs = (if (user.role.managesProgram) managerTabs else studentTabs) + accountTab
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    // Pushed screens are named "<tab>/<screen>", so their tab stays highlighted.
    val currentTab = current?.destination?.route?.substringBefore('/')

    // Scripted launches can open a Manage screen directly (facts_screen=members|invitations|applications|users|donations|scholarships|advances|program|books|vans|analytics).
    LaunchedEffect(Unit) {
        when {
            initialScreen == null -> {}
            initialScreen.startsWith("account/") -> nav.navigate(initialScreen)
            user.role.managesProgram -> nav.navigate("manage/$initialScreen")
        }
    }

    // A tapped push: open its screen on top of the tab it belongs to, then forget it.
    val container = LocalContainer.current
    val deepLink by container.deepLink.collectAsState()
    LaunchedEffect(deepLink) {
        val screen = deepLink ?: return@LaunchedEffect
        container.deepLink.value = null
        val route = DeepLink.route(screen, user.role) ?: return@LaunchedEffect
        nav.switchTab(DeepLink.tab(route))
        if (route != DeepLink.tab(route)) nav.navigate(route) { launchSingleTop = true }
    }

    // Asked once, after signing in — never on the very first launch, when it would mean nothing to the user.
    AskForNotifications()

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab.route,
                        onClick = { nav.switchTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        // At large font scales a long word would otherwise break mid-word ("Dashboa rd").
                        label = { Text(stringResource(tab.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            nav,
            startDestination = tabs[initialTab.coerceIn(tabs.indices)].route,
            // Each screen draws its own top bar; only the bottom bar is accounted for here.
            modifier = PaddingValues(bottom = padding.calculateBottomPadding()).let { Modifier.padding(it).consumeWindowInsets(it) },
        ) {
            if (user.role.managesProgram) managerScreens(user.role == Role.DIRECTOR, session, nav) else studentScreens(nav)
            composable(accountTab.route) { AccountScreen(user, session, onNavigate = nav::navigate) }
            composable("account/profile") { ProfileScreen(user, session, onBack = nav::popBackStack) }
            composable("account/programs") { ProgramsScreen(user.currentProgram?.id, session, onBack = nav::popBackStack) }
            composable("account/calendar") { CalendarScreen(canInvite = user.role.managesProgram, onBack = nav::popBackStack) }
            composable("account/scholarship") { MyScholarshipScreen(onBack = nav::popBackStack) }
            composable("account/location") { LocationScreen(onBack = nav::popBackStack) }
            composable("account/delete") { DeleteAccountScreen(session, onBack = nav::popBackStack) }
        }
    }
}

@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun NavGraphBuilder.studentScreens(nav: NavHostController) {
    composable("today") { TodayScreen() }
    composable("my-reports") { MyReportsScreen() }
    composable("location") { LocationScreen() }
}

private fun NavGraphBuilder.managerScreens(isDirector: Boolean, session: SessionViewModel, nav: NavHostController) {
    composable("dashboard") { DashboardScreen() }
    composable("daily-report") {
        DailyReportScreen(onOpenPending = { nav.navigate("daily-report/pending") }, onOpenMyDay = { nav.navigate("daily-report/my-day") })
    }
    composable("daily-report/my-day") { TodayScreen(onBack = nav::popBackStack, onOpenMyReports = { nav.navigate("daily-report/my-reports") }) }
    composable("daily-report/my-reports") { MyReportsScreen(onBack = nav::popBackStack) }
    composable("daily-report/pending") { PendingReviewScreen(canReview = isDirector, onBack = nav::popBackStack) }
    composable("live-map") { LiveMapScreen() }

    composable("manage") { ManageScreen(onOpen = { nav.navigate("manage/$it") }) }
    composable("manage/members") { entry ->
        // The detail screen raises this flag on the list's entry when it removes or promotes someone.
        val changed by entry.savedStateHandle.getStateFlow("changed", false).collectAsState()
        MembersScreen(
            changed = changed,
            onReloaded = { entry.savedStateHandle["changed"] = false },
            onOpen = { nav.navigate("manage/members/${it.id}") },
            onBack = nav::popBackStack,
        )
    }
    composable("manage/members/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        MemberDetailScreen(
            memberId = entry.arguments?.getInt("id") ?: 0,
            isDirector = isDirector,
            onChanged = { nav.previousBackStackEntry?.savedStateHandle?.set("changed", true) },
            onBack = nav::popBackStack,
        )
    }
    composable("manage/invitations") { InvitationsScreen(isDirector, onBack = nav::popBackStack) }
    composable("manage/scholarships") { ScholarshipsScreen(onBack = nav::popBackStack) }
    composable("manage/books") { BooksScreen(onBack = nav::popBackStack) }
    composable("manage/vans") { VansScreen(onBack = nav::popBackStack) }
    composable("manage/analytics") { AnalyticsScreen(onBack = nav::popBackStack) }
    composable("manage/program") { ProgramSettingsScreen(isDirector, session, onBack = nav::popBackStack) }
    composable("manage/donations") { DonationsScreen(onBack = nav::popBackStack) }
    composable("manage/advances") { AdvancesScreen(isDirector, onBack = nav::popBackStack) }
    composable("manage/users") { UsersScreen(isDirector, onBack = nav::popBackStack) }
    composable("manage/flights") { FlightsScreen(onBack = nav::popBackStack) }
    composable("manage/rentals") { RentalsScreen(onBack = nav::popBackStack) }
    composable("manage/online-orders") { OnlineOrdersScreen(onBack = nav::popBackStack) }
    composable("manage/bank") { BankDepositsScreen(onBack = nav::popBackStack) }
    composable("manage/budget") { BudgetScreen(onBack = nav::popBackStack) }
    composable("manage/accounts") { StudentAccountsScreen(onBack = nav::popBackStack) }
    composable("manage/program-advances") { ProgramAdvancesScreen(onBack = nav::popBackStack) }
    composable("manage/applications") { entry ->
        val changed by entry.savedStateHandle.getStateFlow("changed", false).collectAsState()
        ApplicationsScreen(
            changed = changed,
            onReloaded = { entry.savedStateHandle["changed"] = false },
            onOpen = { nav.navigate("manage/applications/${it.id}") },
            onBack = nav::popBackStack,
        )
    }
    composable("manage/applications/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        ApplicationDetailScreen(
            applicationId = entry.arguments?.getInt("id") ?: 0,
            onDecided = { nav.previousBackStackEntry?.savedStateHandle?.set("changed", true) },
            onBack = nav::popBackStack,
        )
    }
}

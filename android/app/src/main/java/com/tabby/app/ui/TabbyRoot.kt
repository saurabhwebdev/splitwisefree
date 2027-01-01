package com.tabby.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tabby.app.ui.screens.ActivityScreen
import com.tabby.app.ui.screens.ReceiptScreen
import com.tabby.app.ui.screens.BillScreen
import com.tabby.app.ui.screens.AddExpenseScreen
import com.tabby.app.ui.screens.GroupScreen
import com.tabby.app.ui.screens.GroupsScreen
import com.tabby.app.ui.screens.HomeScreen
import com.tabby.app.ui.screens.InviteScreen
import com.tabby.app.ui.screens.JoinScreen
import com.tabby.app.ui.screens.NotificationsScreen
import com.tabby.app.ui.screens.OnboardingScreen
import com.tabby.app.ui.screens.ProfileScreen
import com.tabby.app.ui.screens.SettleScreen
import com.tabby.app.ui.theme.Tabby
import com.tabby.app.ui.theme.TabbyTheme

object Routes {
    const val ONBOARD = "onboard"; const val HOME = "home"; const val GROUPS = "groups"; const val ACTIVITY = "activity"; const val YOU = "you"
    const val GROUP = "group/{id}"; const val ADD = "add?group={group}&expense={expense}"; const val SETTLE = "settle/{group}/{friend}"
    const val INVITE = "invite/{id}"; const val JOIN = "join?link={link}"; const val NOTIFY = "notify"; const val SCAN = "scan/{group}"; const val BILL = "bill/{group}/{expense}"; const val SPEND = "spend"
    fun group(id: String) = "group/$id"
    fun add(group: String? = null, expense: String? = null) = "add?group=${group.orEmpty()}&expense=${expense.orEmpty()}"
    fun settle(group: String, friend: String) = "settle/$group/$friend"
    fun scan(group: String) = "scan/$group"
    fun bill(group: String, expense: String) = "bill/$group/$expense"
    fun invite(id: String) = "invite/$id"
    fun join(link: String? = null) = "join?link=${android.net.Uri.encode(link.orEmpty())}"
}

@Composable
fun TabbyRoot(pendingLink: String?, consumedLink: () -> Unit, locked: Boolean = false, onUnlock: () -> Unit = {}) {
    val vm: AppViewModel = viewModel()
    // Pull what friends added while the app was in the background, each time it comes back.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) { vm.refresh() }
    val profile by vm.profile.collectAsStateWithLifecycle()
    TabbyTheme(profile.theme) {
        val view = androidx.compose.ui.platform.LocalView.current
        val dark = Tabby.c.dark
        androidx.compose.runtime.SideEffect {
            val window = (view.context as android.app.Activity).window
            androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark
            }
        }
        CompositionLocalProvider(LocalHapticsOn provides profile.haptics) {
            val nav = rememberNavController()
            // Fixed once: joining from an invite finishes onboarding mid-flow, and a new start would reset navigation.
            val start = remember { if (profile.onboarded) Routes.HOME else Routes.ONBOARD }
            LaunchedEffect(pendingLink) {
                if (pendingLink != null) { nav.navigate(Routes.join(pendingLink)); consumedLink() }
            }
            val entry by nav.currentBackStackEntryAsState()
            val route = entry?.destination?.route
            val tabs = route in setOf(Routes.HOME, Routes.GROUPS, Routes.ACTIVITY, Routes.YOU)
            Box(Modifier.fillMaxSize().background(Tabby.c.bg)) {
                NavHost(
                    nav, start, Modifier.fillMaxSize().then(if (route == Routes.GROUP) Modifier else Modifier.statusBarsPadding()),
                    enterTransition = { fadeIn(tween(180)) },
                    exitTransition = { fadeOut(tween(120)) },
                    popEnterTransition = { fadeIn(tween(180)) },
                    popExitTransition = { fadeOut(tween(120)) },
                ) {
                    composable(Routes.ONBOARD) { OnboardingScreen(vm, onDone = { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARD) { inclusive = true } } }, onJoin = { nav.navigate(Routes.join()) }) }
                    composable(Routes.HOME) { HomeScreen(vm, nav) }
                    composable(Routes.GROUPS) { GroupsScreen(vm, nav) }
                    composable(Routes.ACTIVITY) { ActivityScreen(vm, nav) }
                    composable(Routes.YOU) { ProfileScreen(vm, nav) }
                    composable(Routes.GROUP) { GroupScreen(vm, nav, it.arguments?.getString("id").orEmpty()) }
                    composable(Routes.SPEND) { com.tabby.app.ui.screens.SpendScreen(vm, nav) }
                    composable(Routes.BILL) { BillScreen(vm, nav, it.arguments?.getString("group").orEmpty(), it.arguments?.getString("expense").orEmpty()) }
                    composable(Routes.SCAN) { ReceiptScreen(vm, nav, it.arguments?.getString("group").orEmpty()) }
                    composable(Routes.ADD) {
                        AddExpenseScreen(vm, nav, it.arguments?.getString("group").orEmpty(), it.arguments?.getString("expense").orEmpty())
                    }
                    composable(Routes.SETTLE) { SettleScreen(vm, nav, it.arguments?.getString("group").orEmpty(), it.arguments?.getString("friend").orEmpty()) }
                    composable(Routes.INVITE) { InviteScreen(vm, nav, it.arguments?.getString("id").orEmpty()) }
                    composable(Routes.JOIN) { JoinScreen(vm, nav, it.arguments?.getString("link").orEmpty()) }
                    composable(Routes.NOTIFY) { NotificationsScreen(vm, nav) }
                }
                AnimatedVisibility(tabs, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    BottomBar(nav, route)
                }
                if (locked) LockScreen(onUnlock)
                else {
                    // One question per visit: notifications once there's a group to hear about, the app lock another time.
                    val groups by vm.groups.collectAsStateWithLifecycle()
                    groups?.let { gs ->
                        val ask = remember(gs.isEmpty()) { gs.isNotEmpty() && android.os.Build.VERSION.SDK_INT >= 33 && !vm.repo.prefs.askedNotify }
                        if (ask) AskNotifications(vm) else LockSuggestion(vm, profile)
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    val c = Tabby.c
    fun go(r: String) { if (route != r) nav.navigate(r) { popUpTo(Routes.HOME) { saveState = true }; launchSingleTop = true; restoreState = true } }
    Column(Modifier.fillMaxWidth().background(c.bg).navigationBarsPadding()) {
        HorizontalDivider(color = c.line)
        Row(Modifier.fillMaxWidth().height(64.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.Top) {
            Tab(Ico.Home, "Home", route == Routes.HOME) { go(Routes.HOME) }
            Tab(Ico.Groups, "Groups", route == Routes.GROUPS) { go(Routes.GROUPS) }
            Box(Modifier.offset(y = (-26).dp).size(58.dp).clip(RoundedCornerShape(22.dp)).background(c.brand).pressable { nav.navigate(Routes.add()) },
                contentAlignment = Alignment.Center) { Icon(Ico.Plus, "Add expense", tint = c.onBrand, modifier = Modifier.size(26.dp)) }
            Tab(Ico.Activity, "Activity", route == Routes.ACTIVITY) { go(Routes.ACTIVITY) }
            Tab(Ico.Person, "You", route == Routes.YOU) { go(Routes.YOU) }
        }
    }
}

@Composable
private fun Tab(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val col = if (on) Tabby.c.ink else Tabby.c.ink2
    Column(Modifier.width(64.dp).pressable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = col, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = col, style = MaterialTheme.typography.labelSmall, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
    }
}

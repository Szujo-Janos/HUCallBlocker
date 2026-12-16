package hu.szujo.hucallblocker

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class Tab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val tabs = listOf(
    Tab("Főoldal", Icons.Filled.Home),
    Tab("Szűrés", Icons.Filled.Tune),
    Tab("Napló", Icons.Filled.History),
    Tab("Opciók", Icons.Filled.Settings)
)

@Composable
internal fun HuApp(
    state: ScreenState,
    enableRole: () -> Unit,
    setEnabled: (Boolean) -> Unit,
    pause: (Int) -> Unit,
    setContacts: (Boolean) -> Unit,
    requestContactsPermission: () -> Unit,
    setCountryAllowed: (String, Boolean) -> Unit,
    addNumber: (String, Boolean) -> Boolean,
    removeNumber: (String, Boolean) -> Unit,
    requestNotifications: () -> Unit,
    openPrivateBlocking: () -> Unit,
    clearCalls: () -> Unit,
    refresh: () -> Unit,
    update: RequiredUpdate
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var profilePage by rememberSaveable { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    BackHandler(profilePage) { profilePage = false }
    LaunchedEffect(state.pauseUntil) {
        if (state.pauseUntil > 0) {
            while (System.currentTimeMillis() < state.pauseUntil) {
                delay(minOf(1000L, (state.pauseUntil - System.currentTimeMillis()).coerceAtLeast(1L)))
            }
            refresh()
        }
    }
    ShieldTheme {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            HomeWaves(foreground, Modifier.matchParentSize())
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = { TopBar(state.active, refresh) },
                bottomBar = {
                    if (!wide) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                NavigationBarItem(
                                    selected = page == index,
                                    onClick = { profilePage = false; page = index },
                                    icon = { Icon(tab.icon, contentDescription = tab.title) },
                                    label = { Text(tab.title, fontSize = 11.sp) },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    if (wide) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(Modifier.height(16.dp))
                            tabs.forEachIndexed { index, tab ->
                                NavigationRailItem(
                                    selected = page == index,
                                    onClick = { profilePage = false; page = index },
                                    icon = { Icon(tab.icon, contentDescription = tab.title) },
                                    label = { Text(tab.title) },
                                    alwaysShowLabel = true,
                                    colors = NavigationRailItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                        }
                    }
                    Crossfade(
                        targetState = if (profilePage) 4 else page,
                        animationSpec = tween(210),
                        label = "képernyőváltás",
                        modifier = Modifier.fillMaxSize().weight(1f)
                    ) { selected ->
                        when (selected) {
                            0 -> HomeScreen(state, enableRole, pause, { setEnabled(true) },
                                { page = 1 }, { page = 3 }, requestNotifications, requestContactsPermission)
                            1 -> FilterScreen(
                                state, setEnabled, setContacts, requestContactsPermission,
                                setCountryAllowed, addNumber, removeNumber, openPrivateBlocking, { profilePage = true }
                            )
                            2 -> LogScreen(state, clearCalls, refresh, addNumber)
                            4 -> ProfilesScreen(refresh) { profilePage = false }
                            else -> OptionsScreen(
                                state, enableRole, requestNotifications,
                                openPrivateBlocking, refresh, { profilePage = true }, update
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar(active: Boolean, refresh: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            )).padding(horizontal = 19.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(47.dp).clip(RoundedCornerShape(15.dp))
                .background(ShieldColors.navy),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(R.drawable.ic_shield), "HU pajzs", Modifier.size(41.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text("HU CALL BLOCKER", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold)
            Text("HÍVÁSVÉDELEM", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
        }
        Box(Modifier.size(9.dp).background(
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            CircleShape
        ))
        Spacer(Modifier.width(5.dp))
        IconButton(onClick = refresh) {
            Icon(Icons.Filled.Refresh, "Állapot frissítése",
                tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

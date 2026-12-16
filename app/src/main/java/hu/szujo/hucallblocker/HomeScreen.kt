package hu.szujo.hucallblocker

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.sin

@Composable
internal fun HomeScreen(state: ScreenState, enableRole: () -> Unit,
    pause: (Int) -> Unit, resume: () -> Unit, openFilter: () -> Unit,
    openOptions: () -> Unit, requestNotifications: () -> Unit, requestContacts: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 580.dp
        val tileWidth = minOf((maxWidth - 40.dp) / 2.64f, 148.dp,
            ((maxHeight - if (compact) 150.dp else 170.dp) / 2.65f).coerceAtLeast(92.dp))
        HomeWaves(foreground, Modifier.matchParentSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProtectionBanner(state, enableRole)
            Row(Modifier.fillMaxWidth().widthIn(max = 480.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricStrip("Összes tiltás", state.statistics.total.toString(), Modifier.weight(1f))
                MetricStrip("Aktív kivétel", (state.allowedCountries.size + state.allowedNumbers.size).toString(), Modifier.weight(1f))
            }
            ProtectionTools(state, pause, resume, enableRole, openFilter, openOptions,
                requestNotifications, requestContacts, tileWidth)
            if (state.active) {
                val animationHeight = (maxHeight - 166.dp - tileWidth * 2.2264f).coerceIn(112.dp, 220.dp)
                DefenseAnimationPanel(foreground, animationHeight)
            }
        }
    }
}

@Composable
private fun MetricStrip(label: String, value: String, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ProtectionBanner(state: ScreenState, enableRole: () -> Unit) {
    val status = when {
        !state.roleAvailable -> "NEM TÁMOGATOTT"
        !state.roleHeld -> "ENGEDÉLY SZÜKSÉGES"
        !state.enabled -> "VÉDELEM SZÜNETEL"
        else -> "VÉDELEM AKTÍV"
    }
    Surface(Modifier.fillMaxWidth().widthIn(max = 480.dp), shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_shield), "HU védelem", Modifier.size(48.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(status, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                Text(if (state.active) "Minden rendben." else if (!state.roleHeld) "Hívásszűrési engedély" else "A szűrés nem aktív.",
                    style = MaterialTheme.typography.bodyMedium)
                if (state.roleAvailable && !state.roleHeld)
                    TextButton(onClick = enableRole, contentPadding = PaddingValues(0.dp)) { Text("Engedélyezés") }
            }
        }
    }
}

@Composable
private fun HomeWaves(active: Boolean, modifier: Modifier) {
    val dark = isSystemInDarkTheme()
    val base = MaterialTheme.colorScheme.background
    val accent = MaterialTheme.colorScheme.primary
    val phase = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            phase.snapTo(0f)
            phase.animateTo(6.283185f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart))
        }
    }
    Canvas(modifier) {
        drawRect(base)
        val t = phase.value
        drawCircle(brush = Brush.radialGradient(listOf(accent.copy(alpha = if (dark) .13f else .09f), Color.Transparent),
            center = Offset(size.width * (.3f + .12f * sin(t)), size.height * .25f),
            radius = size.width * .9f), radius = size.width,
            center = Offset(size.width * (.3f + .12f * sin(t)), size.height * .25f))
        repeat(3) { i ->
            val y = size.height * (.76f + i * .065f)
            val a = size.height * .035f
            val wave = Path().apply {
                moveTo(0f, y + a * sin(t + i))
                cubicTo(size.width * .33f, y - a * 2 * sin(t + i + 1),
                    size.width * .66f, y + a * 2 * sin(t + i + 2), size.width, y + a * sin(t + i + 3))
                lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }
            drawPath(wave, accent.copy(alpha = if (dark) .055f else .045f))
        }
    }
}

@Composable
private fun DefenseAnimationPanel(foreground: Boolean, height: androidx.compose.ui.unit.Dp) {
    val ink = MaterialTheme.colorScheme.primary
    val logoSize = 64.dp
    Box(Modifier.fillMaxWidth().widthIn(max = 480.dp).height(height),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * .34f
            drawCircle(ink.copy(alpha = .07f), radius, center)
            drawCircle(ink.copy(alpha = .18f), radius,
                center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
            drawCircle(ink.copy(alpha = .12f), radius * .75f,
                center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
        }
        if (foreground) CallDefenseAnimation(logoSize = logoSize, modifier = Modifier.matchParentSize())
        Image(painterResource(R.drawable.ic_shield), "HU védelem", Modifier.size(logoSize))
    }
}

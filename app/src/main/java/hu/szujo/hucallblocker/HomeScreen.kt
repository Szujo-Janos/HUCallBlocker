package hu.szujo.hucallblocker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun HomeScreen(state: ScreenState, enableRole: () -> Unit,
    pause: (Int) -> Unit, resume: () -> Unit, openFilter: () -> Unit,
    openOptions: () -> Unit, requestNotifications: () -> Unit, requestContacts: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 750.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = if (compact) 9.dp else 17.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProtectionHero(state, enableRole, compact)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeMetric(
                    "ÖSSZES TILTÁS", state.statistics.total.toString(),
                    Icons.Filled.CallEnd, Modifier.weight(1f)
                )
                HomeMetric(
                    "AKTÍV KIVÉTEL",
                    (state.allowedCountries.size + state.allowedNumbers.size).toString(),
                    Icons.Filled.CheckCircle, Modifier.weight(1f)
                )
            }
            ProtectionTools(state, pause, resume, enableRole, openFilter, openOptions,
                requestNotifications, requestContacts)
            val ruleTitle = if (state.enabled) "Nemzetközi számok szűrése" else "A szűrés szünetel"
            HomeActionTile(Icons.Filled.Security, "Aktív szabály", ruleTitle, Modifier.fillMaxWidth(), openFilter)
            if (state.calls.isNotEmpty()) {
                val latest = state.calls.first()
                val format = remember {
                    SimpleDateFormat("MM. dd.  HH:mm", Locale.forLanguageTag("hu-HU"))
                }
                val countryLabel = remember(latest.number, latest.countryIso) {
                    CountryDialing.label(latest.number, latest.countryIso, withFlag = true)
                }
                HomeActionTile(Icons.Filled.History, "Legutóbbi blokkolás",
                    "$countryLabel · " + format.format(Date(latest.timestamp)), Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ProtectionHero(state: ScreenState, enableRole: () -> Unit, compact: Boolean) {
    val stateLabel = when {
        !state.roleAvailable -> "NEM TÁMOGATOTT"
        !state.roleHeld -> "ENGEDÉLY SZÜKSÉGES"
        !state.enabled -> "SZÜNETEL"
        else -> "VÉDELEM AKTÍV"
    }
    val title = when {
        !state.roleAvailable -> "Nem elérhető"
        !state.roleHeld -> "Kapcsold be a védelmet"
        !state.enabled -> "Védelem szünetel"
        else -> "Minden rendben."
    }
    val hint = when {
        !state.roleAvailable -> "Ez a telefon nem támogatja a hivatalos Android-hívásszűrést."
        !state.roleHeld -> "Engedélyezd a szűrési jogosultságot a telefonodon."
        !state.enabled -> "A beállított szabályok most nem blokkolnak hívásokat."
        else -> "A külföldi hívásokat a beállított szabályok szerint kezeljük."
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(visible, enter = fadeIn(tween(250))) {
        Surface(shape = RoundedCornerShape(29.dp), color = ShieldColors.heroMint) {
            Box(
                Modifier.fillMaxWidth().background(
                    Brush.linearGradient(listOf(ShieldColors.heroPale, ShieldColors.heroMint))
                )
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val radius = size.minDimension * 0.53f
                    val center = androidx.compose.ui.geometry.Offset(size.width * 0.89f, size.height * 0.12f)
                    drawCircle(ShieldColors.heroInk.copy(alpha = 0.06f), radius, center)
                    drawCircle(ShieldColors.heroInk.copy(alpha = 0.12f), radius * 0.63f,
                        center, style = Stroke(width = 1.dp.toPx()))
                }
                Column(
                    Modifier.fillMaxWidth().padding(if (compact) 17.dp else 23.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(
                            if (state.active) ShieldColors.heroInk else ShieldColors.heroWarning, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(stateLabel, fontSize = 11.sp, letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.active) ShieldColors.heroInk else ShieldColors.heroWarning)
                    }
                    Spacer(Modifier.height(if (compact) 3.dp else 8.dp))
                    val fieldSize = if (compact) 88.dp else 112.dp
                    val logoSize = if (compact) 68.dp else 82.dp
                    Box(Modifier.fillMaxWidth().height(fieldSize),
                        contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(fieldSize)) {
                            val center = androidx.compose.ui.geometry.Offset(size.width/2, size.height/2)
                            drawCircle(ShieldColors.heroInk.copy(alpha = 0.06f),
                                size.minDimension * 0.48f, center)
                            drawCircle(ShieldColors.heroInk.copy(alpha = 0.25f),
                                size.minDimension * 0.41f, center,
                                style = Stroke(width = 1.5.dp.toPx()))
                            drawCircle(ShieldColors.heroInk.copy(alpha = 0.15f),
                                size.minDimension * 0.34f, center,
                                style = Stroke(width = 1.dp.toPx()))
                        }
                        if (state.active) {
                            CallDefenseAnimation(
                                logoSize = logoSize,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Image(
                            painterResource(R.drawable.ic_shield), "HU védelem",
                            Modifier.size(logoSize)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = ShieldColors.navy)
                    Spacer(Modifier.height(7.dp))
                    Text(hint, style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF294D45),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (state.roleAvailable && !state.roleHeld) {
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = enableRole,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ShieldColors.heroInk,
                                contentColor = Color.White
                            )
                        ) { Text("Hívásszűrés engedélyezése") }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMetric(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(modifier, shape = tileShape, color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp))
            Text(value, style = MaterialTheme.typography.headlineLarge)
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun HomeActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(icon, null, Modifier.padding(9.dp).size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.weight(1f))
                if (onClick != null) Icon(Icons.Filled.ChevronRight, null, Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val shape = RoundedCornerShape(22.dp)
    val color = MaterialTheme.colorScheme.surface
    if (onClick != null) Surface(onClick = onClick, modifier = modifier, shape = shape,
        color = color, tonalElevation = 2.dp, content = body)
    else Surface(modifier = modifier, shape = shape, color = color, tonalElevation = 2.dp, content = body)
}

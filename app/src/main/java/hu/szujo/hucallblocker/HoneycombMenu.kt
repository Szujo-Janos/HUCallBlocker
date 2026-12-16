package hu.szujo.hucallblocker

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex

internal data class HoneyAction(val icon: ImageVector, val title: String, val detail: String?, val click: (() -> Unit)?)

private object HoneyShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height
        val vertices = listOf(.25f to 0f, .75f to 0f, 1f to .5f, .75f to 1f, .25f to 1f, 0f to .5f)
        val path = Path()
        val r = .09f
        vertices.forEachIndexed { i, v ->
            val prev = vertices[(i + 5) % 6]; val next = vertices[(i + 1) % 6]
            val ax = (v.first + (prev.first-v.first)*r)*w; val ay = (v.second+(prev.second-v.second)*r)*h
            val bx = (v.first + (next.first-v.first)*r)*w; val by = (v.second+(next.second-v.second)*r)*h
            if (i == 0) path.moveTo(ax, ay) else path.lineTo(ax, ay)
            path.quadraticBezierTo(v.first*w, v.second*h, bx, by)
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
internal fun HoneycombMenu(width: Dp, actions: List<HoneyAction>) {
    val h = width * .88f
    // Flat-top hexagons: staggered columns with a little breathing room for press scaling.
    val positions = listOf(1f to 0f, 0f to .5f, 2f to .5f, 0f to 1.53f, 1f to 1.05f, 2f to 1.53f)
    val dx = width * .81f
    val height = h * 2.53f
    Box(Modifier.size(width + dx * 2 + 12.dp, height + 12.dp)) {
        actions.forEachIndexed { i, action ->
            val (x,y) = positions[i]
            HoneyTile(action, Modifier.offset(x = 6.dp + dx*x, y = 6.dp + h*y).size(width,h))
        }
    }
}

@Composable
internal fun HoneyTile(action: HoneyAction, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.10f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "csempe")
    val color by animateColorAsState(if (pressed) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface, label = "csempeszín")
    Surface(
        onClick = { action.click?.invoke() }, enabled = action.click != null, interactionSource = interaction,
        modifier = modifier.zIndex(if (pressed) 2f else 0f).graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (pressed) 8.dp else 2.dp, HoneyShape),
        shape = HoneyShape, color = color,
        contentColor = if (pressed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(action.icon, null, Modifier.size(25.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(5.dp))
            Text(action.title, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, color = if (pressed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
            action.detail?.let { Text(it, fontSize = 11.sp, textAlign = TextAlign.Center, color = if (pressed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface) }
        }
    }
}

@Composable
internal fun HoneyQuickRow(actions: List<HoneyAction>) {
    if (actions.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val available = maxWidth
        val perRow = if (available < 300.dp) 2 else 3
        val tile = minOf((available - 16.dp * (perRow - 1)) / perRow, 144.dp)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            actions.chunked(perRow).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { action -> HoneyTile(action, Modifier.size(tile, tile * .9f)) }
                }
            }
        }
    }
}

package com.tabby.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabby.app.core.Money
import com.tabby.app.ui.theme.Tabby

/** Haptics that respect the user's setting. Tick for small taps, confirm for saves, reject for errors. */
class Haptics(private val view: android.view.View, private val on: Boolean) {
    private fun go(c: Int) { if (on) view.performHapticFeedback(c) }
    fun tick() = go(HapticFeedbackConstants.CLOCK_TICK)
    fun tap() = go(HapticFeedbackConstants.VIRTUAL_KEY)
    fun confirm() = go(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
    fun reject() = go(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    fun heavy() = go(HapticFeedbackConstants.LONG_PRESS)
}
val LocalHapticsOn = staticCompositionLocalOf { true }
@Composable fun rememberHaptics(): Haptics { val v = LocalView.current; val on = LocalHapticsOn.current; return remember(v, on) { Haptics(v, on) } }

/** Springy press feedback used on every tappable surface. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    val h = rememberHaptics()
    return this.scale(s).clickable(src, indication = null, enabled = enabled, role = role) { h.tap(); onClick() }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Tabby.c
    Box(
        modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(50))
            .then(if (primary) Modifier.background(if (enabled) c.brand else c.field) else Modifier.border(1.dp, c.field, RoundedCornerShape(50)))
            .pressable(enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) c.onBrand else c.ink) }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 7.dp),
        color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelMedium.fontFamily)
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Tabby.c
    Text(text,
        Modifier.clip(RoundedCornerShape(50)).then(if (selected) Modifier.background(c.ink) else Modifier.border(1.dp, c.field, RoundedCornerShape(50)))
            .pressable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        color = if (selected) c.bg else c.ink, style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
}

private val tints = listOf(
    Color(0xFFFFEDE4) to Color(0xFFC94F24), Color(0xFFE8EEF9) to Color(0xFF2F4F8F), Color(0xFFEAF4EA) to Color(0xFF2E6B34),
    Color(0xFFF2EDF8) to Color(0xFF5B3F86), Color(0xFFFFF4D6) to Color(0xFF7A5A00),
)
private val darkTints = listOf(
    Color(0xFF3A2218) to Color(0xFFFF8A5C), Color(0xFF1E2738) to Color(0xFF9DB6E8), Color(0xFF1F3021) to Color(0xFF8FCB95),
    Color(0xFF2A2236) to Color(0xFFC4ADE6), Color(0xFF332A12) to Color(0xFFE9C46A),
)
fun initials(name: String) = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
    if (p.size >= 2) "${p[0][0]}${p[1][0]}" else name.trim().take(2)
}.uppercase().ifBlank { "?" }

@Composable
fun Avatar(name: String, key: String = name, size: Dp = 44.dp, radius: Dp = 16.dp) {
    val (bg, fg) = (if (Tabby.c.dark) darkTints else tints)[(key.hashCode() and 0x7fffffff) % tints.size]
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(bg), contentAlignment = Alignment.Center) {
        Text(initials(name), color = fg, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.34f).sp, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

/** "+₹1,200" in green when owed, "−₹900" in orange when owing, never colour alone. */
@Composable
fun NetAmount(net: Long, modifier: Modifier = Modifier, settledText: String = "settled") {
    val c = Tabby.c
    when {
        net > 0 -> Text("+" + Money.format(net, true), modifier, color = c.owed, style = MaterialTheme.typography.titleMedium)
        net < 0 -> Text(Money.format(net, true), modifier, color = c.owe, style = MaterialTheme.typography.titleMedium)
        else -> Text(settledText, modifier, color = c.ink2, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun IconTile(icon: ImageVector, label: String, onClick: () -> Unit, bg: Color = Tabby.c.card) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(bg).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = Tabby.c.ink, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun TopBar(title: String, sub: String? = null, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Tabby.c.ink)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = Tabby.c.ink2)
        }
        actions()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Tabby.c.ink2)

/** The Tabby cat head, drawn so it scales crisply anywhere. */
@Composable
fun CatMark(modifier: Modifier = Modifier, face: Color = Color(0xFFFFF8F3), stripes: Color = Color(0xFFF2683C), eyes: Color = Color(0xFF1C1B1A), tile: Color? = Color(0xFFF2683C)) {
    Canvas(modifier) {
        val k = size.minDimension / 64f
        if (tile != null) drawRoundRect(tile, cornerRadius = androidx.compose.ui.geometry.CornerRadius(18 * k))
        val head = Path().apply {
            moveTo(16 * k, 46 * k); lineTo(16 * k, 21 * k); lineTo(25.5f * k, 29 * k); lineTo(38.5f * k, 29 * k); lineTo(48 * k, 21 * k)
            lineTo(48 * k, 46 * k); quadraticTo(48 * k, 52 * k, 42 * k, 52 * k); lineTo(22 * k, 52 * k); quadraticTo(16 * k, 52 * k, 16 * k, 46 * k); close()
        }
        drawPath(head, face)
        listOf(28f to 31.5f, 32f to 30.5f, 36f to 31.5f).forEachIndexed { i, (x, y) ->
            drawLine(stripes, Offset(x * k, y * k), Offset(x * k, (y + if (i == 1) 4.5f else 3.5f) * k), 2.4f * k, StrokeCap.Round)
        }
        drawCircle(eyes, 2.6f * k, Offset(26 * k, 40 * k)); drawCircle(eyes, 2.6f * k, Offset(38 * k, 40 * k))
        drawPath(Path().apply { moveTo(30.2f * k, 44.5f * k); lineTo(33.8f * k, 44.5f * k); lineTo(32 * k, 46.4f * k); close() }, stripes)
    }
}

@Composable
fun Toggle(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val c = Tabby.c
    val x by animateFloatAsState(if (on) 1f else 0f, spring(Spring.DampingRatioMediumBouncy), label = "toggle")
    val h = rememberHaptics()
    Box(Modifier.width(52.dp).height(32.dp).clip(CircleShape).background(if (on) c.brand else c.field)
        .clickable(role = Role.Switch, onClickLabel = label) { h.tick(); onChange(!on) }.padding(3.dp)) {
        Box(Modifier.padding(start = (20 * x).dp).size(26.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CatMark(Modifier.size(72.dp), face = Tabby.c.brand, stripes = Tabby.c.brandSoft, tile = null)
        Text(title, style = MaterialTheme.typography.titleLarge, color = Tabby.c.ink, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Tabby.c.ink2, textAlign = TextAlign.Center)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, bg: Color = Tabby.c.card, radius: Dp = 24.dp, border: BorderStroke? = null, content: @Composable () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(bg).then(if (border != null) Modifier.border(border, RoundedCornerShape(radius)) else Modifier)) { content() }
}

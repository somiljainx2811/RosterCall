package com.somil.rostercall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon

// Nexus Gallery / DailyFin palette, plus a light variant (the desktop app also has light and dark).
class Pal(val bg: Color, val surface: Color, val soft: Color, val muted: Color, val text: Color, val dark: Boolean)

val DarkPal = Pal(Color(0xFF0F1713), Color(0xFF1A251F), Color(0xFF24392C), Color(0xFF93A496), Color(0xFFE8F0E9), true)
val LightPal = Pal(Color(0xFFF3F7F3), Color(0xFFFFFFFF), Color(0xFFDDE9DF), Color(0xFF5E7064), Color(0xFF16201A), false)
val LocalPal = staticCompositionLocalOf { DarkPal }

val Accents = listOf(Color(0xFF7FCB9B), Color(0xFF7F9BFF), Color(0xFFF58CB4), Color(0xFFF7B84B), Color(0xFF52C7E6), Color(0xFFB591F5))
val Bad = Color(0xFFF5606B)

fun scheme(accent: Color, p: Pal): ColorScheme {
    val onAccent = Color(0xFF0F1713)
    return if (p.dark)
        darkColorScheme(primary = accent, onPrimary = onAccent, background = p.bg, surface = p.bg, surfaceVariant = p.soft,
            secondaryContainer = p.soft, onSecondaryContainer = p.text, onBackground = p.text, onSurface = p.text, onSurfaceVariant = p.muted)
    else
        lightColorScheme(primary = accent, onPrimary = onAccent, background = p.bg, surface = p.bg, surfaceVariant = p.soft,
            secondaryContainer = p.soft, onSecondaryContainer = p.text, onBackground = p.text, onSurface = p.text, onSurfaceVariant = p.muted)
}

fun mix(a: Color, b: Color, f: Float) = lerp(a, b, f.coerceIn(0f, 1f))

@Composable fun muted(): Color = LocalPal.current.muted
@Composable fun soft(): Color = LocalPal.current.soft
@Composable fun surface1(): Color = LocalPal.current.surface

/** Accent colour that stays readable as text on both themes. */
@Composable fun ink(): Color {
    val a = MaterialTheme.colorScheme.primary
    return if (LocalPal.current.dark) a else mix(a, Color.Black, 0.5f)
}

@Composable fun T(s: String, size: Int = 13, color: Color = Color.Unspecified, bold: Boolean = false, m: Modifier = Modifier, mono: Boolean = false) =
    Text(s, m, color = color, fontSize = size.sp, lineHeight = (size * 1.35f).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontFamily = if (mono) FontFamily.Monospace else null)

@Composable fun Panel(m: Modifier = Modifier, color: Color = surface1(), content: @Composable ColumnScope.() -> Unit) =
    Column(m.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(color).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@Composable fun Bar(title: String, sub: String? = null, back: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) { T(title, 22, bold = true); if (sub != null) T(sub, 12, muted()) }
        actions()
    }
}

@Composable fun Tile(title: String, sub: String, icon: ImageVector, m: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val bg = if (primary) accent else surface1()
    val fg = if (primary) Color(0xFF0F1713) else Color.Unspecified
    Column(m.clip(RoundedCornerShape(18.dp)).background(bg).clickable(onClick = onClick).padding(16.dp).heightIn(min = 96.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, Modifier.size(26.dp), if (primary) fg else ink())
        T(title, 16, fg, true)
        T(sub, 12, if (primary) Color(0xFF2B4636) else muted())
    }
}

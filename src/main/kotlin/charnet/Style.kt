package charnet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- Typography

/** Font used for every title, button label and timer. Swap this one line to restyle the whole app. */
val TitleFont: FontFamily = FontFamily.Serif

fun appTypography(): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        displayMedium = base.displayMedium.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        displaySmall = base.displaySmall.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        headlineLarge = base.headlineLarge.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        headlineMedium = base.headlineMedium.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        headlineSmall = base.headlineSmall.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        titleLarge = base.titleLarge.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        titleMedium = base.titleMedium.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black),
        titleSmall = base.titleSmall.copy(fontFamily = TitleFont, fontWeight = FontWeight.Black)
    )
}

// ---------------------------------------------------------------- Palette

val TAN = Color(0xFFD9BC94)
val BROWN = Color(0xFF3E2C2C)
val PAPER = Color(0xFFF1ECE6)
val CREAM = Color(0xFFFDF6E9)
val ROSE = Color(0xFFE9B7A8)
val ROSE_SOFT = Color(0xFFF7E1D8)

// Bullet-journal page: warm oat paper, brown dot grid, slightly darker edges.
private val JOURNAL_PAPER = Color(0xFFF0E6D0)
private val JOURNAL_EDGE = Color(0xFFC9AE82)
private val JOURNAL_DOT = Color(0xFF5A4030)

// ---------------------------------------------------------------- Backdrop

/** Dot-grid page like a bullet journal: oat-coloured paper, soft vignette, evenly spaced dots. */
@Composable
fun JournalBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(JOURNAL_PAPER)
            .drawWithCache {
                val step = 22.dp.toPx()
                val radius = 1.2.dp.toPx()
                val margin = step * 0.75f
                val vignette = Brush.radialGradient(
                    colors = listOf(Color.Transparent, JOURNAL_EDGE.copy(alpha = 0.22f)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.maxDimension * 0.78f
                )
                val dot = JOURNAL_DOT.copy(alpha = 0.22f)
                onDrawBehind {
                    drawRect(vignette)
                    var y = margin
                    while (y < size.height) {
                        var x = margin
                        while (x < size.width) {
                            drawCircle(dot, radius, Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
            }
    )
}

// ---------------------------------------------------------------- UI helpers

@Composable
fun DarkButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BROWN, contentColor = TAN,
            disabledContainerColor = DISABLED_BG, disabledContentColor = DISABLED_FG
        )
    ) { Text(text, fontFamily = TitleFont, fontWeight = FontWeight.Black, maxLines = 1) }
}

@Composable
fun SoftButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.35f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = CREAM, contentColor = BROWN,
            disabledContainerColor = DISABLED_BG, disabledContentColor = DISABLED_FG
        )
    ) { Text(text, fontFamily = TitleFont, fontWeight = FontWeight.Black, maxLines = 1) }
}

@Composable
fun MiniButton(text: String, bg: Color = BROWN, fg: Color = TAN, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = fg, fontSize = 11.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, maxLines = 1) }
}

/** Flat, solid colors for disabled controls (no transparency, so no muddy shadows). */
val DISABLED_BG = Color(0xFFE6D5B8)
val DISABLED_FG = Color(0xFF3E2C2C).copy(alpha = 0.4f)

@Composable
fun RoundIconButton(icon: IconKind, bg: Color = BROWN, tint: Color = TAN, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp)
            .then(if (enabled) Modifier.shadow(3.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(if (enabled) bg else DISABLED_BG)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) { Glyph(icon, if (enabled) tint else DISABLED_FG, 20.dp) }
}

@Composable
fun MiniIconButton(icon: IconKind, bg: Color = BROWN, tint: Color = TAN, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) { Glyph(icon, tint, 14.dp) }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = CREAM,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = color,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.16f))
    ) { Column(content = content) }
}

@Composable
fun PointsPill(points: Int) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = CREAM,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.2f))
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(IconKind.Paw, PAW_YELLOW, 18.dp)
            Spacer(Modifier.width(6.dp))
            Text("$points", fontWeight = FontWeight.ExtraBold, color = BROWN, fontSize = 14.sp)
        }
    }
}

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, backIcon: IconKind = IconKind.Home, trailing: @Composable RowScope.() -> Unit = {}) {
    Box(Modifier.fillMaxWidth().height(44.dp)) {
        if (onBack != null) Box(Modifier.align(Alignment.CenterStart)) { RoundIconButton(backIcon, onClick = onBack) }
        Text(
            title, Modifier.align(Alignment.Center),
            fontSize = 22.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN
        )
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

fun fmt(s: Int) = "%02d : %02d".format(s / 60, s % 60)
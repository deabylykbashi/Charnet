package charnet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Vector icons drawn with Canvas on a 24 x 24 grid (no emoji, no extra dependencies). */
/** Colour used for the paw that stands in for points. */
val PAW_YELLOW = Color(0xFFF2B51F)

enum class IconKind { Home, Cart, Chart, Trash, Plus, Minus, Close, Back, ChevronDown, ChevronRight, ChevronLeft, Paw }

@Composable
fun Glyph(kind: IconKind, tint: Color = BROWN, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        val k = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun o(x: Float, y: Float) = Offset(x * k, y * k)

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, o(x1, y1), o(x2, y2), strokeWidth = 2f * k, cap = StrokeCap.Round)

        fun poly(vararg pts: Pair<Float, Float>) {
            val path = Path()
            pts.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(p.first * k, p.second * k) else path.lineTo(p.first * k, p.second * k)
            }
            drawPath(path, tint, style = stroke)
        }

        when (kind) {
            IconKind.Home -> {
                poly(3f to 11f, 12f to 3f, 21f to 11f)
                poly(5f to 10f, 5f to 20f, 10f to 20f, 10f to 14f, 14f to 14f, 14f to 20f, 19f to 20f, 19f to 10f)
            }
            IconKind.Cart -> {
                poly(2f to 4f, 5f to 4f, 7.5f to 16f, 18.5f to 16f, 21f to 7f, 6f to 7f)
                drawCircle(tint, 1.8f * k, o(9f, 20f))
                drawCircle(tint, 1.8f * k, o(17f, 20f))
            }
            IconKind.Chart -> {
                val r = CornerRadius(1f * k)
                drawRoundRect(tint, o(4f, 13f), Size(4f * k, 7f * k), r)
                drawRoundRect(tint, o(10f, 8f), Size(4f * k, 12f * k), r)
                drawRoundRect(tint, o(16f, 4f), Size(4f * k, 16f * k), r)
            }
            IconKind.Trash -> {
                line(4f, 7f, 20f, 7f)
                poly(9f to 7f, 9f to 4f, 15f to 4f, 15f to 7f)
                poly(6f to 7f, 7f to 20f, 17f to 20f, 18f to 7f)
                line(10f, 11f, 10f, 16f)
                line(14f, 11f, 14f, 16f)
            }
            IconKind.Plus -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
            IconKind.Minus -> line(5f, 12f, 19f, 12f)
            IconKind.Close -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }
            IconKind.Back -> {
                line(19f, 12f, 5f, 12f)
                poly(11f to 6f, 5f to 12f, 11f to 18f)
            }
            IconKind.ChevronDown -> poly(6f to 9f, 12f to 15f, 18f to 9f)
            IconKind.ChevronRight -> poly(9f to 6f, 15f to 12f, 9f to 18f)
            IconKind.ChevronLeft -> poly(15f to 6f, 9f to 12f, 15f to 18f)
            IconKind.Paw -> {
                // Four tilted toes and a rounded pad, filled.
                fun toe(cx: Float, cy: Float, deg: Float) =
                    rotate(deg, o(cx, cy)) {
                        drawOval(tint, o(cx - 2f, cy - 2.7f), Size(4f * k, 5.4f * k))
                    }
                toe(4.6f, 12f, -30f)
                toe(8.8f, 6.6f, -12f)
                toe(15.2f, 6.6f, 12f)
                toe(19.4f, 12f, 30f)
                val pad = Path()
                pad.moveTo(12f * k, 11.5f * k)
                pad.cubicTo(14.6f * k, 11.5f * k, 18.4f * k, 14.8f * k, 18.4f * k, 17.6f * k)
                pad.cubicTo(18.4f * k, 20.2f * k, 15.6f * k, 20.6f * k, 14f * k, 19.8f * k)
                pad.cubicTo(13f * k, 19.4f * k, 11f * k, 19.4f * k, 10f * k, 19.8f * k)
                pad.cubicTo(8.4f * k, 20.6f * k, 5.6f * k, 20.2f * k, 5.6f * k, 17.6f * k)
                pad.cubicTo(5.6f * k, 14.8f * k, 9.4f * k, 11.5f * k, 12f * k, 11.5f * k)
                pad.close()
                drawPath(pad, tint)
            }
        }
    }
}
package com.notxgamer.camerax.ui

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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

enum class Ic { FLASH, FLASH_AUTO, FLASH_OFF, TIMER, FILTER, BEAUTY, SETTINGS, FLIP, GALLERY, PRO, AI, CLOSE, BACK, TRASH, CHEV_UP, CHEV_DOWN, CHECK, DOWNLOAD, PASTE, LINK, BLUR, ROTATE }

@Composable
fun AppIcon(ic: Ic, tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val st = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        fun poly(close: Boolean, vararg p: Pair<Float, Float>) = Path().apply {
            moveTo(p[0].first * u, p[0].second * u)
            for (i in 1 until p.size) lineTo(p[i].first * u, p[i].second * u)
            if (close) close()
        }
        fun bolt() = poly(true, 13.5f to 2f, 5f to 13.5f, 11f to 13.5f, 10f to 22f, 19f to 10f, 13f to 10f)
        fun star(cx: Float, cy: Float, r: Float) = poly(true, cx to cy - r, cx + r * 0.22f to cy - r * 0.22f, cx + r to cy, cx + r * 0.22f to cy + r * 0.22f,
            cx to cy + r, cx - r * 0.22f to cy + r * 0.22f, cx - r to cy, cx - r * 0.22f to cy - r * 0.22f)
        when (ic) {
            Ic.FLASH -> drawPath(bolt(), tint)
            Ic.FLASH_AUTO -> {
                drawPath(Path().apply { addPath(bolt()) }, tint)
                drawPath(poly(false, 16f to 8f, 18f to 3f, 20f to 8f), tint, style = Stroke(1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(tint, o(16.8f, 6.3f), o(19.2f, 6.3f), 1.6f * u, StrokeCap.Round)
            }
            Ic.FLASH_OFF -> { drawPath(bolt(), tint, alpha = 0.9f); drawLine(tint, o(3f, 3f), o(21f, 21f), 2f * u, StrokeCap.Round) }
            Ic.TIMER -> {
                drawCircle(tint, 8f * u, o(12f, 13.5f), style = st)
                drawLine(tint, o(12f, 13.5f), o(12f, 9.5f), 2f * u, StrokeCap.Round)
                drawLine(tint, o(9.5f, 2.5f), o(14.5f, 2.5f), 2f * u, StrokeCap.Round)
            }
            Ic.FILTER -> {
                drawCircle(tint, 5.2f * u, o(9f, 9.5f), style = st); drawCircle(tint, 5.2f * u, o(15f, 9.5f), style = st)
                drawCircle(tint, 5.2f * u, o(12f, 15f), style = st)
            }
            Ic.BEAUTY -> {
                drawCircle(tint, 8f * u, o(11f, 13f), style = st)
                drawCircle(tint, 1.1f * u, o(8f, 11.5f)); drawCircle(tint, 1.1f * u, o(14f, 11.5f))
                drawArc(tint, 25f, 130f, false, o(7.5f, 10f), Size(7f * u, 6f * u), style = Stroke(1.8f * u, cap = StrokeCap.Round))
                drawPath(star(19.5f, 4.5f, 3.2f), tint)
            }
            Ic.SETTINGS -> {
                drawCircle(tint, 3f * u, o(12f, 12f), style = st); drawCircle(tint, 7f * u, o(12f, 12f), style = st)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    drawLine(tint, o(12f + 7f * cos(a).toFloat(), 12f + 7f * sin(a).toFloat()), o(12f + 10f * cos(a).toFloat(), 12f + 10f * sin(a).toFloat()), 2.4f * u, StrokeCap.Round)
                }
            }
            Ic.FLIP -> {
                drawArc(tint, 200f, 120f, false, o(4f, 4f), Size(16f * u, 16f * u), style = st)
                drawArc(tint, 20f, 120f, false, o(4f, 4f), Size(16f * u, 16f * u), style = st)
                drawPath(poly(false, 18.6f to 3.2f, 18.1f to 6.9f, 14.6f to 5.8f), tint, style = st)
                drawPath(poly(false, 5.4f to 20.8f, 5.9f to 17.1f, 9.4f to 18.2f), tint, style = st)
            }
            Ic.GALLERY -> {
                drawRoundRect(tint, o(3f, 5f), Size(18f * u, 14f * u), CornerRadius(3f * u), style = st)
                drawPath(poly(false, 3f to 16f, 9f to 11f, 13f to 15f, 16f to 12f, 21f to 17f), tint, style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(tint, 1.5f * u, o(16.5f, 9f))
            }
            Ic.PRO -> {
                listOf(6f to 14f, 12f to 8f, 18f to 16f).forEach { (x, y) ->
                    drawLine(tint, o(x, 4f), o(x, 20f), 2f * u, StrokeCap.Round); drawCircle(tint, 2.6f * u, o(x, y))
                }
            }
            Ic.AI -> { drawPath(star(10f, 13f, 9f), tint); drawPath(star(19f, 5f, 3.6f), tint) }
            Ic.BLUR -> {
                drawCircle(tint, 4.2f * u, o(12f, 12f), style = st)
                drawCircle(tint, 9f * u, o(12f, 12f), style = Stroke(1.6f * u, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.5f * u, 2.5f * u))))
            }
            Ic.ROTATE -> {
                drawArc(tint, 40f, 270f, false, o(5f, 5f), Size(14f * u, 14f * u), style = st)
                drawPath(poly(false, 16f to 3f, 19.5f to 6.5f, 15.5f to 8f), tint, style = st)
            }
            Ic.CLOSE -> { drawLine(tint, o(6f, 6f), o(18f, 18f), 2.2f * u, StrokeCap.Round); drawLine(tint, o(18f, 6f), o(6f, 18f), 2.2f * u, StrokeCap.Round) }
            Ic.BACK -> drawPath(poly(false, 15f to 5f, 8f to 12f, 15f to 19f), tint, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            Ic.TRASH -> {
                drawLine(tint, o(4f, 7f), o(20f, 7f), 2f * u, StrokeCap.Round); drawLine(tint, o(9f, 4f), o(15f, 4f), 2f * u, StrokeCap.Round)
                drawRoundRect(tint, o(6f, 7f), Size(12f * u, 14f * u), CornerRadius(2f * u), style = st)
            }
            Ic.CHEV_UP -> drawPath(poly(false, 6f to 15f, 12f to 9f, 18f to 15f), tint, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            Ic.CHEV_DOWN -> drawPath(poly(false, 6f to 9f, 12f to 15f, 18f to 9f), tint, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            Ic.CHECK -> drawPath(poly(false, 5f to 12.5f, 10f to 17.5f, 19f to 7.5f), tint, style = Stroke(2.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            Ic.DOWNLOAD -> {
                drawLine(tint, o(12f, 4f), o(12f, 16f), 2.2f * u, StrokeCap.Round)
                drawPath(poly(false, 7f to 11f, 12f to 16f, 17f to 11f), tint, style = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(tint, o(5f, 20f), o(19f, 20f), 2.2f * u, StrokeCap.Round)
            }
            Ic.PASTE -> {
                drawRoundRect(tint, o(6f, 5f), Size(12f * u, 16f * u), CornerRadius(2.5f * u), style = st)
                drawRoundRect(tint, o(9f, 3f), Size(6f * u, 4f * u), CornerRadius(1.5f * u), style = st)
            }
            Ic.LINK -> {
                drawRoundRect(tint, o(4f, 8f), Size(11f * u, 12f * u), CornerRadius(2.5f * u), style = st)
                drawPath(poly(false, 14f to 4f, 20f to 4f, 20f to 10f), tint, style = st)
                drawLine(tint, o(20f, 4f), o(11f, 13f), 2f * u, StrokeCap.Round)
            }
        }
    }
}

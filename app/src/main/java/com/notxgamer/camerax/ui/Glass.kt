package com.notxgamer.camerax.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalLight = compositionLocalOf { false }
val Accent = Color(0xFFFFD60A)

@Composable
fun fg(): Color = if (LocalLight.current) Color.Black else Color.White

@Composable
fun accent(): Color = if (LocalLight.current) Color(0xFFFF9F0A) else Accent

fun Modifier.glass(shape: Shape = CircleShape, active: Boolean = false, strong: Boolean = false): Modifier = composed {
    val light = LocalLight.current
    val fill = when {
        light -> Color.White.copy(alpha = if (active || strong) 0.85f else 0.55f)
        strong -> Color.Black.copy(alpha = 0.62f)
        active -> Color.White.copy(alpha = 0.34f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val line = if (light) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.32f)
    this.clip(shape).background(fill, shape).border(BorderStroke(1.dp, line), shape)
}

@Composable
fun GlassButton(label: String, size: Dp = 44.dp, active: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(size).glass(CircleShape, active).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) accent() else fg(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun GlassPill(label: String, active: Boolean, dim: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier.glass(androidx.compose.foundation.shape.RoundedCornerShape(50), active).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = (if (active) accent() else fg()).copy(alpha = if (dim) 0.45f else 1f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

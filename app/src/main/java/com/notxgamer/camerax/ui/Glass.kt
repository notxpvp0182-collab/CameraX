package com.notxgamer.camerax.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val GlassFill = Color.White.copy(alpha = 0.16f)
val GlassFillActive = Color.White.copy(alpha = 0.34f)
val GlassBorder = Color.White.copy(alpha = 0.32f)

fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape = CircleShape, active: Boolean = false): Modifier =
    this.clip(shape)
        .background(if (active) GlassFillActive else GlassFill, shape)
        .border(BorderStroke(1.dp, GlassBorder), shape)

@Composable
fun GlassButton(
    label: String,
    size: Dp = 48.dp,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.size(size).glass(CircleShape, active).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun GlassPill(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .glass(RoundedCornerShape(50), active)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (active) Color(0xFFFFD60A) else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

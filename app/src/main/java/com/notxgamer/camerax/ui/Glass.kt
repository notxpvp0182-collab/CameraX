package com.notxgamer.camerax.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalLight = compositionLocalOf { false }
val IosYellow = Color(0xFFFFD60A)

@Composable
fun fg(): Color = if (LocalLight.current) Color.Black else Color.White

@Composable
fun accent(): Color = if (LocalLight.current) Color(0xFFFF9F0A) else IosYellow

/** Liquid-glass surface: translucent gradient fill + specular rim light. */
fun Modifier.glass(shape: Shape = CircleShape, active: Boolean = false, strong: Boolean = false): Modifier = composed {
    val light = LocalLight.current
    val fill = when {
        light -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.82f), Color.White.copy(alpha = 0.55f)))
        strong -> Brush.verticalGradient(listOf(Color(0xD92C2C30), Color(0xD9141416)))
        active -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.20f)))
        else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.08f)))
    }
    val rim = if (light) Brush.linearGradient(listOf(Color.White, Color.Black.copy(alpha = 0.08f), Color.White))
    else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.38f)))
    this.clip(shape).background(fill, shape).border(BorderStroke(1.dp, rim), shape)
}

/** Springy press animation like iOS controls. */
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "bounce")
    this.graphicsLayer { scaleX = s; scaleY = s }.clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun GlassIconButton(ic: Ic, size: Dp = 44.dp, active: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(size).glass(CircleShape, active).bounceClick(onClick = onClick), contentAlignment = Alignment.Center) {
        AppIcon(ic, if (active) accent() else fg(), size * 0.5f)
    }
}

@Composable
fun GlassButton(label: String, size: Dp = 44.dp, active: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(size).glass(CircleShape, active).bounceClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = if (active) accent() else fg(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun GlassPill(label: String, active: Boolean, dim: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.glass(RoundedCornerShape(50), active).bounceClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            label,
            color = (if (active) accent() else fg()).copy(alpha = if (dim) 0.45f else 1f),
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

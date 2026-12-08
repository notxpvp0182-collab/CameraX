package com.notxgamer.camerax.ui

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notxgamer.camerax.AiAdjust
import com.notxgamer.camerax.AiClient
import com.notxgamer.camerax.AiKeys
import com.notxgamer.camerax.AppSettings
import com.notxgamer.camerax.FilterLib
import com.notxgamer.camerax.Lenses
import com.notxgamer.camerax.PostParams
import com.notxgamer.camerax.applyMatrixBitmap
import com.notxgamer.camerax.decodeOriented
import com.notxgamer.camerax.jpegForAi
import com.notxgamer.camerax.processBitmap
import com.notxgamer.camerax.saveBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Photo editor: iOS-style filters, AR lenses, adjustments, beauty, portrait blur, rotate/flip and AI enhance. */
@Composable
fun EditScreen(uri: Uri, onClose: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { AppSettings(ctx) }
    val keys = remember { AiKeys(ctx) }
    var small by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var lens by remember { mutableIntStateOf(0) }
    var bright by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var sat by remember { mutableFloatStateOf(1f) }
    var warmth by remember { mutableFloatStateOf(0f) }
    var shadows by remember { mutableFloatStateOf(0f) }
    var highlights by remember { mutableFloatStateOf(0f) }
    var sharpen by remember { mutableFloatStateOf(0f) }
    var beauty by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0.7f) }
    var portrait by remember { mutableStateOf(false) }
    var blur by remember { mutableFloatStateOf(0.7f) }
    var rotate by remember { mutableIntStateOf(0) }
    var flip by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(false) }
    var ai by remember { mutableStateOf<AiAdjust?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun params(maxSide: Int) = PostParams(
        filter = filter, brightness = bright, contrast = contrast, saturation = sat, lut = null,
        beauty = beauty, beautyLevel = level, rollDeg = null, night = false, maxSide = maxSide,
        portraitBlur = if (portrait) blur else null, autoEnhance = auto, ai = ai, aiStrength = settings.aiStrength,
        jpegQuality = 95, lens = lens, warmth = warmth, shadows = shadows, highlights = highlights, sharpen = sharpen,
        rotate = rotate, flipH = flip
    )

    LaunchedEffect(uri) { small = withContext(Dispatchers.IO) { decodeOriented({ ctx.contentResolver.openInputStream(uri) }, 1080) } }
    LaunchedEffect(small, filter, lens, bright, contrast, sat, warmth, shadows, highlights, sharpen, beauty, level, portrait, blur, rotate, flip, auto, ai) {
        val s = small ?: return@LaunchedEffect
        delay(220)
        working = true
        preview = withContext(Dispatchers.Default) {
            runCatching { processBitmap(s.copy(Bitmap.Config.ARGB_8888, true), params(1080)).asImageBitmap() }.getOrNull()
        }
        working = false
    }
    val thumbs by produceState<List<ImageBitmap>>(emptyList(), small) {
        val s = small ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val t = Bitmap.createScaledBitmap(s, 96, (96f * s.height / s.width).toInt().coerceAtLeast(1), true)
            FilterLib.names.indices.map { applyMatrixBitmap(t, FilterLib.preset(it)).asImageBitmap() }
        }
    }

    fun save() {
        scope.launch {
            saving = true
            val ok = withContext(Dispatchers.Default) {
                try {
                    val full = decodeOriented({ ctx.contentResolver.openInputStream(uri) }, settings.maxProcessSide) ?: return@withContext false
                    val out = processBitmap(full, params(settings.maxProcessSide))
                    val saved = saveBitmap(ctx, out, "Pictures/CameraX", "EDIT_${System.currentTimeMillis()}", 95)
                    if (out !== full) full.recycle()
                    out.recycle()
                    saved != null
                } catch (t: Throwable) { false }
            }
            saving = false
            Toast.makeText(ctx, if (ok) "Saved as a new copy" else "Save failed", Toast.LENGTH_SHORT).show()
            if (ok) onSaved()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        preview?.let { Image(it, null, Modifier.fillMaxSize().padding(top = 70.dp, bottom = 250.dp), contentScale = ContentScale.Fit) }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Ic.BACK) { onClose() }
            Text(if (working) "Updating…" else "Edit", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            GlassPill(if (saving) "Saving…" else "Save", true) { if (!saving) save() }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(10.dp)
                .glass(RoundedCornerShape(28.dp), strong = true).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(listOf("Filters", "Lenses", "Adjust", "Beauty", "Portrait", "Rotate", "AI")) { i, n -> GlassPill(n, tab == i) { tab = i } }
            }
            when (tab) {
                0 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(FilterLib.names) { i, n ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bounceClick { filter = i }) {
                            Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).border(if (filter == i) 2.dp else 0.dp, IosYellow, RoundedCornerShape(14.dp))) {
                                thumbs.getOrNull(i)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            }
                            Text(n, color = if (filter == i) IosYellow else Color.White, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                1 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Box(Modifier.size(56.dp).glass(CircleShape, lens == 0).bounceClick { lens = 0 }, contentAlignment = Alignment.Center) { Text("None", color = Color.White, fontSize = 11.sp) }
                    }
                    itemsIndexed(Lenses.names) { i, n ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bounceClick { lens = i + 1 }) {
                            Box(Modifier.size(56.dp).glass(CircleShape, lens == i + 1), contentAlignment = Alignment.Center) { Text(Lenses.emoji[i], fontSize = 24.sp) }
                            Text(n, color = if (lens == i + 1) IosYellow else Color.White, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                2 -> Column {
                    SliderRow("Brightness", bright, -0.5f..0.5f, "%.2f".format(bright)) { bright = it }
                    SliderRow("Contrast", contrast, 0.5f..1.5f, "%.2f".format(contrast)) { contrast = it }
                    SliderRow("Saturation", sat, 0f..2f, "%.2f".format(sat)) { sat = it }
                    SliderRow("Warmth", warmth, -1f..1f, "%.2f".format(warmth)) { warmth = it }
                    SliderRow("Shadows", shadows, 0f..1f, "%.2f".format(shadows)) { shadows = it }
                    SliderRow("Highlights", highlights, 0f..1f, "%.2f".format(highlights)) { highlights = it }
                    SliderRow("Sharpen", sharpen, 0f..0.8f, "%.2f".format(sharpen)) { sharpen = it }
                }
                3 -> Column {
                    ToggleRow("Beauty", beauty) { beauty = it }
                    SliderRow("Intensity", level, 0f..1f, "${(level * 100).toInt()}%") { level = it }
                }
                4 -> Column {
                    ToggleRow("Background blur", portrait) { portrait = it }
                    SliderRow("Blur strength", blur, 0.1f..1f, "${(blur * 100).toInt()}%") { blur = it }
                }
                5 -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(Ic.ROTATE, 52.dp) { rotate = (rotate + 3) % 4 }
                    GlassIconButton(Ic.FLIP, 52.dp, flip) { flip = !flip }
                    GlassPill("Reset", false) { rotate = 0; flip = false }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleRow("Auto enhance", auto) { auto = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill(if (ai != null) "AI applied" else "AI enhance", ai != null) {
                            val p = keys.connected().firstOrNull()
                            if (p == null) Toast.makeText(ctx, "Connect an AI provider in Settings > AI", Toast.LENGTH_LONG).show()
                            else scope.launch {
                                Toast.makeText(ctx, "AI is analyzing…", Toast.LENGTH_SHORT).show()
                                val jpg = withContext(Dispatchers.Default) { jpegForAi(ctx, uri) }
                                val r = if (jpg != null) AiClient.analyze(p, keys.keys[p].orEmpty(), keys.models[p].orEmpty(), jpg) else null
                                if (r != null) { ai = r; auto = true } else Toast.makeText(ctx, "AI unavailable", Toast.LENGTH_SHORT).show()
                            }
                        }
                        GlassPill("Reset all", false) {
                            filter = 0; lens = 0; bright = 0f; contrast = 1f; sat = 1f; warmth = 0f; shadows = 0f; highlights = 0f; sharpen = 0f
                            beauty = false; portrait = false; rotate = 0; flip = false; auto = false; ai = null
                        }
                    }
                }
            }
        }
    }
}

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

/** Full photo editor: iOS-style filters, adjustments, beauty, portrait blur and AI enhance. Saves a new copy. */
@Composable
fun EditScreen(uri: Uri, onClose: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { AppSettings(ctx) }
    val keys = remember { AiKeys(ctx) }
    var small by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var bright by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var sat by remember { mutableFloatStateOf(1f) }
    var beauty by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0.7f) }
    var portrait by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(false) }
    var ai by remember { mutableStateOf<AiAdjust?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun params(maxSide: Int) = PostParams(
        filter = filter, brightness = bright, contrast = contrast, saturation = sat, lut = null,
        beauty = beauty, beautyLevel = level, rollDeg = null, night = false, maxSide = maxSide,
        portraitBlur = if (portrait) settings.portraitBlur else null, autoEnhance = auto, ai = ai,
        aiStrength = settings.aiStrength, jpegQuality = 95
    )

    LaunchedEffect(uri) { small = withContext(Dispatchers.IO) { decodeOriented({ ctx.contentResolver.openInputStream(uri) }, 1080) } }
    LaunchedEffect(small, filter, bright, contrast, sat, beauty, level, portrait, auto, ai) {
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
        preview?.let { Image(it, null, Modifier.fillMaxSize().padding(top = 70.dp, bottom = 230.dp), contentScale = ContentScale.Fit) }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Filters", "Adjust", "Beauty", "AI").forEachIndexed { i, n -> GlassPill(n, tab == i) { tab = i } }
            }
            Box(Modifier.fillMaxWidth().size(width = 0.dp, height = 0.dp)) {}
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
                1 -> Column {
                    SliderRow("Brightness", bright, -0.5f..0.5f, "%.2f".format(bright)) { bright = it }
                    SliderRow("Contrast", contrast, 0.5f..1.5f, "%.2f".format(contrast)) { contrast = it }
                    SliderRow("Saturation", sat, 0f..2f, "%.2f".format(sat)) { sat = it }
                }
                2 -> Column {
                    ToggleRow("Beauty (skin smoothing)", beauty) { beauty = it }
                    SliderRow("Intensity", level, 0f..1f, "${(level * 100).toInt()}%") { level = it }
                    ToggleRow("Portrait background blur", portrait) { portrait = it }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleRow("Auto enhance (on-device)", auto) { auto = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill("AI enhance", ai != null) {
                            val p = keys.connected().firstOrNull()
                            if (p == null) Toast.makeText(ctx, "Connect an AI provider in Settings > AI", Toast.LENGTH_LONG).show()
                            else scope.launch {
                                Toast.makeText(ctx, "AI is analyzing…", Toast.LENGTH_SHORT).show()
                                val jpg = withContext(Dispatchers.Default) { jpegForAi(ctx, uri) }
                                val r = if (jpg != null) AiClient.analyze(p, keys.keys[p].orEmpty(), keys.models[p].orEmpty(), jpg) else null
                                if (r != null) { ai = r; auto = true } else Toast.makeText(ctx, "AI unavailable", Toast.LENGTH_SHORT).show()
                            }
                        }
                        GlassPill("Reset", false) { filter = 0; bright = 0f; contrast = 1f; sat = 1f; beauty = false; portrait = false; auto = false; ai = null }
                    }
                    Label("AI sends a small copy of this photo to your connected provider.")
                }
            }
        }
    }
}

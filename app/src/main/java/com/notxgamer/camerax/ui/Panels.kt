package com.notxgamer.camerax.ui

import android.hardware.camera2.CameraMetadata
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import com.notxgamer.camerax.AiKeys
import com.notxgamer.camerax.AiProvider
import com.notxgamer.camerax.OnlineFilterState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notxgamer.camerax.AppSettings
import com.notxgamer.camerax.FilterLib
import com.notxgamer.camerax.PerfMode
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min

class ProState {
    var manual by mutableStateOf(false)
    var iso by mutableIntStateOf(100)
    var shutterT by mutableFloatStateOf(0.5f)
    var awb by mutableIntStateOf(CameraMetadata.CONTROL_AWB_MODE_AUTO)
    var manualFocus by mutableStateOf(false)
    var focus by mutableFloatStateOf(0f)
    var evIndex by mutableIntStateOf(0)
}

fun shutterNs(t: Float, caps: Caps): Long {
    val lo = caps.shutterMin.coerceAtLeast(1L).toDouble()
    val hi = min(caps.shutterMax, 500_000_000L).coerceAtLeast(caps.shutterMin.coerceAtLeast(1L)).toDouble()
    return exp(ln(lo) + (ln(hi) - ln(lo)) * t).toLong()
}

fun shutterLabel(ns: Long): String =
    if (ns >= 100_000_000L) "%.1fs".format(ns / 1e9) else "1/${(1e9 / ns).toInt().coerceAtLeast(1)}"

@Composable
fun PanelFrame(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(12.dp)
            .glass(RoundedCornerShape(28.dp), strong = true)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, color = fg(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = fg(), fontSize = 14.sp)
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = fg(), fontSize = 13.sp)
            Text(valueText, color = accent(), fontSize = 13.sp)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent(), activeTrackColor = accent())
        )
    }
}

@Composable
fun Label(text: String) = Text(text, color = fg().copy(alpha = 0.7f), fontSize = 12.sp)

@Composable
fun SectionTitle(t: String) = Text(t.uppercase(), color = accent(), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))

@Composable
fun SettingsPanel(s: AppSettings, caps: Caps, qualities: String, ext: Map<String, Boolean>, onOpenAi: () -> Unit) {
    PanelFrame("Settings") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassPill("AI & API keys", s.aiEnabled) { onOpenAi() }
            Label(if (s.aiEnabled) "AI auto-edit on" else "AI auto-edit off")
        }
        SectionTitle("Camera")
        Label("Performance mode")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerfMode.values().forEach { m -> GlassPill(m.name.lowercase().replaceFirstChar { it.uppercase() }, s.perf == m) { s.perf = m } }
        }
        Label("Self-timer")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 3, 5, 10).forEach { t -> GlassPill(if (t == 0) "Off" else "${t}s", s.timerSec == t) { s.timerSec = t } }
        }
        Label("Time-lapse interval")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 3, 5, 10).forEach { t -> GlassPill("${t}s", s.intervalSec == t) { s.intervalSec = t } }
        }
        ToggleRow("Full-screen preview (off = 4:3 like iPhone)", s.fullPreview) { s.fullPreview = it }
        ToggleRow("Auto-focus on subject after zoom", s.autoSubjectFocus) { s.autoSubjectFocus = it }
        ToggleRow("Grid", s.grid) { s.grid = it }
        ToggleRow("Horizon level", s.horizonLevel) { s.horizonLevel = it }
        ToggleRow("Horizon lock (straighten photos)", s.horizonLock) { s.horizonLock = it }
        ToggleRow("Mirror front camera photos", s.mirrorFront) { s.mirrorFront = it }
        ToggleRow("Shutter sound", s.shutterSound) { s.shutterSound = it }
        ToggleRow("Haptic feedback", s.haptics) { s.haptics = it }
        SectionTitle("Photo")
        SliderRow("JPEG quality", s.jpegQuality.toFloat(), 70f..100f, "${s.jpegQuality}") { s.jpegQuality = it.toInt() }
        SliderRow("Portrait background blur", s.portraitBlur, 0.1f..1f, "${(s.portraitBlur * 100).toInt()}%") { s.portraitBlur = it }
        ToggleRow("Keep unedited original", s.keepOriginal) { s.keepOriginal = it }
        SliderRow("AI / auto-enhance strength", s.aiStrength, 0.2f..1f, "${(s.aiStrength * 100).toInt()}%") { s.aiStrength = it }
        SectionTitle("Video")
        ToggleRow("Record audio", s.recordAudio) { s.recordAudio = it }
        ToggleRow("60 FPS" + if (caps.fps60) "" else " (not supported)", s.fps60, caps.fps60) { s.fps60 = it }
        ToggleRow("4K (if supported)", s.uhd) { s.uhd = it }
        ToggleRow("Stabilization" + if (caps.stabilization) "" else " (not supported)", s.stabilize, caps.stabilization) { s.stabilize = it }
        SectionTitle("Interface")
        ToggleRow("Light theme", s.lightTheme) { s.lightTheme = it }
        SectionTitle("Device (detected)")
        Label("Camera2 level: ${caps.hwLevel}  |  Video: ${qualities.ifEmpty { "-" }}")
        Label("Manual ISO/shutter: ${if (caps.manualSensor) "yes" else "no"}  |  Manual focus: ${if (caps.minFocus > 0f) "yes" else "no"}")
        Label("Hardware extensions: " + ext.entries.joinToString { "${it.key} ${if (it.value) "yes" else "no"}" })
        Label("Without hardware support, Portrait/HDR/Night use software processing on saved photos.")
    }
}

@Composable
fun FiltersPanel(
    s: AppSettings, hasLut: Boolean, online: OnlineFilterState, onImportLut: () -> Unit,
    onRefresh: () -> Unit, onDownload: (String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    PanelFrame("Filters") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPill("Basic", tab == 0) { tab = 0 }
            GlassPill("Online store", tab == 1) { tab = 1; if (online.filters.isEmpty()) onRefresh() }
        }
        if (tab == 0) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(0.dp)) {
                itemsIndexed(FilterLib.names) { i, n -> GlassPill(n, s.filter == i && s.onlineFilter.isEmpty()) { s.filter = i; s.onlineFilter = "" } }
            }
            SliderRow("Brightness", s.brightness, -0.5f..0.5f, "%.2f".format(s.brightness)) { s.brightness = it }
            SliderRow("Contrast", s.contrast, 0.5f..1.5f, "%.2f".format(s.contrast)) { s.contrast = it }
            SliderRow("Saturation", s.saturation, 0f..2f, "%.2f".format(s.saturation)) { s.saturation = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassPill("Import .cube LUT", false) { onImportLut() }
                GlassPill("Reset", false) { s.filter = 0; s.onlineFilter = ""; s.brightness = 0f; s.contrast = 1f; s.saturation = 1f }
            }
            ToggleRow("Use imported LUT" + if (hasLut) "" else " (none imported)", s.lutOn && hasLut, hasLut) { s.lutOn = it }
        } else {
            if (online.loading) Label("Loading filters…")
            if (online.error.isNotEmpty()) Label(online.error)
            online.filters.forEach { f ->
                val have = f.id in online.downloaded
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(f.name, color = fg(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Label(f.category)
                    }
                    when {
                        online.busyId == f.id -> Label("Downloading…")
                        !have -> GlassPill("Download", false) { onDownload(f.id) }
                        s.onlineFilter == f.id -> GlassPill("In use", true) { s.onlineFilter = "" }
                        else -> GlassPill("Use", false) { s.onlineFilter = f.id; s.filter = 0; s.lutOn = false }
                    }
                }
            }
            GlassPill("Refresh list", false) { onRefresh() }
        }
        Label("Filters show live in the preview (approximate) and are applied exactly to photos. Downloaded filters are saved on your phone. Video is recorded without filters.")
    }
}

@Composable
fun AiPanel(
    s: AppSettings, keys: AiKeys, onGetKey: (String) -> Unit, onPaste: (AiProvider) -> Unit, onConnect: (AiProvider) -> Unit
) {
    PanelFrame("AI auto-edit") {
        ToggleRow("Send photos to AI for auto-edit", s.aiEnabled) { s.aiEnabled = it }
        ToggleRow("Local auto-enhance (no internet)", s.aiLocal) { s.aiLocal = it }
        Label("When AI is on, a small copy of each photo is sent to the selected provider to get edit values. Your API key stays encrypted on this phone.")
        Label("Provider")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { GlassPill("Auto", s.aiProvider == "AUTO") { s.aiProvider = "AUTO" } }
            AiProvider.values().forEach { p -> item { GlassPill(p.label, s.aiProvider == p.name) { s.aiProvider = p.name } } }
        }
        AiProvider.values().forEach { p ->
            val connected = keys.models[p]?.isNotEmpty() == true
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(p.label, color = fg(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (connected) AppIcon(Ic.CHECK, Color(0xFF30D158), 16.dp)
                        Text(
                            keys.status[p].orEmpty().ifEmpty { "Not connected" } + if (connected) " · ${keys.models[p]}" else "",
                            color = if (connected) Color(0xFF30D158) else fg().copy(alpha = 0.6f), fontSize = 11.sp
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    val v = keys.keys[p].orEmpty()
                    if (v.isEmpty()) Text("Paste API key", color = fg().copy(alpha = 0.4f), fontSize = 13.sp)
                    BasicTextField(
                        value = v, onValueChange = { keys.setKey(p, it) }, singleLine = true,
                        textStyle = TextStyle(color = fg(), fontSize = 13.sp), cursorBrush = SolidColor(accent()),
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPill("Get key", false) { onGetKey(p.keyUrl) }
                    GlassPill("Paste", false) { onPaste(p) }
                    GlassPill(if (connected) "Reconnect" else "Connect", true) { onConnect(p) }
                }
            }
        }
    }
}


@Composable
fun BeautyCard(s: AppSettings, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).glass(RoundedCornerShape(26.dp), strong = true).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Beauty", color = fg(), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = s.beauty, onCheckedChange = { s.beauty = it })
                GlassIconButton(Ic.CLOSE, 34.dp) { onClose() }
            }
        }
        SliderRow("Smoothing", s.beautyLevel, 0f..1f, "${(s.beautyLevel * 100).toInt()}%") { s.beautyLevel = it }
        Label("Live on the preview, saved photos and video.")
    }
}

@Composable
fun ProPanel(p: ProState, caps: Caps, evMin: Int, evMax: Int, evStep: Float, onEv: (Int) -> Unit) {
    PanelFrame("Pro controls") {
        if (evMax > evMin) {
            SliderRow("Exposure (EV)", p.evIndex.toFloat(), evMin.toFloat()..evMax.toFloat(), "%+.1f".format(p.evIndex * evStep)) {
                p.evIndex = it.toInt(); onEv(p.evIndex)
            }
        }
        if (caps.manualSensor) {
            ToggleRow("Manual ISO + shutter", p.manual) { p.manual = it }
            if (p.manual) {
                SliderRow("ISO", p.iso.toFloat(), caps.isoMin.toFloat()..caps.isoMax.toFloat(), "${p.iso}") { p.iso = it.toInt() }
                SliderRow("Shutter", p.shutterT, 0f..1f, shutterLabel(shutterNs(p.shutterT, caps))) { p.shutterT = it }
            }
        } else Label("Manual ISO/shutter is not supported by this camera.")
        if (caps.minFocus > 0f) {
            ToggleRow("Manual focus", p.manualFocus) { p.manualFocus = it }
            if (p.manualFocus) SliderRow("Focus (far to near)", p.focus, 0f..1f, "%.2f".format(p.focus)) { p.focus = it }
        } else Label("Manual focus is not supported by this camera.")
        Label("White balance")
        val wb = listOf(
            "Auto" to CameraMetadata.CONTROL_AWB_MODE_AUTO,
            "Daylight" to CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT,
            "Cloudy" to CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
            "Tungsten" to CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT,
            "Fluorescent" to CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(wb) { _, (n, v) -> GlassPill(n, p.awb == v) { p.awb = v } }
        }
    }
}

package com.notxgamer.camerax.ui

import android.hardware.camera2.CameraMetadata
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
fun SettingsPanel(s: AppSettings, caps: Caps, qualities: String, ext: Map<String, Boolean>) {
    PanelFrame("Settings") {
        Label("Performance mode")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerfMode.values().forEach { m ->
                GlassPill(m.name.lowercase().replaceFirstChar { it.uppercase() }, s.perf == m) { s.perf = m }
            }
        }
        Label("Self-timer")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 3, 5, 10).forEach { t -> GlassPill(if (t == 0) "Off" else "${t}s", s.timerSec == t) { s.timerSec = t } }
        }
        Label("Time-lapse interval")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 3, 5, 10).forEach { t -> GlassPill("${t}s", s.intervalSec == t) { s.intervalSec = t } }
        }
        ToggleRow("Light theme", s.lightTheme) { s.lightTheme = it }
        ToggleRow("Grid", s.grid) { s.grid = it }
        ToggleRow("Horizon level", s.horizonLevel) { s.horizonLevel = it }
        ToggleRow("Horizon lock (straighten photos)", s.horizonLock) { s.horizonLock = it }
        ToggleRow("Video 60 FPS" + if (caps.fps60) "" else " (not supported)", s.fps60, caps.fps60) { s.fps60 = it }
        ToggleRow("Video 4K (if supported)", s.uhd) { s.uhd = it }
        ToggleRow("Video stabilization" + if (caps.stabilization) "" else " (not supported)", s.stabilize, caps.stabilization) { s.stabilize = it }
        Label("Device capabilities (detected)")
        Label("Camera2 level: ${caps.hwLevel}")
        Label("Video qualities: ${qualities.ifEmpty { "-" }}")
        Label("Manual ISO/shutter: ${if (caps.manualSensor) "yes" else "no"}  |  Manual focus: ${if (caps.minFocus > 0f) "yes" else "no"}")
        Label("Extensions: " + ext.entries.joinToString { "${it.key} ${if (it.value) "yes" else "no"}" })
    }
}

@Composable
fun FiltersPanel(s: AppSettings, hasLut: Boolean, onImportLut: () -> Unit) {
    PanelFrame("Filters & Color grading") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(0.dp)) {
            itemsIndexed(FilterLib.names) { i, n -> GlassPill(n, s.filter == i) { s.filter = i } }
        }
        SliderRow("Brightness", s.brightness, -0.5f..0.5f, "%.2f".format(s.brightness)) { s.brightness = it }
        SliderRow("Contrast", s.contrast, 0.5f..1.5f, "%.2f".format(s.contrast)) { s.contrast = it }
        SliderRow("Saturation", s.saturation, 0f..2f, "%.2f".format(s.saturation)) { s.saturation = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassPill("Import .cube LUT", false) { onImportLut() }
            GlassPill("Reset", false) { s.filter = 0; s.brightness = 0f; s.contrast = 1f; s.saturation = 1f }
        }
        ToggleRow("Use imported LUT" + if (hasLut) "" else " (none imported)", s.lutOn && hasLut, hasLut) { s.lutOn = it }
        Label("Filters & grading show live in the preview and are applied to photos. LUT is applied to photos only. Video is recorded without filters.")
    }
}

@Composable
fun BeautyPanel(s: AppSettings) {
    PanelFrame("AI Beauty") {
        ToggleRow("Beauty + live face tracking", s.beauty) { s.beauty = it }
        SliderRow("Intensity", s.beautyLevel, 0f..1f, "${(s.beautyLevel * 100).toInt()}%") { s.beautyLevel = it }
        Label("Faces are tracked live (yellow frames, smoothed, multi-face). Skin smoothing, blemish softening, tone and eye brightening are applied to saved photos. Not applied to video.")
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

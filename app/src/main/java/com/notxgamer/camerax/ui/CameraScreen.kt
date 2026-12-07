package com.notxgamer.camerax.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.MediaActionSound
import android.net.Uri
import android.provider.MediaStore
import android.util.Range
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.notxgamer.camerax.AiAdjust
import com.notxgamer.camerax.AiClient
import com.notxgamer.camerax.AiKeys
import com.notxgamer.camerax.AiProvider
import com.notxgamer.camerax.AppSettings
import com.notxgamer.camerax.CubeLut
import com.notxgamer.camerax.FilterLib
import com.notxgamer.camerax.FilterStore
import com.notxgamer.camerax.OnlineFilterState
import com.notxgamer.camerax.PerfMode
import com.notxgamer.camerax.PostParams
import com.notxgamer.camerax.copyToOriginals
import com.notxgamer.camerax.frost
import com.notxgamer.camerax.hdrFuse
import com.notxgamer.camerax.jpegForAi
import com.notxgamer.camerax.postProcess
import com.notxgamer.camerax.saveBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

private enum class Mode(val label: String, val ext: Int?) {
    TIMELAPSE("TIME-LAPSE", null), VIDEO("VIDEO", null), PHOTO("PHOTO", null),
    PORTRAIT("PORTRAIT", ExtensionMode.BOKEH), NIGHT("NIGHT", ExtensionMode.NIGHT),
    HDR("HDR", ExtensionMode.HDR), PRO("PRO", null)
}

private enum class Panel { NONE, SETTINGS, FILTERS, BEAUTY, PRO, AI, GALLERY }

class FaceState {
    var faces by mutableStateOf<List<RectF>>(emptyList())
    var w by mutableIntStateOf(0)
    var h by mutableIntStateOf(0)
}

private fun granted(ctx: Context, perm: String) =
    ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

private fun fmt(sec: Int) = "%02d:%02d".format(sec / 60, sec % 60)

@Composable
fun CameraScreen() {
    val ctx = LocalContext.current
    var hasCamera by remember { mutableStateOf(granted(ctx, Manifest.permission.CAMERA)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasCamera = granted(ctx, Manifest.permission.CAMERA)
    }
    LaunchedEffect(Unit) {
        if (!hasCamera) launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
    }
    if (hasCamera) CameraContent() else Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Text("Camera permission required", color = Color.White, fontSize = 16.sp)
    }
}

private fun findTexture(v: View): TextureView? {
    if (v is TextureView) return v
    if (v is ViewGroup) for (i in 0 until v.childCount) findTexture(v.getChildAt(i))?.let { return it }
    return null
}

private fun applyPreviewFilter(pv: PreviewView, m: ColorMatrix?) {
    val tv = findTexture(pv) ?: return
    if (m == null) tv.setLayerType(View.LAYER_TYPE_NONE, null)
    else tv.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
}

private fun resSel(w: Int, h: Int) = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
    .setResolutionStrategy(ResolutionStrategy(android.util.Size(w, h), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
    .build()

@Composable
private fun FaceLayer(st: FaceState, front: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val fw = st.w; val fh = st.h
        if (fw <= 0 || fh <= 0) return@Canvas
        val sc = max(size.width / fw, size.height / fh)
        val ox = (size.width - fw * sc) / 2f; val oy = (size.height - fh * sc) / 2f
        st.faces.forEach { r ->
            val l = if (front) 1f - r.right else r.left
            val rr = if (front) 1f - r.left else r.right
            drawRoundRect(
                Color(0xFFFFD60A), Offset(ox + l * fw * sc, oy + r.top * fh * sc),
                Size((rr - l) * fw * sc, (r.bottom - r.top) * fh * sc), CornerRadius(32f), style = Stroke(3f)
            )
        }
    }
}

@Composable
private fun ZoomRow(zoom: () -> Float, minZ: () -> Float, maxZ: () -> Float, onZoom: (Float) -> Unit) {
    val z = zoom()
    val presets = listOf(0.5f, 1f, 2f, 4f, 8f).filter { it >= minZ() - 0.01f && it <= maxZ() + 0.01f }
    val nearest = presets.minByOrNull { abs(it - z) }
    Row(
        Modifier.glass(RoundedCornerShape(50)).padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { p ->
            val active = p == nearest
            val size by animateDpAsState(if (active) 40.dp else 32.dp, spring(0.6f), label = "zs")
            Box(
                Modifier.size(size).clip(CircleShape).background(if (active) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
                    .bounceClick { onZoom(p) },
                contentAlignment = Alignment.Center
            ) {
                val label = if (active) (if (abs(z - p) < 0.05f) (if (p % 1f == 0f) "${p.toInt()}" else "%.1f".format(p)) else "%.1f".format(z)) + "×"
                else if (p % 1f == 0f) "${p.toInt()}" else "%.1f".format(p)
                Text(label, color = if (active) IosYellow else fg(), fontSize = if (active) 13.sp else 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ModeRow(mode: Mode, enabled: Boolean, onSelect: (Mode) -> Unit) {
    val list = Mode.values().toList()
    val state = rememberLazyListState()
    val half = (LocalConfiguration.current.screenWidthDp / 2 - 36).coerceAtLeast(0)
    LaunchedEffect(mode) { state.animateScrollToItem(list.indexOf(mode)) }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = half.dp)) {
        itemsIndexed(list) { _, m ->
            val col by animateColorAsState(if (m == mode) IosYellow else fg().copy(alpha = 0.92f), label = "mc")
            Text(
                m.label, color = col, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.bounceClick(enabled) { onSelect(m) }.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun Shutter(red: Boolean, recording: Boolean, busy: Boolean, onClick: () -> Unit) {
    val inner by animateDpAsState(if (recording) 30.dp else 62.dp, spring(0.55f), label = "in")
    val corner by animateDpAsState(if (recording) 8.dp else 31.dp, spring(0.7f), label = "co")
    Box(Modifier.size(80.dp).border(4.dp, Color.White, CircleShape).bounceClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(inner).graphicsLayer { alpha = if (busy) 0.5f else 1f }.background(if (red) Color(0xFFFF3B30) else Color.White, RoundedCornerShape(corner)))
    }
}

@Composable
private fun CameraContent() {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val exec = remember { ContextCompat.getMainExecutor(ctx) }
    val analysisExec = remember { Executors.newSingleThreadExecutor() }
    val settings = remember { AppSettings(ctx) }
    val aiKeys = remember { AiKeys(ctx) }
    val onlineSt = remember { OnlineFilterState() }
    val pro = remember { ProState() }
    val faceState = remember { FaceState() }
    val sound = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK); load(MediaActionSound.START_VIDEO_RECORDING); load(MediaActionSound.STOP_VIDEO_RECORDING) } }
    val previewView = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var mode by remember { mutableStateOf(Mode.PHOTO) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var shownPanel by remember { mutableStateOf(Panel.SETTINGS) }
    var optionsOpen by remember { mutableStateOf(false) }
    var lens by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recSeconds by remember { mutableIntStateOf(0) }
    var savedMsg by remember { mutableStateOf("") }
    var extOn by remember { mutableStateOf(false) }
    var extAvail by remember { mutableStateOf(mapOf<Mode, Boolean>()) }
    var caps by remember { mutableStateOf(Caps()) }
    var qualities by remember { mutableStateOf("") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var countdown by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var busyText by remember { mutableStateOf("") }
    var roll by remember { mutableFloatStateOf(0f) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var tlJob by remember { mutableStateOf<Job?>(null) }
    var tlCount by remember { mutableIntStateOf(0) }
    var lutVersion by remember { mutableIntStateOf(0) }
    var savedTick by remember { mutableIntStateOf(0) }
    var flashTick by remember { mutableIntStateOf(0) }
    var lastThumb by remember { mutableStateOf<ImageBitmap?>(null) }
    var backdrop by remember { mutableStateOf<ImageBitmap?>(null) }
    var flipRot by remember { mutableFloatStateOf(0f) }
    var activeLut by remember { mutableStateOf<CubeLut?>(null) }
    val flashAnim = remember { Animatable(0f) }
    val flipAngle by animateFloatAsState(flipRot, spring(0.7f), label = "flip")

    val tracker = remember { FaceTracker { r, w, h -> faceState.faces = r; faceState.w = w; faceState.h = h } }
    val hasLut = remember(lutVersion) { CubeLut.file(ctx).exists() }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    fun closePanel() { panel = Panel.NONE; settings.save() }

    LaunchedEffect(Unit) { FilterStore.loadCached(ctx, onlineSt) }
    LaunchedEffect(savedTick) { lastThumb = loadLatestThumb(ctx) }
    LaunchedEffect(flashTick) { if (flashTick > 0) { flashAnim.snapTo(0.75f); flashAnim.animateTo(0f, tween(260)) } }
    LaunchedEffect(savedMsg) { if (savedMsg.isNotEmpty()) { delay(2500); savedMsg = "" } }
    LaunchedEffect(settings.onlineFilter, settings.lutOn, lutVersion, onlineSt.filters.size, onlineSt.downloaded.size) {
        activeLut = withContext(Dispatchers.IO) {
            if (settings.onlineFilter.isNotEmpty()) FilterStore.lut(ctx, onlineSt, settings.onlineFilter)
            else if (settings.lutOn) CubeLut.load(ctx) else null
        }
    }
    LaunchedEffect(panel) {
        if (panel != Panel.NONE && panel != Panel.GALLERY) {
            val bmp = runCatching { previewView.bitmap }.getOrNull()
            if (bmp != null) backdrop = withContext(Dispatchers.Default) { runCatching { frost(bmp).asImageBitmap() }.getOrNull() }
        } else if (panel == Panel.NONE) { delay(350); backdrop = null }
    }

    val lutPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (text != null && CubeLut.parse(text) != null) {
                CubeLut.file(ctx).writeText(text); settings.lutOn = true; settings.onlineFilter = ""; lutVersion++; toast("LUT imported")
            } else toast("Invalid .cube LUT file")
        }
    }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = e.values[0]; val y = e.values[1]
                if (sqrt(x * x + y * y) < 3f || abs(x) > abs(y)) return
                val a = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
                roll += (a - roll) * 0.15f
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }

    DisposableEffect(Unit) {
        onDispose {
            recording?.stop(); recording = null
            tracker.close(); analysisExec.shutdown(); sound.release(); settings.save()
        }
    }

    LaunchedEffect(lens, mode, settings.perf, settings.fps60, settings.uhd, settings.stabilize, settings.beauty) {
        tlJob?.cancel(); tlJob = null
        recording?.stop(); recording = null; isRecording = false
        faceState.faces = emptyList()
        try {
            val provider = ProcessCameraProvider.getInstance(ctx).await(exec)
            val extMgr = runCatching { ExtensionsManager.getInstanceAsync(ctx, provider).await(exec) }.getOrNull()
            val base = CameraSelector.Builder().requireLensFacing(lens).build()
            fun avail(m: Int) = runCatching { extMgr?.isExtensionAvailable(base, m) == true }.getOrDefault(false)
            extAvail = mapOf(Mode.PORTRAIT to avail(ExtensionMode.BOKEH), Mode.NIGHT to avail(ExtensionMode.NIGHT), Mode.HDR to avail(ExtensionMode.HDR))
            val c = withContext(Dispatchers.IO) { readCaps(ctx, lens) }
            caps = c

            var selector = base
            var extActive = false
            val em = mode.ext
            if (em != null && extAvail[mode] == true && extMgr != null) {
                selector = extMgr.getExtensionEnabledCameraSelector(base, em); extActive = true
            }
            extOn = extActive

            val perf = settings.perf
            val (pw, ph) = when (perf) { PerfMode.LOW -> 960 to 720; PerfMode.BALANCED -> 1280 to 960; PerfMode.HIGH -> 1920 to 1440 }
            val preview = Preview.Builder().setResolutionSelector(resSel(pw, ph)).build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = if (settings.beauty && !extActive) {
                ImageAnalysis.Builder()
                    .setResolutionSelector(resSel(if (perf == PerfMode.LOW) 320 else 480, if (perf == PerfMode.LOW) 240 else 360))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    .also { it.setAnalyzer(analysisExec, tracker) }
            } else null

            val main: UseCase
            if (mode == Mode.VIDEO) {
                val order = buildList {
                    if (settings.uhd) add(Quality.UHD)
                    if (perf != PerfMode.LOW) add(Quality.FHD)
                    add(Quality.HD); add(Quality.SD)
                }
                val bitrate = when {
                    settings.uhd -> 35_000_000
                    perf == PerfMode.HIGH -> 16_000_000
                    perf == PerfMode.BALANCED -> 12_000_000
                    else -> 6_000_000
                } * (if (settings.fps60 && c.fps60) 3 else 2) / 2
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.fromOrderedList(order, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                    .setTargetVideoEncodingBitRate(bitrate)
                    .build()
                val vb = VideoCapture.Builder(recorder)
                val x = Camera2Interop.Extender(vb)
                if (settings.stabilize && c.stabilization)
                    x.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)
                if (settings.fps60 && c.fps60)
                    x.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(60, 60))
                val vc = vb.build()
                videoCapture = vc; imageCapture = null; main = vc
            } else {
                val (iw, ih) = when (perf) { PerfMode.LOW -> 1280 to 960; PerfMode.BALANCED -> 1920 to 1440; PerfMode.HIGH -> 4000 to 3000 }
                val ic = ImageCapture.Builder()
                    .setCaptureMode(if (perf == PerfMode.HIGH) ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY else ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(resSel(iw, ih))
                    .setJpegQuality(settings.jpegQuality)
                    .setFlashMode(flash).build()
                imageCapture = ic; videoCapture = null; main = ic
            }
            provider.unbindAll()
            val cam = try {
                provider.bindToLifecycle(lifecycleOwner, selector, *listOfNotNull<UseCase>(preview, main, analysis).toTypedArray())
            } catch (e: Exception) {
                if (analysis != null) {
                    toast("Live face tracking not supported in this mode")
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, main)
                } else throw e
            }
            camera = cam
            val zs = cam.cameraInfo.zoomState
            zs.removeObservers(lifecycleOwner)
            zs.observe(lifecycleOwner) { zoom = it.zoomRatio; minZoom = it.minZoomRatio; maxZoom = it.maxZoomRatio }
            qualities = runCatching {
                QualitySelector.getSupportedQualities(cam.cameraInfo).joinToString {
                    when (it) { Quality.UHD -> "4K"; Quality.FHD -> "1080p"; Quality.HD -> "720p"; Quality.SD -> "480p"; else -> "?" }
                }
            }.getOrDefault("")
            val evr = cam.cameraInfo.exposureState.exposureCompensationRange
            pro.evIndex = if (mode == Mode.NIGHT && !extActive) evr.upper else 0
            cam.cameraControl.setExposureCompensationIndex(pro.evIndex)
        } catch (e: Exception) {
            toast("Camera error: ${e.message}")
        }
    }

    LaunchedEffect(camera, mode, extOn, caps, pro.manual, pro.iso, pro.shutterT, pro.awb, pro.manualFocus, pro.focus) {
        val cam = camera ?: return@LaunchedEffect
        runCatching {
            val b = CaptureRequestOptions.Builder()
            if (mode == Mode.PRO) {
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, pro.awb)
                if (pro.manual && caps.manualSensor) {
                    b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                    b.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, pro.iso.coerceIn(caps.isoMin, caps.isoMax))
                    b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterNs(pro.shutterT, caps))
                }
                if (pro.manualFocus && caps.minFocus > 0f) {
                    b.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                    b.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, (1f - pro.focus) * caps.minFocus)
                }
            } else if (mode == Mode.NIGHT && !extOn) {
                caps.nightFps?.let { b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }
            }
            Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(b.build())
        }
    }

    LaunchedEffect(camera, flash, mode) {
        camera?.cameraControl?.enableTorch(mode == Mode.VIDEO && flash == ImageCapture.FLASH_MODE_ON)
    }

    LaunchedEffect(camera, settings.filter, settings.onlineFilter, settings.brightness, settings.contrast, settings.saturation, onlineSt.filters.size) {
        delay(350)
        val of = onlineSt.filters.firstOrNull { it.id == settings.onlineFilter }
        val m: ColorMatrix? = when {
            of != null -> ColorMatrix(of.matrix).also {
                it.postConcat(FilterLib.contrast(settings.contrast))
                it.postConcat(ColorMatrix().apply { setSaturation(settings.saturation) })
                it.postConcat(FilterLib.brightness(settings.brightness))
            }
            FilterLib.isIdentity(settings.filter, settings.brightness, settings.contrast, settings.saturation) -> null
            else -> FilterLib.combined(settings.filter, settings.brightness, settings.contrast, settings.saturation)
        }
        applyPreviewFilter(previewView, m)
    }

    LaunchedEffect(focusPoint) { if (focusPoint != null) { delay(900); focusPoint = null } }

    fun postParams(rollNow: Float, m: Mode, ext: Boolean, hdrTone: Boolean, ai: AiAdjust?) = PostParams(
        filter = settings.filter, brightness = settings.brightness, contrast = settings.contrast, saturation = settings.saturation,
        lut = activeLut, beauty = settings.beauty, beautyLevel = settings.beautyLevel,
        rollDeg = if (settings.horizonLock && abs(rollNow) > 0.4f && abs(rollNow) < 40f) rollNow else null,
        night = m == Mode.NIGHT && !ext, maxSide = settings.maxProcessSide,
        portraitBlur = if (m == Mode.PORTRAIT && !ext) settings.portraitBlur else null,
        autoEnhance = settings.aiLocal, ai = ai, jpegQuality = settings.jpegQuality, hdrTone = hdrTone
    )

    suspend fun captureHdr(ic: ImageCapture): Pair<Uri?, Boolean> {
        val cam = camera
        val es = cam?.cameraInfo?.exposureState
        val range = es?.exposureCompensationRange
        val step = es?.exposureCompensationStep?.toFloat() ?: 0f
        if (cam == null || range == null || range.upper <= range.lower || step <= 0f)
            return capturePhoto(ctx, ic, exec, "Pictures/CameraX", "HDR", false) to false
        val d = (1.7f / step).roundToInt().coerceAtLeast(1)
        val idxs = listOf(-minOf(d, -range.lower), 0, minOf(d, range.upper))
        val files = ArrayList<File>()
        for ((n, idx) in idxs.withIndex()) {
            cam.cameraControl.setExposureCompensationIndex(idx).await(exec)
            delay(350)
            val f = File(ctx.cacheDir, "hdr_$n.jpg")
            if (capturePhotoToFile(ic, exec, f)) files.add(f)
        }
        cam.cameraControl.setExposureCompensationIndex(0)
        val fused = hdrFuse(files, minOf(settings.maxProcessSide, 2048))
        files.forEach { it.delete() }
        if (fused == null) return null to false
        val uri = withContext(Dispatchers.IO) { saveBitmap(ctx, fused, "Pictures/CameraX", "HDR_${stamp()}", settings.jpegQuality) }
        fused.recycle()
        return uri to true
    }

    fun shoot() {
        val ic = imageCapture ?: return
        if (busy) return
        val rollNow = roll; val m = mode; val ext = extOn; val front = lens == CameraSelector.LENS_FACING_FRONT
        scope.launch {
            busy = true; busyText = "Capturing…"
            if (settings.shutterSound) sound.play(MediaActionSound.SHUTTER_CLICK)
            if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            flashTick++
            var hdrTone = false
            val uri: Uri? = if (m == Mode.HDR && !ext) {
                val (u, bracketed) = captureHdr(ic); hdrTone = !bracketed; u
            } else capturePhoto(ctx, ic, exec, "Pictures/CameraX", "IMG", front && settings.mirrorFront)
            if (uri == null) { toast("Photo failed"); busy = false; return@launch }
            savedTick++
            var ai: AiAdjust? = null
            if (settings.aiEnabled) {
                val order = if (settings.aiProvider == "AUTO") aiKeys.connected()
                else listOfNotNull(runCatching { AiProvider.valueOf(settings.aiProvider) }.getOrNull()).filter { aiKeys.models[it]?.isNotEmpty() == true }
                if (order.isEmpty()) toast("Connect an AI provider in AI settings") else {
                    busyText = "AI is editing…"
                    val jpg = withContext(Dispatchers.Default) { jpegForAi(ctx, uri) }
                    if (jpg != null) for (pv in order) {
                        ai = AiClient.analyze(pv, aiKeys.keys[pv].orEmpty(), aiKeys.models[pv].orEmpty(), jpg)
                        if (ai != null) break
                    }
                    if (ai == null) toast("AI unavailable, used local enhance")
                }
            }
            val p = postParams(rollNow, m, ext, hdrTone, ai)
            if (p.needed) {
                if (settings.keepOriginal) withContext(Dispatchers.IO) { copyToOriginals(ctx, uri, "ORIG_${stamp()}") }
                busyText = "Enhancing…"
                toast(if (postProcess(ctx, uri, p)) "Saved" else "Saved (some effects failed)")
            } else toast("Saved")
            savedTick++
            busy = false
        }
    }

    fun toggleRecording() {
        val active = recording
        if (active != null) { active.stop(); recording = null; if (settings.shutterSound) sound.play(MediaActionSound.STOP_VIDEO_RECORDING); return }
        val vc = videoCapture ?: return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_${stamp()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/CameraX")
        }
        val opts = MediaStoreOutputOptions.Builder(ctx.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values).build()
        var pending = vc.output.prepareRecording(ctx, opts)
        if (settings.recordAudio && granted(ctx, Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled()
        if (settings.shutterSound) sound.play(MediaActionSound.START_VIDEO_RECORDING)
        recording = pending.start(exec) { ev ->
            when (ev) {
                is VideoRecordEvent.Start -> { isRecording = true; recSeconds = 0 }
                is VideoRecordEvent.Status -> recSeconds = (ev.recordingStats.recordedDurationNanos / 1_000_000_000L).toInt()
                is VideoRecordEvent.Finalize -> {
                    isRecording = false; recording = null
                    if (ev.hasError()) toast("Video error: ${ev.error}") else { savedMsg = "Video saved · ${fmt(recSeconds)}"; savedTick++ }
                }
                else -> {}
            }
        }
    }

    fun toggleTimelapse() {
        if (tlJob != null) { tlJob?.cancel(); tlJob = null; savedMsg = "Time-lapse saved · $tlCount frames"; savedTick++; return }
        val ic = imageCapture ?: return
        tlCount = 0
        tlJob = scope.launch {
            while (isActive) {
                if (capturePhoto(ctx, ic, exec, "Pictures/CameraX/TimeLapse", "TL") != null) tlCount++
                delay(settings.intervalSec * 1000L)
            }
        }
    }

    fun withTimer(block: () -> Unit) {
        if (countdown > 0) return
        val t = settings.timerSec
        if (t == 0) { block(); return }
        scope.launch { for (i in t downTo 1) { countdown = i; delay(1000) }; countdown = 0; block() }
    }

    fun onShutter() {
        when (mode) {
            Mode.VIDEO -> if (isRecording) toggleRecording() else withTimer { toggleRecording() }
            Mode.TIMELAPSE -> toggleTimelapse()
            else -> withTimer { shoot() }
        }
    }

    fun cycleFlash() {
        flash = if (mode == Mode.VIDEO) {
            if (flash == ImageCapture.FLASH_MODE_ON) ImageCapture.FLASH_MODE_OFF else ImageCapture.FLASH_MODE_ON
        } else when (flash) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
        imageCapture?.flashMode = flash
    }

    fun zoomTo(target: Float) {
        val cam = camera ?: return
        val start = zoom
        scope.launch { for (i in 1..12) { cam.cameraControl.setZoomRatio(start + (target - start) * i / 12f); delay(16) } }
    }

    BackHandler(enabled = panel != Panel.NONE) { closePanel() }
    if (panel != Panel.NONE) shownPanel = panel
    val density = LocalDensity.current
    val locked = isRecording || tlJob != null || busy
    val panelOpen = panel != Panel.NONE && panel != Panel.GALLERY

    CompositionLocalProvider(LocalLight provides settings.lightTheme) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, z, _ ->
                            camera?.cameraControl?.setZoomRatio((zoom * z).coerceIn(minZoom, maxZoom))
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { off ->
                            if (panel != Panel.NONE) { closePanel(); return@detectTapGestures }
                            optionsOpen = false
                            focusPoint = off
                            val p = previewView.meteringPointFactory.createPoint(off.x, off.y)
                            camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(p).build())
                        }
                    }
            )

            if (settings.beauty) FaceLayer(faceState, lens == CameraSelector.LENS_FACING_FRONT)

            if (settings.grid) Canvas(Modifier.fillMaxSize()) {
                val c = Color.White.copy(alpha = 0.35f)
                for (i in 1..2) {
                    drawLine(c, Offset(size.width * i / 3f, 0f), Offset(size.width * i / 3f, size.height), 1.5f)
                    drawLine(c, Offset(0f, size.height * i / 3f), Offset(size.width, size.height * i / 3f), 1.5f)
                }
            }

            if (settings.horizonLevel) Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f; val cy = size.height / 2f
                val col = if (abs(roll) < 1f) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.8f)
                drawLine(Color.White.copy(alpha = 0.5f), Offset(cx - size.width * 0.34f, cy), Offset(cx - size.width * 0.27f, cy), 3f)
                drawLine(Color.White.copy(alpha = 0.5f), Offset(cx + size.width * 0.27f, cy), Offset(cx + size.width * 0.34f, cy), 3f)
                rotate(roll, Offset(cx, cy)) { drawLine(col, Offset(cx - size.width * 0.12f, cy), Offset(cx + size.width * 0.12f, cy), 4f) }
            }

            focusPoint?.let { p ->
                Box(
                    Modifier.offset { IntOffset((p.x - with(density) { 32.dp.toPx() }).toInt(), (p.y - with(density) { 32.dp.toPx() }).toInt()) }
                        .size(64.dp).border(1.5.dp, IosYellow, RoundedCornerShape(4.dp))
                )
            }

            Box(Modifier.fillMaxSize().graphicsLayer { alpha = flashAnim.value }.background(Color.White))

            if (countdown > 0) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("$countdown", color = Color.White, fontSize = 110.sp, fontWeight = FontWeight.Light)
            }

            // Top bar (iOS layout): flash | chevron | settings
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(
                        when {
                            mode == Mode.VIDEO -> if (flash == ImageCapture.FLASH_MODE_ON) Ic.FLASH else Ic.FLASH_OFF
                            flash == ImageCapture.FLASH_MODE_AUTO -> Ic.FLASH_AUTO
                            flash == ImageCapture.FLASH_MODE_ON -> Ic.FLASH
                            else -> Ic.FLASH_OFF
                        }, active = flash != ImageCapture.FLASH_MODE_OFF
                    ) { cycleFlash() }
                    GlassIconButton(if (optionsOpen) Ic.CHEV_DOWN else Ic.CHEV_UP, 40.dp) { optionsOpen = !optionsOpen }
                    GlassIconButton(Ic.SETTINGS, active = panel == Panel.SETTINGS) { panel = if (panel == Panel.SETTINGS) Panel.NONE else Panel.SETTINGS }
                }
                AnimatedVisibility(optionsOpen, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Row(
                        Modifier.padding(top = 10.dp).glass(RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconButton(Ic.TIMER, 42.dp, settings.timerSec > 0) { settings.timerSec = when (settings.timerSec) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }; settings.save() }
                        GlassIconButton(Ic.FILTER, 42.dp, settings.filter != 0 || settings.onlineFilter.isNotEmpty() || settings.lutOn) { panel = Panel.FILTERS }
                        GlassIconButton(Ic.BEAUTY, 42.dp, settings.beauty) { panel = Panel.BEAUTY }
                        GlassIconButton(Ic.AI, 42.dp, settings.aiEnabled) { panel = Panel.AI }
                        if (mode == Mode.PRO) GlassIconButton(Ic.PRO, 42.dp, panel == Panel.PRO) { panel = Panel.PRO }
                    }
                }
                if (settings.timerSec > 0 && optionsOpen) Text("Timer ${settings.timerSec}s", color = IosYellow, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                Box(Modifier.padding(top = 10.dp)) {
                    androidx.compose.animation.AnimatedVisibility(isRecording || tlJob != null, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFFF3B30))) {
                            Text(if (isRecording) "●  ${fmt(recSeconds)}" else "●  $tlCount frames", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(savedMsg.isNotEmpty() && !isRecording && tlJob == null, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                        Row(Modifier.glass(RoundedCornerShape(50), strong = true).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppIcon(Ic.CHECK, Color(0xFF30D158), 16.dp)
                            Text(savedMsg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(busy, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                        Text(busyText, color = fg(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.glass(RoundedCornerShape(50), strong = true).padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
            }

            // Bottom controls (iOS layout)
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hint = when {
                    mode == Mode.PORTRAIT && !extOn -> "Background blur is applied after capture"
                    mode == Mode.HDR && !extOn -> "Hold steady: 3 exposures are merged"
                    mode == Mode.NIGHT && !extOn -> "Hold steady for low-light enhancement"
                    mode == Mode.TIMELAPSE -> "Takes a photo every ${settings.intervalSec}s"
                    else -> ""
                }
                if (hint.isNotEmpty()) Text(hint, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                ZoomRow({ zoom }, { minZoom }, { maxZoom }) { zoomTo(it) }
                ModeRow(mode, enabled = !locked) { mode = it }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(52.dp).glass(RoundedCornerShape(14.dp)).bounceClick { panel = Panel.GALLERY },
                        contentAlignment = Alignment.Center
                    ) {
                        val t = lastThumb
                        if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else AppIcon(Ic.GALLERY, fg(), 24.dp)
                    }
                    Shutter(red = mode == Mode.VIDEO || mode == Mode.TIMELAPSE, recording = isRecording || tlJob != null, busy = busy) { onShutter() }
                    Box(
                        Modifier.size(52.dp).graphicsLayer { rotationZ = flipAngle }.glass(CircleShape).bounceClick(enabled = !locked) {
                            flipRot += 180f
                            lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                        },
                        contentAlignment = Alignment.Center
                    ) { AppIcon(Ic.FLIP, fg(), 26.dp) }
                }
            }

            // Frosted backdrop behind panels
            AnimatedVisibility(panelOpen, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { closePanel() } }) {
                    backdrop?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (backdrop != null) 0.32f else 0.55f)))
                }
            }

            AnimatedVisibility(
                visible = panelOpen,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxHeight(0.64f).navigationBarsPadding(),
                enter = slideInVertically(spring(0.8f)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()
            ) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.BottomCenter) {
                    when (shownPanel) {
                        Panel.SETTINGS -> SettingsPanel(
                            settings, caps, qualities,
                            mapOf("HDR" to (extAvail[Mode.HDR] == true), "Night" to (extAvail[Mode.NIGHT] == true), "Portrait" to (extAvail[Mode.PORTRAIT] == true))
                        ) { panel = Panel.AI }
                        Panel.FILTERS -> FiltersPanel(
                            settings, hasLut, onlineSt, { lutPicker.launch(arrayOf("*/*")) },
                            { scope.launch { FilterStore.refresh(ctx, onlineSt) } },
                            { id ->
                                val f = onlineSt.filters.firstOrNull { it.id == id }
                                if (f != null) scope.launch {
                                    if (FilterStore.download(ctx, onlineSt, f)) { settings.onlineFilter = id; settings.filter = 0; settings.lutOn = false; toast("${f.name} downloaded") }
                                    else toast("Download failed")
                                }
                            }
                        )
                        Panel.BEAUTY -> BeautyPanel(settings)
                        Panel.AI -> AiPanel(
                            settings, aiKeys,
                            { url -> runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                            { p ->
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                                if (!t.isNullOrBlank()) aiKeys.setKey(p, t) else toast("Clipboard is empty")
                            },
                            { p ->
                                scope.launch {
                                    aiKeys.status[p] = "Checking connection…"
                                    val r = AiClient.connect(p, aiKeys.keys[p].orEmpty())
                                    r.onSuccess { aiKeys.setConnected(p, it); toast("${p.label} connected") }
                                        .onFailure { aiKeys.status[p] = it.message ?: "Connection failed" }
                                }
                            }
                        )
                        Panel.PRO -> {
                            val evr = camera?.cameraInfo?.exposureState
                            ProPanel(
                                pro, caps, evr?.exposureCompensationRange?.lower ?: 0, evr?.exposureCompensationRange?.upper ?: 0,
                                evr?.exposureCompensationStep?.toFloat() ?: 0f
                            ) { camera?.cameraControl?.setExposureCompensationIndex(it) }
                        }
                        else -> {}
                    }
                }
            }

            AnimatedVisibility(panel == Panel.GALLERY, enter = fadeIn() + scaleIn(initialScale = 0.92f), exit = fadeOut() + scaleOut(targetScale = 0.92f)) {
                GalleryScreen { panel = Panel.NONE; savedTick++ }
            }
        }
    }
}

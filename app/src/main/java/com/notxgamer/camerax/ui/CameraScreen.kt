package com.notxgamer.camerax.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.notxgamer.camerax.AppSettings
import com.notxgamer.camerax.CubeLut
import com.notxgamer.camerax.FilterLib
import com.notxgamer.camerax.PerfMode
import com.notxgamer.camerax.PostParams
import com.notxgamer.camerax.postProcess
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

private enum class Mode(val label: String, val ext: Int?) {
    PHOTO("PHOTO", null),
    PORTRAIT("PORTRAIT", ExtensionMode.BOKEH),
    NIGHT("NIGHT", ExtensionMode.NIGHT),
    HDR("HDR", ExtensionMode.HDR),
    PRO("PRO", null),
    VIDEO("VIDEO", null),
    TIMELAPSE("TIME-LAPSE", null)
}

private enum class Panel { NONE, SETTINGS, FILTERS, BEAUTY, PRO, GALLERY }

private fun granted(ctx: Context, perm: String) =
    ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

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

private fun applyPreviewFilter(pv: PreviewView, m: android.graphics.ColorMatrix?) {
    val tv = findTexture(pv) ?: return
    if (m == null) tv.setLayerType(View.LAYER_TYPE_NONE, null)
    else tv.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
}

private fun resSel(w: Int, h: Int) = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
    .setResolutionStrategy(ResolutionStrategy(android.util.Size(w, h), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
    .build()

@Composable
private fun CameraContent() {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val exec = remember { ContextCompat.getMainExecutor(ctx) }
    val analysisExec = remember { Executors.newSingleThreadExecutor() }
    val settings = remember { AppSettings(ctx) }
    val pro = remember { ProState() }
    val previewView = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var mode by remember { mutableStateOf(Mode.PHOTO) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var shownPanel by remember { mutableStateOf(Panel.SETTINGS) }
    var lens by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var extOn by remember { mutableStateOf(false) }
    var extAvail by remember { mutableStateOf(mapOf<Mode, Boolean>()) }
    var caps by remember { mutableStateOf(Caps()) }
    var qualities by remember { mutableStateOf("") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var linearZoom by remember { mutableFloatStateOf(0f) }
    var countdown by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var roll by remember { mutableFloatStateOf(0f) }
    var faces by remember { mutableStateOf<List<RectF>>(emptyList()) }
    var faceW by remember { mutableIntStateOf(0) }
    var faceH by remember { mutableIntStateOf(0) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var tlJob by remember { mutableStateOf<Job?>(null) }
    var tlCount by remember { mutableIntStateOf(0) }
    var lutVersion by remember { mutableIntStateOf(0) }

    val tracker = remember { FaceTracker { r, w, h -> faces = r; faceW = w; faceH = h } }
    val lut = remember(settings.lutOn, lutVersion) { if (settings.lutOn) CubeLut.load(ctx) else null }
    val hasLut = remember(lutVersion) { CubeLut.file(ctx).exists() && CubeLut.load(ctx) != null }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    fun closePanel() { panel = Panel.NONE; settings.save() }

    val lutPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (text != null && CubeLut.parse(text) != null) {
                CubeLut.file(ctx).writeText(text); settings.lutOn = true; lutVersion++; toast("LUT imported")
            } else toast("Invalid .cube LUT file")
        }
    }

    // Horizon sensor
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
            tracker.close(); analysisExec.shutdown(); settings.save()
        }
    }

    // (Re)bind camera whenever the pipeline-affecting inputs change.
    LaunchedEffect(lens, mode, settings.perf, settings.fps60, settings.uhd, settings.stabilize, settings.beauty) {
        tlJob?.cancel(); tlJob = null
        recording?.stop(); recording = null; isRecording = false
        faces = emptyList()
        try {
            val provider = ProcessCameraProvider.getInstance(ctx).await(exec)
            val extMgr = runCatching { ExtensionsManager.getInstanceAsync(ctx, provider).await(exec) }.getOrNull()
            val base = CameraSelector.Builder().requireLensFacing(lens).build()
            fun avail(m: Int) = runCatching { extMgr?.isExtensionAvailable(base, m) == true }.getOrDefault(false)
            extAvail = mapOf(Mode.PORTRAIT to avail(ExtensionMode.BOKEH), Mode.NIGHT to avail(ExtensionMode.NIGHT), Mode.HDR to avail(ExtensionMode.HDR))
            val c = readCaps(ctx, lens)
            caps = c

            var selector = base
            var extActive = false
            val em = mode.ext
            if (em != null && extAvail[mode] == true && extMgr != null) {
                selector = extMgr.getExtensionEnabledCameraSelector(base, em); extActive = true
            } else if (em != null && mode != Mode.NIGHT) {
                toast("${mode.label} is not supported by this camera")
                mode = Mode.PHOTO
                return@LaunchedEffect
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
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.fromOrderedList(order, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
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
            zs.observe(lifecycleOwner) { zoom = it.zoomRatio; minZoom = it.minZoomRatio; maxZoom = it.maxZoomRatio; linearZoom = it.linearZoom }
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

    // Camera2 interop: Pro mode manual controls and software night exposure.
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

    // Live preview filter (GPU layer paint on the preview texture).
    LaunchedEffect(camera, settings.filter, settings.brightness, settings.contrast, settings.saturation) {
        delay(350)
        applyPreviewFilter(
            previewView,
            if (FilterLib.isIdentity(settings.filter, settings.brightness, settings.contrast, settings.saturation)) null
            else FilterLib.combined(settings.filter, settings.brightness, settings.contrast, settings.saturation)
        )
    }

    LaunchedEffect(focusPoint) { if (focusPoint != null) { delay(900); focusPoint = null } }

    fun postParams(rollNow: Float, forPhoto: Boolean) = PostParams(
        filter = settings.filter, brightness = settings.brightness, contrast = settings.contrast, saturation = settings.saturation,
        lut = lut, beauty = settings.beauty && forPhoto, beautyLevel = settings.beautyLevel,
        rollDeg = if (settings.horizonLock && abs(rollNow) > 0.4f && abs(rollNow) < 40f) rollNow else null,
        night = mode == Mode.NIGHT && !extOn, maxSide = settings.maxProcessSide
    )

    fun shoot() {
        val ic = imageCapture ?: return
        val rollNow = roll
        scope.launch {
            busy = true
            val uri = capturePhoto(ctx, ic, exec, "Pictures/CameraX", "IMG")
            if (uri == null) toast("Photo failed") else {
                val p = postParams(rollNow, true)
                if (p.needed) toast(if (postProcess(ctx, uri, p)) "Photo saved" else "Saved (effects failed)") else toast("Photo saved")
            }
            busy = false
        }
    }

    fun toggleRecording() {
        val active = recording
        if (active != null) { active.stop(); recording = null; return }
        val vc = videoCapture ?: return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_${stamp()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/CameraX")
        }
        val opts = MediaStoreOutputOptions.Builder(ctx.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values).build()
        var pending = vc.output.prepareRecording(ctx, opts)
        if (granted(ctx, Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled()
        recording = pending.start(exec) { ev ->
            when (ev) {
                is VideoRecordEvent.Start -> isRecording = true
                is VideoRecordEvent.Finalize -> {
                    isRecording = false; recording = null
                    toast(if (ev.hasError()) "Video error: ${ev.error}" else "Video saved")
                }
                else -> {}
            }
        }
    }

    fun toggleTimelapse() {
        if (tlJob != null) { tlJob?.cancel(); tlJob = null; toast("Time-lapse stopped: $tlCount frames"); return }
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

    fun onShutter() = when (mode) {
        Mode.VIDEO -> if (isRecording) toggleRecording() else withTimer { toggleRecording() }
        Mode.TIMELAPSE -> toggleTimelapse()
        else -> withTimer { shoot() }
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
        scope.launch {
            for (i in 1..12) { cam.cameraControl.setZoomRatio(start + (target - start) * i / 12f); delay(16) }
        }
    }

    BackHandler(enabled = panel != Panel.NONE) { closePanel() }
    if (panel != Panel.NONE) shownPanel = panel
    val density = LocalDensity.current
    val locked = isRecording || tlJob != null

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
                            focusPoint = off
                            val p = previewView.meteringPointFactory.createPoint(off.x, off.y)
                            camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(p).build())
                        }
                    }
            )

            if (settings.beauty && faces.isNotEmpty() && faceW > 0) {
                Canvas(Modifier.fillMaxSize()) {
                    val sc = max(size.width / faceW, size.height / faceH)
                    val ox = (size.width - faceW * sc) / 2f; val oy = (size.height - faceH * sc) / 2f
                    val mirror = lens == CameraSelector.LENS_FACING_FRONT
                    faces.forEach { r ->
                        val l = if (mirror) 1f - r.right else r.left
                        val rr = if (mirror) 1f - r.left else r.right
                        drawRoundRect(
                            Color(0xFFFFD60A), Offset(ox + l * faceW * sc, oy + r.top * faceH * sc),
                            Size((rr - l) * faceW * sc, (r.bottom - r.top) * faceH * sc),
                            CornerRadius(28f), style = Stroke(3f)
                        )
                    }
                }
            }

            if (settings.grid) Canvas(Modifier.fillMaxSize()) {
                val c = Color.White.copy(alpha = 0.35f)
                for (i in 1..2) {
                    drawLine(c, Offset(size.width * i / 3f, 0f), Offset(size.width * i / 3f, size.height), 1.5f)
                    drawLine(c, Offset(0f, size.height * i / 3f), Offset(size.width, size.height * i / 3f), 1.5f)
                }
            }

            if (settings.horizonLevel) Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f; val cy = size.height / 2f
                val level = abs(roll) < 1f
                val col = if (level) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.8f)
                drawLine(Color.White.copy(alpha = 0.5f), Offset(cx - size.width * 0.34f, cy), Offset(cx - size.width * 0.27f, cy), 3f)
                drawLine(Color.White.copy(alpha = 0.5f), Offset(cx + size.width * 0.27f, cy), Offset(cx + size.width * 0.34f, cy), 3f)
                rotate(roll, Offset(cx, cy)) {
                    drawLine(col, Offset(cx - size.width * 0.12f, cy), Offset(cx + size.width * 0.12f, cy), 4f)
                }
            }

            focusPoint?.let { p ->
                Box(
                    Modifier.offset { IntOffset((p.x - with(density) { 32.dp.toPx() }).toInt(), (p.y - with(density) { 32.dp.toPx() }).toInt()) }
                        .size(64.dp).border(2.dp, Accent, CircleShape)
                )
            }

            if (countdown > 0) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("$countdown", color = Color.White, fontSize = 110.sp, fontWeight = FontWeight.Light)
            }

            // Top bar
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                GlassButton(
                    when {
                        mode == Mode.VIDEO -> "T"
                        flash == ImageCapture.FLASH_MODE_AUTO -> "A⚡"
                        else -> "⚡"
                    },
                    active = flash != ImageCapture.FLASH_MODE_OFF
                ) { cycleFlash() }
                GlassButton(if (settings.timerSec == 0) "⏱" else "${settings.timerSec}s", active = settings.timerSec > 0) {
                    settings.timerSec = when (settings.timerSec) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }; settings.save()
                }
                GlassButton("FX", active = panel == Panel.FILTERS || settings.filter != 0 || settings.lutOn) {
                    panel = if (panel == Panel.FILTERS) Panel.NONE else Panel.FILTERS
                }
                GlassButton("☺", active = settings.beauty) { panel = if (panel == Panel.BEAUTY) Panel.NONE else Panel.BEAUTY }
                if (mode == Mode.PRO) GlassButton("≡", active = panel == Panel.PRO) { panel = if (panel == Panel.PRO) Panel.NONE else Panel.PRO }
                GlassButton("⚙", active = panel == Panel.SETTINGS) { panel = if (panel == Panel.SETTINGS) Panel.NONE else Panel.SETTINGS }
            }

            if (isRecording) Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp).glass(RoundedCornerShape(50))) {
                Text("● REC", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            }
            if (tlJob != null) Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp).glass(RoundedCornerShape(50))) {
                Text("● $tlCount frames", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            }
            if (busy) Box(Modifier.align(Alignment.Center).glass(RoundedCornerShape(50), strong = true)) {
                Text("Processing…", color = fg(), fontSize = 14.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
            }

            // Bottom controls
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(1f, 2f, 4f, 8f).filter { it >= minZoom - 0.01f && it <= maxZoom + 0.01f }.forEach { z ->
                        GlassPill(if (z == 1f) "1x" else "${z.toInt()}x", abs(zoom - z) < 0.15f) { zoomTo(z) }
                    }
                    GlassPill("%.1fx".format(zoom), true) {}
                }
                if (maxZoom > minZoom + 0.05f) Slider(
                    value = linearZoom, onValueChange = { camera?.cameraControl?.setLinearZoom(it) },
                    modifier = Modifier.fillMaxWidth(0.72f),
                    colors = SliderDefaults.colors(thumbColor = accent(), activeTrackColor = accent(), inactiveTrackColor = fg().copy(alpha = 0.25f))
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(Mode.values().toList()) { m ->
                        val unsupported = m.ext != null && m != Mode.NIGHT && extAvail[m] == false
                        GlassPill(m.label, mode == m, dim = unsupported) { if (!locked) mode = m }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassButton("▦", size = 48.dp) { panel = Panel.GALLERY }
                    val red = mode == Mode.VIDEO || mode == Mode.TIMELAPSE
                    Box(
                        Modifier.size(78.dp).border(4.dp, fg(), CircleShape).padding(7.dp)
                            .background(if (red) Color(0xFFFF453A) else fg(), if (locked) RoundedCornerShape(14.dp) else CircleShape)
                            .pointerInput(mode, isRecording, tlJob, imageCapture, videoCapture, settings.timerSec) { detectTapGestures { onShutter() } }
                    )
                    GlassButton("⟲", size = 48.dp) {
                        if (!locked) lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                    }
                }
            }

            AnimatedVisibility(
                visible = panel != Panel.NONE && panel != Panel.GALLERY,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxHeight(0.62f).navigationBarsPadding(),
                enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()
            ) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.BottomCenter) {
                    when (shownPanel) {
                        Panel.SETTINGS -> SettingsPanel(
                            settings, caps, qualities,
                            mapOf("HDR" to (extAvail[Mode.HDR] == true), "Night" to (extAvail[Mode.NIGHT] == true), "Portrait" to (extAvail[Mode.PORTRAIT] == true))
                        )
                        Panel.FILTERS -> FiltersPanel(settings, hasLut) { lutPicker.launch(arrayOf("*/*")) }
                        Panel.BEAUTY -> BeautyPanel(settings)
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

            if (panel == Panel.GALLERY) GalleryScreen { panel = Panel.NONE }
        }
    }
}

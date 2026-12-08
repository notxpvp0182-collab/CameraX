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
import androidx.camera.core.UseCaseGroup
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as CColorMatrix
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.filter
import android.os.Handler
import android.os.Looper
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
import com.notxgamer.camerax.Lenses
import androidx.compose.ui.graphics.drawscope.scale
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
    PORTRAIT("PORTRAIT", ExtensionMode.BOKEH), FILTERS("FILTERS", null), NIGHT("NIGHT", ExtensionMode.NIGHT),
    HDR("HDR", ExtensionMode.HDR), PRO("PRO", null)
}

private enum class Panel { NONE, SETTINGS, FILTERS, BEAUTY, PRO, AI, GALLERY }

class FaceState {
    var patches by mutableStateOf<List<FaceOverlay>>(emptyList())
    var layer by mutableStateOf<ImageBitmap?>(null)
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

private fun resSel(longSide: Int, wide: Boolean) = ResolutionSelector.Builder()
    .setAspectRatioStrategy(if (wide) AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY else AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
    .setResolutionStrategy(
        ResolutionStrategy(android.util.Size(longSide, if (wide) longSide * 9 / 16 else longSide * 3 / 4), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
    ).build()

private class FItem(val name: String, val kind: Int, val id: Int, val onlineId: String, val matrix: FloatArray, val emoji: String = "")

@Composable
private fun FaceLayer(st: FaceState, fill: Boolean, front: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val fw = st.w; val fh = st.h
        if (fw <= 0 || fh <= 0) return@Canvas
        val sc = if (fill) max(size.width / fw, size.height / fh) else minOf(size.width / fw, size.height / fh)
        val ox = (size.width - fw * sc) / 2f; val oy = (size.height - fh * sc) / 2f
        st.layer?.let { lay ->
            val off = IntOffset(ox.roundToInt(), oy.roundToInt()); val dst = IntSize((fw * sc).roundToInt(), (fh * sc).roundToInt())
            if (front) scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f)) { drawImage(lay, dstOffset = off, dstSize = dst) }
            else drawImage(lay, dstOffset = off, dstSize = dst)
        }
        st.patches.forEach { o ->
            drawImage(
                o.img,
                dstOffset = IntOffset((ox + o.rect.left * fw * sc).roundToInt(), (oy + o.rect.top * fh * sc).roundToInt()),
                dstSize = IntSize(((o.rect.right - o.rect.left) * fw * sc).roundToInt().coerceAtLeast(1), ((o.rect.bottom - o.rect.top) * fh * sc).roundToInt().coerceAtLeast(1))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilterCarousel(items: List<FItem>, selected: Int, tabKey: Int, onSelect: (Int) -> Unit, onStore: () -> Unit) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val half = (LocalConfiguration.current.screenWidthDp / 2 - 31).coerceAtLeast(0)
    val fling = rememberSnapFlingBehavior(state)
    LaunchedEffect(tabKey) { state.scrollToItem(selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    fun centerIndex(): Int {
        val info = state.layoutInfo
        val c = (info.viewportStartOffset + info.viewportEndOffset) / 2f
        return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - c) }?.index ?: 0
    }
    LaunchedEffect(state, tabKey) {
        var was = false
        snapshotFlow { state.isScrollInProgress }.collect { now ->
            if (was && !now) {
                val i = centerIndex()
                if (i < items.size && i != selected) onSelect(i)
            }
            was = now
        }
    }
    LazyRow(
        state = state, flingBehavior = fling, horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = half.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(items) { i, it ->
            val sel = i == selected
            val sz by animateDpAsState(if (sel) 62.dp else 48.dp, spring(0.65f), label = "fc")
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bounceClick { scope.launch { state.animateScrollToItem(i) } }) {
                Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                    val ring = Modifier.size(sz).border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.5f), CircleShape).clip(CircleShape)
                    if (it.emoji.isNotEmpty() || it.kind == 0) Box(ring.background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        if (it.emoji.isNotEmpty()) Text(it.emoji, fontSize = 22.sp) else Text("✕", color = Color.White, fontSize = 16.sp)
                    } else Canvas(ring) {
                        drawCircle(
                            brush = Brush.linearGradient(listOf(Color(0xFFFF9A44), Color(0xFFFC6076), Color(0xFF6A82FB), Color(0xFF30D5C8))),
                            colorFilter = ColorFilter.colorMatrix(CColorMatrix(it.matrix))
                        )
                    }
                }
                Text(it.name, color = if (sel) IosYellow else Color.White.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1)
            }
        }
        item { Box(Modifier.size(48.dp).glass(CircleShape).bounceClick { onStore() }, contentAlignment = Alignment.Center) { AppIcon(Ic.PRO, Color.White, 20.dp) } }
    }
}

@Composable
private fun ZoomRow(zoom: () -> Float, minZ: () -> Float, maxZ: () -> Float, onZoom: (Float) -> Unit) {
    val z = zoom()
    val presets = listOf(0.5f, 1f, 2f, 4f, 8f, 16f, 32f, 50f, 100f).filter { it >= minZ() - 0.01f && it <= maxZ() + 0.01f }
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
private fun Shutter(red: Boolean, recording: Boolean, busy: Boolean, onTap: () -> Unit, onHold: (() -> Unit)?, onRelease: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val rel by rememberUpdatedState(onRelease)
    var pressed by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (pressed) 0.88f else 1f, spring(0.45f), label = "sh")
    val inner by animateDpAsState(if (recording) 30.dp else 62.dp, spring(0.55f), label = "in")
    val corner by animateDpAsState(if (recording) 8.dp else 31.dp, spring(0.7f), label = "co")
    Box(
        Modifier.size(80.dp).graphicsLayer { scaleX = sc; scaleY = sc }.border(4.dp, Color.White, CircleShape)
            .pointerInput(onHold != null) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false; rel() },
                    onTap = { tap() },
                    onLongPress = if (onHold != null) { _ -> hold?.invoke() } else null
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(inner).graphicsLayer { alpha = if (busy) 0.5f else 1f }.background(if (red) Color(0xFFFF3B30) else Color.White, RoundedCornerShape(corner)))
    }
}

@Composable
private fun CameraContent() {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val exec = remember { ContextCompat.getMainExecutor(ctx) }
    val analysisExec = remember { Executors.newSingleThreadExecutor() }
    val settings = remember { AppSettings(ctx) }
    val aiKeys = remember { AiKeys(ctx) }
    val onlineSt = remember { OnlineFilterState() }
    val pro = remember { ProState() }
    val faceState = remember { FaceState() }
    val glParams = remember { GlParams() }
    var glFailed by remember { mutableStateOf(false) }
    val processor = remember { VideoGlProcessor(glParams) { mainHandler.post { glFailed = true } } }
    val editMutex = remember { Mutex() }
    val sound = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK); load(MediaActionSound.START_VIDEO_RECORDING); load(MediaActionSound.STOP_VIDEO_RECORDING) } }
    val previewView = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }

    var mode by remember { mutableStateOf(Mode.PHOTO) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var shownPanel by remember { mutableStateOf(Panel.SETTINGS) }
    var optionsOpen by remember { mutableStateOf(false) }
    var fxBar by remember { mutableStateOf(false) }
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
    var extraZoom by remember { mutableFloatStateOf(1f) }
    var countdown by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var pendingEdits by remember { mutableIntStateOf(0) }
    var roll by remember { mutableFloatStateOf(0f) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusLocked by remember { mutableStateOf(false) }
    var tlJob by remember { mutableStateOf<Job?>(null) }
    var tlCount by remember { mutableIntStateOf(0) }
    var lutVersion by remember { mutableIntStateOf(0) }
    var savedTick by remember { mutableIntStateOf(0) }
    var flashTick by remember { mutableIntStateOf(0) }
    var lastThumb by remember { mutableStateOf<ImageBitmap?>(null) }
    var backdrop by remember { mutableStateOf<ImageBitmap?>(null) }
    var flipRot by remember { mutableFloatStateOf(0f) }
    var activeLut by remember { mutableStateOf<CubeLut?>(null) }
    var glLatch by remember { mutableStateOf(false) }
    val flashAnim = remember { Animatable(0f) }
    val flipAngle by animateFloatAsState(flipRot, spring(0.7f), label = "flip")
    val extraAnim = animateFloatAsState(extraZoom, spring(0.8f), label = "xz")

    val tracker = remember {
        FaceTracker({
            TrackCfg(
                if (settings.beauty) settings.beautyLevel else 0f, lens == CameraSelector.LENS_FACING_FRONT,
                if ((mode == Mode.PORTRAIT && !extOn) || ((mode == Mode.VIDEO || mode == Mode.FILTERS) && settings.videoPortrait)) settings.portraitBlur else 0f,
                settings.lensId
            )
        }) { r ->
            faceState.patches = r.patches; faceState.layer = r.layer?.asImageBitmap(); faceState.w = r.w; faceState.h = r.h
            glParams.overlay = r.layer; glParams.faceOn = r.patches.isNotEmpty()
        }
    }
    val hasLut = remember(lutVersion) { CubeLut.file(ctx).exists() }
    val videoMode = mode == Mode.VIDEO || mode == Mode.FILTERS
    val filterActive = settings.filter != 0 || settings.onlineFilter.isNotEmpty() ||
        !FilterLib.isIdentity(0, settings.brightness, settings.contrast, settings.saturation)

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    fun closePanel() { panel = Panel.NONE; settings.save() }

    var fxTab by remember { mutableIntStateOf(0) }
    val fItems = remember(fxTab, onlineSt.filters.size, onlineSt.downloaded.size) {
        val l = ArrayList<FItem>()
        if (fxTab == 0) {
            l.add(FItem("None", 0, 0, "", FilterLib.preset(0).array))
            Lenses.names.forEachIndexed { i, n -> l.add(FItem(n, 1, i + 1, "", FilterLib.preset(0).array, Lenses.emoji[i])) }
            onlineSt.filters.filter { it.id in onlineSt.downloaded }.forEach { l.add(FItem(it.name, 2, 0, it.id, it.matrix)) }
        } else FilterLib.names.forEachIndexed { i, n -> l.add(FItem(n, 3, i, "", FilterLib.preset(i).array)) }
        l
    }
    val selectedFilter = fItems.indexOfFirst {
        when (it.kind) {
            0 -> settings.lensId == 0 && settings.onlineFilter.isEmpty()
            1 -> settings.lensId == it.id
            2 -> settings.lensId == 0 && settings.onlineFilter == it.onlineId
            else -> settings.filter == it.id
        }
    }.coerceAtLeast(0)

    LaunchedEffect(Unit) {
        FilterStore.loadCached(ctx, onlineSt)
        FilterStore.refresh(ctx, onlineSt)
        onlineSt.filters.toList().filter { it.id !in onlineSt.downloaded }.forEach { FilterStore.download(ctx, onlineSt, it) }
    }
    LaunchedEffect(savedTick) { lastThumb = loadLatestThumb(ctx) }
    LaunchedEffect(flashTick) { if (flashTick > 0) { flashAnim.snapTo(0.75f); flashAnim.animateTo(0f, tween(260)) } }
    LaunchedEffect(savedMsg) { if (savedMsg.isNotEmpty()) { delay(2500); savedMsg = "" } }
    LaunchedEffect(glFailed) { if (glFailed) toast("GPU video effects unavailable on this device. Recording without filters.") }
    LaunchedEffect(settings.fullPreview) {
        previewView.scaleType = if (settings.fullPreview) PreviewView.ScaleType.FILL_CENTER else PreviewView.ScaleType.FIT_CENTER
    }
    LaunchedEffect(mode, filterActive, settings.beauty, settings.horizonLock, settings.lensId, settings.videoPortrait) {
        if (!videoMode) glLatch = false
        else if (filterActive || settings.beauty || settings.horizonLock || settings.lensId != 0 || settings.videoPortrait) glLatch = true
    }
    LaunchedEffect(settings.onlineFilter, settings.lutOn, lutVersion, onlineSt.filters.size, onlineSt.downloaded.size) {
        activeLut = withContext(Dispatchers.IO) {
            if (settings.onlineFilter.isNotEmpty()) FilterStore.lut(ctx, onlineSt, settings.onlineFilter)
            else if (settings.lutOn) CubeLut.load(ctx) else null
        }
    }
    LaunchedEffect(panel) {
        if (panel != Panel.NONE && panel != Panel.GALLERY && panel != Panel.BEAUTY) {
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

    val tracker0 = tracker
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = e.values[0]; val y = e.values[1]
                if (sqrt(x * x + y * y) < 3f || abs(x) > abs(y)) return
                val a = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
                roll += (a - roll) * 0.15f
                glParams.roll = roll
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }

    DisposableEffect(Unit) {
        onDispose {
            recording?.stop(); recording = null
            tracker0.close(); analysisExec.shutdown(); sound.release(); processor.shutdown(); settings.save()
        }
    }

    val needGl = videoMode && glLatch && !glFailed
    LaunchedEffect(lens, mode, settings.perf, settings.fps60, settings.uhd, settings.stabilize, settings.beauty, needGl, settings.lensId != 0, settings.videoPortrait) {
        tlJob?.cancel(); tlJob = null
        recording?.stop(); recording = null; isRecording = false
        faceState.patches = emptyList(); faceState.layer = null; glParams.overlay = null
        extraZoom = 1f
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
            val needAnalysis = settings.beauty || settings.lensId != 0 || (mode == Mode.PORTRAIT && !extActive) || (videoMode && settings.videoPortrait)

            val perf = settings.perf
            val wide = videoMode
            val prevLong = when (perf) { PerfMode.LOW -> 960; PerfMode.BALANCED -> 1280; PerfMode.HIGH -> 1920 }
            val preview = Preview.Builder().setResolutionSelector(resSel(prevLong, wide)).build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = if (needAnalysis && !extActive) {
                ImageAnalysis.Builder()
                    .setResolutionSelector(resSel(if (perf == PerfMode.LOW) 320 else 480, wide))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    .also { it.setAnalyzer(analysisExec, tracker0) }
            } else null

            val cases = ArrayList<UseCase>()
            cases.add(preview)
            if (videoMode) {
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
                    .setTargetVideoEncodingBitRate(bitrate).build()
                val vb = VideoCapture.Builder(recorder)
                val x = Camera2Interop.Extender(vb)
                if (settings.stabilize && c.stabilization)
                    x.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)
                if (settings.fps60 && c.fps60)
                    x.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(60, 60))
                val vc = vb.build()
                videoCapture = vc; cases.add(vc)
            } else videoCapture = null
            if (mode != Mode.VIDEO) {
                val imgLong = when (perf) { PerfMode.LOW -> 1280; PerfMode.BALANCED -> 1920; PerfMode.HIGH -> 4000 }
                val ic = ImageCapture.Builder()
                    .setCaptureMode(if (perf == PerfMode.HIGH) ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY else ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(resSel(imgLong, wide))
                    .setJpegQuality(settings.jpegQuality).setFlashMode(flash).build()
                imageCapture = ic; cases.add(ic)
            } else imageCapture = null

            fun tryBind(list: List<UseCase>, gl: Boolean): Camera? = try {
                provider.unbindAll()
                val b = UseCaseGroup.Builder()
                list.forEach { b.addUseCase(it) }
                if (gl) b.addEffect(processor.createEffect())
                provider.bindToLifecycle(lifecycleOwner, selector, b.build())
            } catch (e: Exception) { null }

            var usedAnalysis = analysis != null
            var cam = if (analysis != null) tryBind(cases + analysis, needGl) else null
            if (cam == null) { usedAnalysis = false; cam = tryBind(cases, needGl) }
            if (cam == null && needGl) { glFailed = true; cam = tryBind(cases, false) }
            if (cam == null) throw IllegalStateException("This camera mode is not supported on this device")
            if (analysis != null && !usedAnalysis) toast("Live effects preview unavailable in this mode")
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

    // Live filter: GPU layer on the preview + the same matrix to the video GPU pipeline.
    LaunchedEffect(camera, settings.filter, settings.onlineFilter, settings.brightness, settings.contrast, settings.saturation, onlineSt.filters.size) {
        val of = onlineSt.filters.firstOrNull { it.id == settings.onlineFilter }
        val m: ColorMatrix? = when {
            of != null -> ColorMatrix(of.matrix).also {
                it.postConcat(FilterLib.contrast(settings.contrast))
                it.postConcat(ColorMatrix().apply { setSaturation(settings.saturation) })
                it.postConcat(FilterLib.brightness(settings.brightness))
            }
            !filterActive -> null
            else -> FilterLib.combined(settings.filter, settings.brightness, settings.contrast, settings.saturation)
        }
        glParams.matrix = (m ?: ColorMatrix()).array.copyOf()
        delay(300)
        applyPreviewFilter(previewView, m)
    }
    LaunchedEffect(settings.beauty, settings.beautyLevel, settings.horizonLock) {
        glParams.beauty = if (settings.beauty) settings.beautyLevel else 0f
        glParams.lockHorizon = settings.horizonLock
    }

    LaunchedEffect(focusPoint) { if (focusPoint != null) { delay(900); focusPoint = null } }

    // Re-focus on the centre subject after zooming settles (DSLR-like subject focus).
    LaunchedEffect((zoom * extraZoom * 4f).toInt()) {
        delay(700)
        if (settings.autoSubjectFocus && !focusLocked && countdown == 0 && previewView.width > 0) {
            val p = previewView.meteringPointFactory.createPoint(previewView.width / 2f, previewView.height / 2f)
            camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(p).build())
        }
    }

    fun postParams(rollNow: Float, m: Mode, ext: Boolean, hdrTone: Boolean, ai: AiAdjust?, crop: Float) = PostParams(
        filter = settings.filter, brightness = settings.brightness, contrast = settings.contrast, saturation = settings.saturation,
        lut = activeLut, beauty = settings.beauty, beautyLevel = settings.beautyLevel,
        rollDeg = if (settings.horizonLock && abs(rollNow) > 0.4f && abs(rollNow) < 40f) rollNow else null,
        night = m == Mode.NIGHT && !ext, maxSide = settings.maxProcessSide,
        portraitBlur = if (m == Mode.PORTRAIT && !ext) settings.portraitBlur else null,
        autoEnhance = settings.aiLocal, ai = ai, jpegQuality = settings.jpegQuality, hdrTone = hdrTone,
        cropZoom = crop, aiStrength = settings.aiStrength, lens = settings.lensId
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

    // Enhancement runs in the background so the next shot is never blocked.
    fun enhanceInBackground(uri: Uri, rollNow: Float, m: Mode, ext: Boolean, hdrTone: Boolean, crop: Float) {
        scope.launch {
            pendingEdits++
            try {
                editMutex.withLock {
                    var ai: AiAdjust? = null
                    if (settings.aiEnabled) {
                        val order = if (settings.aiProvider == "AUTO") aiKeys.connected()
                        else listOfNotNull(runCatching { AiProvider.valueOf(settings.aiProvider) }.getOrNull()).filter { aiKeys.models[it]?.isNotEmpty() == true }
                        if (order.isEmpty()) toast("Connect an AI provider in AI settings") else {
                            val jpg = withContext(Dispatchers.Default) { jpegForAi(ctx, uri) }
                            if (jpg != null) for (pv in order) {
                                ai = AiClient.analyze(pv, aiKeys.keys[pv].orEmpty(), aiKeys.models[pv].orEmpty(), jpg)
                                if (ai != null) break
                            }
                            if (ai == null) toast("AI unavailable, used on-device enhance")
                        }
                    }
                    val p = postParams(rollNow, m, ext, hdrTone, ai, crop)
                    if (p.needed) {
                        if (settings.keepOriginal) withContext(Dispatchers.IO) { copyToOriginals(ctx, uri, "ORIG_${stamp()}") }
                        if (!postProcess(ctx, uri, p)) toast("Some effects failed")
                    }
                }
            } finally { pendingEdits--; savedTick++ }
        }
    }

    fun shoot() {
        val ic = imageCapture ?: return
        if (busy) return
        val rollNow = roll; val m = mode; val ext = extOn; val front = lens == CameraSelector.LENS_FACING_FRONT
        val crop = extraZoom
        scope.launch {
            busy = true
            if (settings.shutterSound) sound.play(MediaActionSound.SHUTTER_CLICK)
            if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            flashTick++
            var hdrTone = false
            val uri: Uri? = if (m == Mode.HDR && !ext) {
                val (u, bracketed) = captureHdr(ic); hdrTone = !bracketed; u
            } else capturePhoto(ctx, ic, exec, "Pictures/CameraX", "IMG", front && settings.mirrorFront)
            busy = false
            if (uri == null) { toast("Photo failed"); return@launch }
            savedTick++
            enhanceInBackground(uri, rollNow, m, ext, hdrTone, crop)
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
        val opts = MediaStoreOutputOptions.Builder(ctx.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build()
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

    fun onShutterTap() {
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

    // Total zoom = hardware zoom x software extra zoom (photos only), up to 100x.
    fun setTotal(t: Float, animate: Boolean) {
        val cam = camera ?: return
        val cap = if (videoMode) maxZoom else 100f
        val tt = t.coerceIn(minZoom, max(cap, minZoom))
        if (tt <= maxZoom + 0.001f) {
            extraZoom = 1f
            if (animate) { val start = zoom; scope.launch { for (i in 1..12) { cam.cameraControl.setZoomRatio(start + (tt - start) * i / 12f); delay(16) } } }
            else cam.cameraControl.setZoomRatio(tt)
        } else {
            extraZoom = tt / maxZoom
            cam.cameraControl.setZoomRatio(maxZoom)
        }
    }

    BackHandler(enabled = panel != Panel.NONE) { closePanel() }
    if (panel != Panel.NONE && panel != Panel.BEAUTY) shownPanel = panel
    val density = LocalDensity.current
    val locked = isRecording || tlJob != null || busy
    val panelOpen = panel != Panel.NONE && panel != Panel.GALLERY && panel != Panel.BEAUTY

    CompositionLocalProvider(LocalLight provides settings.lightTheme) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.fillMaxSize().graphicsLayer { scaleX = extraAnim.value; scaleY = extraAnim.value }) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                FaceLayer(faceState, settings.fullPreview, lens == CameraSelector.LENS_FACING_FRONT)
            }

            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, z, _ -> setTotal(zoom * extraZoom * z, false) }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { off ->
                                if (panel != Panel.NONE) { closePanel(); return@detectTapGestures }
                                optionsOpen = false
                                if (focusLocked) { camera?.cameraControl?.cancelFocusAndMetering(); focusLocked = false }
                                focusPoint = off
                                val ez = extraZoom
                                val cx = previewView.width / 2f; val cy = previewView.height / 2f
                                val p = previewView.meteringPointFactory.createPoint(cx + (off.x - cx) / ez, cy + (off.y - cy) / ez)
                                camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(p).build())
                            },
                            onLongPress = { off ->
                                focusPoint = off; focusLocked = true
                                if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val ez = extraZoom
                                val cx = previewView.width / 2f; val cy = previewView.height / 2f
                                val p = previewView.meteringPointFactory.createPoint(cx + (off.x - cx) / ez, cy + (off.y - cy) / ez)
                                camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(p).disableAutoCancel().build())
                            }
                        )
                    }
            )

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
                    Modifier.offset { IntOffset((p.x - with(density) { 36.dp.toPx() }).toInt(), (p.y - with(density) { 36.dp.toPx() }).toInt()) }
                        .size(72.dp).border(1.5.dp, IosYellow, RoundedCornerShape(4.dp))
                )
            }
            if (focusLocked) Text(
                "AE/AF LOCK", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 110.dp).clip(RoundedCornerShape(6.dp)).background(IosYellow).padding(horizontal = 10.dp, vertical = 3.dp)
            )

            Box(Modifier.fillMaxSize().graphicsLayer { alpha = flashAnim.value }.background(Color.White))

            if (countdown > 0) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("$countdown", color = Color.White, fontSize = 110.sp, fontWeight = FontWeight.Light)
            }

            // Top bar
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
                        GlassIconButton(Ic.FILTER, 42.dp, fxBar || mode == Mode.FILTERS) { fxBar = !fxBar }
                        GlassIconButton(Ic.BEAUTY, 42.dp, settings.beauty || panel == Panel.BEAUTY) { panel = if (panel == Panel.BEAUTY) Panel.NONE else Panel.BEAUTY }
                        if (videoMode) GlassIconButton(Ic.BLUR, 42.dp, settings.videoPortrait) { settings.videoPortrait = !settings.videoPortrait; settings.save() }
                        GlassIconButton(Ic.AI, 42.dp, settings.aiEnabled || settings.aiLocal) {
                            val on = !(settings.aiEnabled || settings.aiLocal)
                            settings.aiLocal = on; settings.aiEnabled = on && aiKeys.connected().isNotEmpty(); settings.save()
                            toast(if (on) "AI auto-enhance ON" else "AI auto-enhance OFF")
                        }
                        if (mode == Mode.PRO) GlassIconButton(Ic.PRO, 42.dp, panel == Panel.PRO) { panel = Panel.PRO }
                    }
                }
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
                    androidx.compose.animation.AnimatedVisibility(pendingEdits > 0 && !isRecording && savedMsg.isEmpty(), enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                        Row(Modifier.glass(RoundedCornerShape(50), strong = true).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppIcon(Ic.AI, IosYellow, 14.dp)
                            Text("Enhancing $pendingEdits…", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Bottom controls
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hint = when {
                    mode == Mode.FILTERS -> "Swipe to choose a filter · tap for photo · hold for video"
                    mode == Mode.PORTRAIT && !extOn -> "Background blur is applied after capture"
                    mode == Mode.HDR && !extOn -> "Hold steady: 3 exposures are merged"
                    mode == Mode.NIGHT && !extOn -> "Hold steady for low-light enhancement"
                    mode == Mode.TIMELAPSE -> "Takes a photo every ${settings.intervalSec}s"
                    extraZoom > 1.05f && videoMode -> ""
                    else -> ""
                }
                androidx.compose.animation.AnimatedVisibility(mode == Mode.FILTERS || fxBar, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPill("LENSES", fxTab == 0) { fxTab = 0 }
                            GlassPill("iOS", fxTab == 1) { fxTab = 1 }
                        }
                        FilterCarousel(
                            fItems, selectedFilter, fxTab,
                            { i ->
                                val it = fItems[i]
                                when (it.kind) {
                                    0 -> { settings.lensId = 0; settings.onlineFilter = "" }
                                    1 -> settings.lensId = it.id
                                    2 -> { settings.onlineFilter = it.onlineId; settings.filter = 0; settings.lutOn = false }
                                    else -> { settings.filter = it.id; settings.onlineFilter = ""; settings.lutOn = false }
                                }
                                if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            { panel = Panel.FILTERS }
                        )
                    }
                }
                ZoomRow({ zoom * extraZoom }, { minZoom }, { if (videoMode) maxZoom else maxZoom * 100f }) { setTotal(it, true) }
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
                    Shutter(
                        red = mode == Mode.VIDEO || mode == Mode.TIMELAPSE || (mode == Mode.FILTERS && isRecording),
                        recording = isRecording || tlJob != null, busy = busy,
                        onTap = { onShutterTap() },
                        onHold = if (mode == Mode.FILTERS) ({ if (!isRecording) toggleRecording() }) else null,
                        onRelease = { if (mode == Mode.FILTERS && isRecording) toggleRecording() }
                    )
                    Box(
                        Modifier.size(52.dp).graphicsLayer { rotationZ = flipAngle }.glass(CircleShape).bounceClick(enabled = !locked) {
                            flipRot += 180f
                            lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                        },
                        contentAlignment = Alignment.Center
                    ) { AppIcon(Ic.FLIP, fg(), 26.dp) }
                }
            }

            // Compact live beauty card (no dim: you see the preview while adjusting)
            AnimatedVisibility(
                panel == Panel.BEAUTY, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 236.dp),
                enter = slideInVertically(spring(0.8f)) { it / 2 } + fadeIn(), exit = fadeOut()
            ) { BeautyCard(settings) { closePanel() } }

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
                        Panel.FILTERS -> FiltersPanel(settings, hasLut) { lutPicker.launch(arrayOf("*/*")) }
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

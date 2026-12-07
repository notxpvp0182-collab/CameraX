package com.notxgamer.camerax.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Locale

private enum class Mode { PHOTO, VIDEO }

private fun granted(ctx: Context, perm: String) =
    ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

@Composable
fun CameraScreen() {
    val ctx = LocalContext.current
    var hasCamera by remember { mutableStateOf(granted(ctx, Manifest.permission.CAMERA)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasCamera = it[Manifest.permission.CAMERA] == true || granted(ctx, Manifest.permission.CAMERA) }

    LaunchedEffect(Unit) {
        if (!hasCamera) launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
    }

    if (hasCamera) CameraContent() else Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text("Camera permission required", color = Color.White, fontSize = 16.sp)
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun CameraContent() {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember { ContextCompat.getMainExecutor(ctx) }
    val previewView = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var mode by remember { mutableStateOf(Mode.PHOTO) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    // (Re)bind use cases whenever lens or mode changes.
    LaunchedEffect(lensFacing, mode) {
        recording?.stop(); recording = null; isRecording = false
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            try {
                provider.unbindAll()
                if (mode == Mode.PHOTO) {
                    val ic = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(flash)
                        .build()
                    imageCapture = ic; videoCapture = null
                    camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, ic)
                } else {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.fromOrderedList(
                                listOf(Quality.FHD, Quality.HD, Quality.SD),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                            )
                        ).build()
                    val vc = VideoCapture.withOutput(recorder)
                    videoCapture = vc; imageCapture = null
                    camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                }
                camera?.cameraInfo?.zoomState?.observe(lifecycleOwner) {
                    zoom = it.zoomRatio; minZoom = it.minZoomRatio; maxZoom = it.maxZoomRatio
                }
                camera?.cameraControl?.enableTorch(mode == Mode.VIDEO && flash == ImageCapture.FLASH_MODE_ON)
            } catch (e: Exception) {
                toast("Camera error: ${e.message}")
            }
        }, mainExecutor)
    }

    DisposableEffect(Unit) {
        onDispose { recording?.stop(); recording = null }
    }

    fun nameNow() = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(System.currentTimeMillis())

    fun takePhoto() {
        val ic = imageCapture ?: return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "IMG_${nameNow()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/CameraX")
        }
        val opts = ImageCapture.OutputFileOptions.Builder(
            ctx.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).build()
        ic.takePicture(opts, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) = toast("Photo saved")
            override fun onError(e: ImageCaptureException) = toast("Photo failed: ${e.message}")
        })
    }

    fun toggleRecording() {
        val active = recording
        if (active != null) { active.stop(); recording = null; return }
        val vc = videoCapture ?: return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_${nameNow()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/CameraX")
        }
        val opts = MediaStoreOutputOptions.Builder(
            ctx.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()
        var pending = vc.output.prepareRecording(ctx, opts)
        if (granted(ctx, Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled()
        recording = pending.start(mainExecutor) { ev ->
            when (ev) {
                is VideoRecordEvent.Start -> isRecording = true
                is VideoRecordEvent.Finalize -> {
                    isRecording = false; recording = null
                    if (ev.hasError()) toast("Video error: ${ev.error}") else toast("Video saved")
                }
                else -> {}
            }
        }
    }

    fun cycleFlash() {
        flash = if (mode == Mode.PHOTO) when (flash) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        } else if (flash == ImageCapture.FLASH_MODE_ON) ImageCapture.FLASH_MODE_OFF else ImageCapture.FLASH_MODE_ON
        imageCapture?.flashMode = flash
        camera?.cameraControl?.enableTorch(mode == Mode.VIDEO && flash == ImageCapture.FLASH_MODE_ON)
    }

    var focusPoint by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) { kotlinx.coroutines.delay(900); focusPoint = null }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Gestures: pinch to zoom, tap to focus.
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, z, _ ->
                        camera?.cameraControl?.setZoomRatio((zoom * z).coerceIn(minZoom, maxZoom))
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { off ->
                        focusPoint = off
                        val p = previewView.meteringPointFactory.createPoint(off.x, off.y)
                        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(p).build())
                    }
                }
        )

        focusPoint?.let { p ->
            Box(
                Modifier.padding(
                    start = with(androidx.compose.ui.platform.LocalDensity.current) { (p.x.toDp() - 32.dp) }.coerceAtLeast(0.dp),
                    top = with(androidx.compose.ui.platform.LocalDensity.current) { (p.y.toDp() - 32.dp) }.coerceAtLeast(0.dp)
                ).size(64.dp).border(2.dp, Color(0xFFFFD60A), CircleShape)
            )
        }

        // Top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(
                label = when {
                    mode == Mode.VIDEO -> if (flash == ImageCapture.FLASH_MODE_ON) "T●" else "T"
                    flash == ImageCapture.FLASH_MODE_AUTO -> "A⚡"
                    flash == ImageCapture.FLASH_MODE_ON -> "⚡"
                    else -> "⚡̸"
                },
                active = flash != ImageCapture.FLASH_MODE_OFF,
                onClick = { cycleFlash() }
            )
            if (isRecording) {
                Box(Modifier.glass(RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("● REC", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            GlassButton(label = "%.1fx".format(zoom), active = zoom > 1.05f, onClick = {
                camera?.cameraControl?.setZoomRatio(1f)
            })
        }

        // Bottom controls
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPill("PHOTO", mode == Mode.PHOTO) { if (!isRecording) mode = Mode.PHOTO }
                GlassPill("VIDEO", mode == Mode.VIDEO) { if (!isRecording) mode = Mode.VIDEO }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp))
                Box(
                    Modifier.size(78.dp).border(4.dp, Color.White, CircleShape).padding(7.dp)
                        .background(
                            if (mode == Mode.VIDEO) Color(0xFFFF453A) else Color.White,
                            if (isRecording) RoundedCornerShape(14.dp) else CircleShape
                        )
                        .pointerInput(mode, isRecording) {
                            detectTapGestures { if (mode == Mode.PHOTO) takePhoto() else toggleRecording() }
                        }
                )
                GlassButton("⟲", onClick = {
                    if (!isRecording) lensFacing =
                        if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT
                        else CameraSelector.LENS_FACING_BACK
                })
            }
        }
    }
}

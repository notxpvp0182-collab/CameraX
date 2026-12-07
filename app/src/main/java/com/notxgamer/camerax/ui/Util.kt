package com.notxgamer.camerax.ui

import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.net.Uri
import android.provider.MediaStore
import android.util.Range
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun <T> ListenableFuture<T>.await(executor: Executor): T = suspendCancellableCoroutine { c ->
    addListener({
        try { c.resume(get()) } catch (e: Throwable) { c.resumeWithException(e) }
    }, executor)
}

fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(System.currentTimeMillis())

suspend fun capturePhoto(ctx: Context, ic: ImageCapture, exec: Executor, path: String, prefix: String, mirror: Boolean = false): Uri? =
    suspendCancellableCoroutine { c ->
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${prefix}_${stamp()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, path)
        }
        val opts = ImageCapture.OutputFileOptions.Builder(
            ctx.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).setMetadata(ImageCapture.Metadata().apply { isReversedHorizontal = mirror }).build()
        ic.takePicture(opts, exec, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) { c.resume(r.savedUri) }
            override fun onError(e: ImageCaptureException) { c.resume(null) }
        })
    }

/** Real hardware capabilities read from Camera2 (not guessed). */
data class Caps(
    val evMin: Int = 0, val evMax: Int = 0, val evStep: Float = 0f,
    val manualSensor: Boolean = false,
    val isoMin: Int = 0, val isoMax: Int = 0,
    val shutterMin: Long = 0, val shutterMax: Long = 0,
    val minFocus: Float = 0f,
    val fps60: Boolean = false, val stabilization: Boolean = false,
    val nightFps: Range<Int>? = null,
    val hwLevel: String = "unknown"
)

fun readCaps(ctx: Context, lens: Int): Caps = try {
    val mgr = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val want = if (lens == CameraSelector.LENS_FACING_BACK) CameraCharacteristics.LENS_FACING_BACK else CameraCharacteristics.LENS_FACING_FRONT
    val id = mgr.cameraIdList.firstOrNull { mgr.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == want }
    if (id == null) Caps() else {
        val ch = mgr.getCameraCharacteristics(id)
        val capList = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toList() ?: emptyList()
        val manual = capList.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
        val iso = ch.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val sh = ch.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val ev = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val step = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
        val fps = ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.toList() ?: emptyList()
        val stab = ch.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)?.toList() ?: emptyList()
        val level = when (ch.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
            else -> "unknown"
        }
        Caps(
            evMin = ev?.lower ?: 0, evMax = ev?.upper ?: 0, evStep = step?.toFloat() ?: 0f,
            manualSensor = manual && iso != null && sh != null,
            isoMin = iso?.lower ?: 0, isoMax = iso?.upper ?: 0,
            shutterMin = sh?.lower ?: 0L, shutterMax = sh?.upper ?: 0L,
            minFocus = ch.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f,
            fps60 = fps.any { it.upper >= 60 },
            stabilization = stab.contains(CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON),
            nightFps = fps.minWithOrNull(compareBy<Range<Int>>({ it.upper }, { it.lower })),
            hwLevel = level
        )
    }
} catch (e: Exception) { Caps() }

suspend fun capturePhotoToFile(ic: ImageCapture, exec: Executor, file: java.io.File): Boolean =
    suspendCancellableCoroutine { c ->
        ic.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), exec, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) { c.resume(true) }
            override fun onError(e: ImageCaptureException) { c.resume(false) }
        })
    }

package com.notxgamer.camerax.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.notxgamer.camerax.beautyOverlay
import java.util.concurrent.Executors

class FaceOverlay(val rect: RectF, val img: ImageBitmap)

/**
 * Live multi-face tracking (ML Kit tracking IDs) with smoothing and short loss-recovery. For every face it builds a
 * smoothed-skin overlay patch so the Beauty slider updates live on the preview.
 */
class FaceTracker(
    private val level: () -> Float,
    private val front: () -> Boolean,
    private val onResult: (List<FaceOverlay>, Int, Int) -> Unit
) : ImageAnalysis.Analyzer {
    private val det = FaceDetection.getClient(
        FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).enableTracking().build()
    )
    private val smooth = HashMap<Int, RectF>()
    private val seen = HashMap<Int, Long>()
    private val main = Handler(Looper.getMainLooper())
    private val bg = Executors.newSingleThreadExecutor()
    @Volatile private var working = false

    override fun analyze(proxy: ImageProxy) {
        if (working) { proxy.close(); return }
        working = true
        val rot = proxy.imageInfo.rotationDegrees
        val up: Bitmap = try {
            val f = proxy.toBitmap()
            if (rot != 0) Bitmap.createBitmap(f, 0, 0, f.width, f.height, Matrix().apply { postRotate(rot.toFloat()) }, true) else f
        } catch (e: Throwable) { proxy.close(); working = false; return }
        proxy.close()
        val w = up.width; val h = up.height
        det.process(InputImage.fromBitmap(up, 0))
            .addOnSuccessListener(bg) { faces ->
                try {
                    val now = System.currentTimeMillis()
                    for (f in faces) {
                        val id = f.trackingId ?: continue
                        val b = f.boundingBox
                        val nr = RectF(b.left / w.toFloat(), b.top / h.toFloat(), b.right / w.toFloat(), b.bottom / h.toFloat())
                        val prev = smooth[id]
                        if (prev == null) smooth[id] = nr else {
                            val a = 0.5f
                            prev.left += (nr.left - prev.left) * a; prev.top += (nr.top - prev.top) * a
                            prev.right += (nr.right - prev.right) * a; prev.bottom += (nr.bottom - prev.bottom) * a
                        }
                        seen[id] = now
                    }
                    val it = seen.entries.iterator()
                    while (it.hasNext()) { val e = it.next(); if (now - e.value > 400) { smooth.remove(e.key); it.remove() } }
                    val lvl = level()
                    val mirror = front()
                    val list = ArrayList<FaceOverlay>()
                    if (lvl > 0.02f) for (r in smooth.values) {
                        val box = Rect((r.left * w).toInt(), (r.top * h).toInt(), (r.right * w).toInt(), (r.bottom * h).toInt())
                        val res = beautyOverlay(up, box, lvl) ?: continue
                        var img = res.bmp
                        var rr = RectF(res.x0 / w.toFloat(), res.y0 / h.toFloat(), (res.x0 + img.width) / w.toFloat(), (res.y0 + img.height) / h.toFloat())
                        if (mirror) {
                            img = Bitmap.createBitmap(img, 0, 0, img.width, img.height, Matrix().apply { postScale(-1f, 1f) }, true)
                            rr = RectF(1f - rr.right, rr.top, 1f - rr.left, rr.bottom)
                        }
                        list.add(FaceOverlay(rr, img.asImageBitmap()))
                    }
                    main.post { onResult(list, w, h) }
                } catch (e: Throwable) { /* keep going */ }
                working = false
            }
            .addOnFailureListener(bg) { working = false }
    }

    fun close() { det.close(); bg.shutdown() }
}

package com.notxgamer.camerax.ui

import android.graphics.RectF
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

/**
 * Live multi-face tracking using ML Kit tracking IDs, with exponential smoothing
 * (anti-flicker) and a short recovery window when a face is momentarily lost.
 */
class FaceTracker(private val onResult: (List<RectF>, Int, Int) -> Unit) : ImageAnalysis.Analyzer {
    private val det = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .enableTracking()
            .build()
    )
    private val smooth = HashMap<Int, RectF>()
    private val seen = HashMap<Int, Long>()

    override fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        if (media == null) { proxy.close(); return }
        val rot = proxy.imageInfo.rotationDegrees
        val w = if (rot % 180 == 0) proxy.width else proxy.height
        val h = if (rot % 180 == 0) proxy.height else proxy.width
        det.process(InputImage.fromMediaImage(media, rot))
            .addOnSuccessListener { faces ->
                val now = System.currentTimeMillis()
                for (f in faces) {
                    val id = f.trackingId ?: continue
                    val b = f.boundingBox
                    val nr = RectF(b.left / w.toFloat(), b.top / h.toFloat(), b.right / w.toFloat(), b.bottom / h.toFloat())
                    val prev = smooth[id]
                    if (prev == null) smooth[id] = nr else {
                        val a = 0.45f
                        prev.left += (nr.left - prev.left) * a
                        prev.top += (nr.top - prev.top) * a
                        prev.right += (nr.right - prev.right) * a
                        prev.bottom += (nr.bottom - prev.bottom) * a
                    }
                    seen[id] = now
                }
                val it = seen.entries.iterator()
                while (it.hasNext()) {
                    val e = it.next()
                    if (now - e.value > 350) { smooth.remove(e.key); it.remove() }
                }
                onResult(smooth.values.map { RectF(it) }, w, h)
            }
            .addOnCompleteListener { proxy.close() }
    }

    fun close() { det.close() }
}

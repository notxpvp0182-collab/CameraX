package com.notxgamer.camerax.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.notxgamer.camerax.LensFace
import com.notxgamer.camerax.Lenses
import com.notxgamer.camerax.beautyOverlay
import com.notxgamer.camerax.boxBlur
import java.util.concurrent.Executors
import kotlin.math.max

class FaceOverlay(val rect: RectF, val img: ImageBitmap)
class TrackCfg(val beauty: Float, val front: Boolean, val portrait: Float, val lens: Int)
class TrackResult(val patches: List<FaceOverlay>, val layer: Bitmap?, val w: Int, val h: Int)

/**
 * Analysis pipeline on small frames: ML Kit face tracking (smoothed, with loss recovery), live beauty patches,
 * selfie-segmentation background blur and AR lens drawing. The "layer" bitmap (blurred background + lens, premultiplied
 * alpha) is shown over the preview and also uploaded to the GPU video pipeline.
 */
class FaceTracker(private val cfg: () -> TrackCfg, private val onResult: (TrackResult) -> Unit) : ImageAnalysis.Analyzer {
    private val det = FaceDetection.getClient(
        FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL).enableTracking().build()
    )
    private val seg by lazy { Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.STREAM_MODE).build()) }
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
        bg.execute {
            try { process(up) } catch (e: Throwable) { /* skip frame */ } finally { working = false }
        }
    }

    private fun process(up: Bitmap) {
        val c = cfg()
        val w = up.width; val h = up.height
        val needFaces = c.beauty > 0.02f || c.lens > 0
        val faces = if (needFaces) Tasks.await(det.process(InputImage.fromBitmap(up, 0))) else emptyList()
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

        val patches = ArrayList<FaceOverlay>()
        if (c.beauty > 0.02f) for (r in smooth.values) {
            val box = Rect((r.left * w).toInt(), (r.top * h).toInt(), (r.right * w).toInt(), (r.bottom * h).toInt())
            val res = beautyOverlay(up, box, c.beauty) ?: continue
            var img = res.bmp
            var rr = RectF(res.x0 / w.toFloat(), res.y0 / h.toFloat(), (res.x0 + img.width) / w.toFloat(), (res.y0 + img.height) / h.toFloat())
            if (c.front) {
                img = Bitmap.createBitmap(img, 0, 0, img.width, img.height, Matrix().apply { postScale(-1f, 1f) }, true)
                rr = RectF(1f - rr.right, rr.top, 1f - rr.left, rr.bottom)
            }
            patches.add(FaceOverlay(rr, img.asImageBitmap()))
        }

        var layer: Bitmap? = null
        if (c.portrait > 0f || c.lens > 0) {
            layer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            if (c.portrait > 0f) {
                val mask = Tasks.await(seg.process(InputImage.fromBitmap(up, 0)))
                val mw = mask.width; val mh = mask.height
                val buf = mask.buffer; buf.rewind()
                val m = FloatArray(mw * mh) { buf.float }
                val px = IntArray(w * h)
                up.getPixels(px, 0, w, 0, 0, w, h)
                val rad = max(3, (w * 0.025f * (0.4f + c.portrait)).toInt())
                var bl = px
                repeat(3) { bl = boxBlur(bl, w, h, rad) }
                val out = IntArray(w * h)
                for (y in 0 until h) {
                    val my = (y * mh / h).coerceAtMost(mh - 1)
                    for (x in 0 until w) {
                        val mx = (x * mw / w).coerceAtMost(mw - 1)
                        val t = ((m[my * mw + mx] - 0.35f) / 0.3f).coerceIn(0f, 1f)
                        val a = 1f - t * t * (3f - 2f * t)
                        out[y * w + x] = ((a * 255f).toInt() shl 24) or (bl[y * w + x] and 0xFFFFFF)
                    }
                }
                layer.setPixels(out, 0, w, 0, 0, w, h)
            }
            if (c.lens > 0) {
                val cv = Canvas(layer)
                for (f in faces) {
                    cv.let {
                        Lenses.draw(it, c.lens, LensFace(RectF(f.boundingBox), f.getLandmark(FaceLandmark.LEFT_EYE)?.position,
                            f.getLandmark(FaceLandmark.RIGHT_EYE)?.position, f.getLandmark(FaceLandmark.NOSE_BASE)?.position,
                            f.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position, f.headEulerAngleZ), now)
                    }
                }
            }
        }
        main.post { onResult(TrackResult(patches, layer, w, h)) }
    }

    fun close() { det.close(); runCatching { seg.close() }; bg.shutdown() }
}

package com.notxgamer.camerax

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import android.content.ContentValues
import android.provider.MediaStore
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object FilterLib {
    val names = listOf(
        "Original", "Vivid", "Vivid Warm", "Vivid Cool", "Dramatic", "Dramatic Warm", "Dramatic Cool",
        "Mono", "Silvertone", "Noir", "Instant", "Fade", "Chrome", "Process", "Transfer", "Tonal"
    )

    fun contrast(c: Float): ColorMatrix {
        val o = 128f * (1 - c)
        return ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, o, 0f, c, 0f, 0f, o, 0f, 0f, c, 0f, o, 0f, 0f, 0f, 1f, 0f))
    }

    fun brightness(b: Float): ColorMatrix {
        val o = b * 255f
        return ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, o, 0f, 1f, 0f, 0f, o, 0f, 0f, 1f, 0f, o, 0f, 0f, 0f, 1f, 0f))
    }

    private fun sat(s: Float) = ColorMatrix().apply { setSaturation(s) }

    private fun mk(s: Float, c: Float, b: Float = 0f, g: FloatArray = floatArrayOf(1f, 1f, 1f), o: FloatArray = floatArrayOf(0f, 0f, 0f)): ColorMatrix {
        val m = ColorMatrix()
        m.postConcat(sat(s)); m.postConcat(contrast(c))
        m.postConcat(ColorMatrix(floatArrayOf(g[0], 0f, 0f, 0f, o[0] * 255f, 0f, g[1], 0f, 0f, o[1] * 255f, 0f, 0f, g[2], 0f, o[2] * 255f, 0f, 0f, 0f, 1f, 0f)))
        m.postConcat(brightness(b))
        return m
    }

    /** Looks inspired by the iOS Photos / Camera filters (approximations, not Apple's exact processing). */
    fun preset(i: Int): ColorMatrix = when (i) {
        1 -> mk(1.35f, 1.12f)
        2 -> mk(1.3f, 1.1f, 0f, floatArrayOf(1.08f, 1f, 0.9f))
        3 -> mk(1.3f, 1.1f, 0f, floatArrayOf(0.92f, 1f, 1.1f))
        4 -> mk(0.85f, 1.35f, -0.03f)
        5 -> mk(0.85f, 1.35f, -0.03f, floatArrayOf(1.08f, 1f, 0.9f))
        6 -> mk(0.85f, 1.35f, -0.03f, floatArrayOf(0.92f, 1f, 1.1f))
        7 -> mk(0f, 1.05f)
        8 -> mk(0f, 0.9f, 0.03f, floatArrayOf(0.95f, 1f, 1.06f))
        9 -> mk(0f, 1.5f, -0.04f)
        10 -> mk(0.85f, 0.9f, 0.04f, floatArrayOf(1.06f, 1f, 0.94f), floatArrayOf(0.02f, 0.01f, 0.03f))
        11 -> mk(0.8f, 0.82f, 0.05f)
        12 -> mk(1.15f, 1.2f, 0f, floatArrayOf(1.02f, 1f, 1.03f))
        13 -> mk(0.9f, 1.1f, 0f, floatArrayOf(0.94f, 1.02f, 1.06f))
        14 -> mk(1.05f, 1.0f, 0f, floatArrayOf(1.06f, 1f, 0.9f), floatArrayOf(0.01f, 0f, 0.02f))
        15 -> mk(0f, 0.9f, 0.02f)
        else -> ColorMatrix()
    }

    fun combined(i: Int, b: Float, c: Float, s: Float): ColorMatrix {
        val m = ColorMatrix(preset(i))
        m.postConcat(contrast(c))
        m.postConcat(sat(s))
        m.postConcat(brightness(b))
        return m
    }

    fun isIdentity(i: Int, b: Float, c: Float, s: Float) = i == 0 && b == 0f && c == 1f && s == 1f
}

/** 3D LUT in the common .cube format. */
class CubeLut(private val n: Int, private val d: FloatArray) {
    companion object {
        fun parse(text: String): CubeLut? {
            var n = 0
            val vals = ArrayList<Float>()
            for (raw in text.lineSequence()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                if (line.startsWith("LUT_3D_SIZE")) { n = line.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0; continue }
                val c = line[0]
                if (c.isDigit() || c == '-' || c == '.') {
                    val p = line.split(Regex("\\s+"))
                    if (p.size >= 3) {
                        vals.add(p[0].toFloatOrNull() ?: return null)
                        vals.add(p[1].toFloatOrNull() ?: return null)
                        vals.add(p[2].toFloatOrNull() ?: return null)
                    }
                }
            }
            if (n < 2 || vals.size != n * n * n * 3) return null
            return CubeLut(n, vals.toFloatArray())
        }

        fun file(ctx: Context) = File(ctx.filesDir, "user.cube")
        fun load(ctx: Context): CubeLut? = runCatching { parse(file(ctx).readText()) }.getOrNull()
    }

    fun apply(px: IntArray) {
        val m = n - 1
        for (i in px.indices) {
            val c = px[i]
            val r = ((c shr 16) and 255) / 255f * m
            val g = ((c shr 8) and 255) / 255f * m
            val b = (c and 255) / 255f * m
            val r0 = min(r.toInt(), m - 1); val g0 = min(g.toInt(), m - 1); val b0 = min(b.toInt(), m - 1)
            val fr = r - r0; val fg = g - g0; val fb = b - b0
            var or = 0f; var og = 0f; var ob = 0f
            for (db in 0..1) for (dg in 0..1) for (dr in 0..1) {
                val w = (if (dr == 1) fr else 1 - fr) * (if (dg == 1) fg else 1 - fg) * (if (db == 1) fb else 1 - fb)
                val k = ((r0 + dr) + (g0 + dg) * n + (b0 + db) * n * n) * 3
                or += d[k] * w; og += d[k + 1] * w; ob += d[k + 2] * w
            }
            val rr = (or.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            val gg = (og.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            val bb = (ob.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            px[i] = (c and -0x1000000) or (rr shl 16) or (gg shl 8) or bb
        }
    }
}

private data class DetFace(val box: Rect, val leftEye: PointF?, val rightEye: PointF?, val nose: PointF? = null, val mouth: PointF? = null, val roll: Float = 0f)

private suspend fun detectFaces(bmp: Bitmap): List<DetFace> {
    val scale = 960f / max(bmp.width, bmp.height)
    val small = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
    val det = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .build()
    )
    val faces = suspendCancellableCoroutine<List<com.google.mlkit.vision.face.Face>> { c ->
        det.process(InputImage.fromBitmap(small, 0))
            .addOnSuccessListener { c.resume(it) }
            .addOnFailureListener { c.resume(emptyList()) }
    }
    det.close()
    if (small !== bmp) small.recycle()
    val inv = if (scale < 1f) 1f / scale else 1f
    fun sc(p: PointF?) = p?.let { PointF(it.x * inv, it.y * inv) }
    return faces.map { f ->
        val b = f.boundingBox
        DetFace(
            Rect((b.left * inv).toInt(), (b.top * inv).toInt(), (b.right * inv).toInt(), (b.bottom * inv).toInt()),
            sc(f.getLandmark(FaceLandmark.LEFT_EYE)?.position),
            sc(f.getLandmark(FaceLandmark.RIGHT_EYE)?.position),
            sc(f.getLandmark(FaceLandmark.NOSE_BASE)?.position),
            sc(f.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position),
            f.headEulerAngleZ
        )
    }
}

fun boxBlur(src: IntArray, w: Int, h: Int, r: Int): IntArray {
    val tmp = IntArray(src.size)
    val out = IntArray(src.size)
    val div = 2 * r + 1
    for (y in 0 until h) {
        val row = y * w
        var sr = 0; var sg = 0; var sb = 0
        for (i in -r..r) {
            val c = src[row + i.coerceIn(0, w - 1)]
            sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
        }
        for (x in 0 until w) {
            tmp[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            val a = src[row + min(x + r + 1, w - 1)]
            val rm = src[row + max(x - r, 0)]
            sr += ((a shr 16) and 255) - ((rm shr 16) and 255)
            sg += ((a shr 8) and 255) - ((rm shr 8) and 255)
            sb += (a and 255) - (rm and 255)
        }
    }
    for (x in 0 until w) {
        var sr = 0; var sg = 0; var sb = 0
        for (i in -r..r) {
            val c = tmp[i.coerceIn(0, h - 1) * w + x]
            sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
        }
        for (y in 0 until h) {
            out[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            val a = tmp[min(y + r + 1, h - 1) * w + x]
            val rm = tmp[max(y - r, 0) * w + x]
            sr += ((a shr 16) and 255) - ((rm shr 16) and 255)
            sg += ((a shr 8) and 255) - ((rm shr 8) and 255)
            sb += (a and 255) - (rm and 255)
        }
    }
    return out
}

private fun nightEnhance(px: IntArray, w: Int, h: Int) {
    val bl = boxBlur(px, w, h, 2)
    val gamma = IntArray(256) { (255.0 * (it / 255.0).pow(0.70)).toInt().coerceIn(0, 255) }
    for (i in px.indices) {
        val o = px[i]; val b = bl[i]
        val r = (((o shr 16) and 255) + ((b shr 16) and 255)) / 2
        val g = (((o shr 8) and 255) + ((b shr 8) and 255)) / 2
        val bb = ((o and 255) + (b and 255)) / 2
        px[i] = (0xFF shl 24) or (gamma[r] shl 16) or (gamma[g] shl 8) or gamma[bb]
    }
}

private fun orientMatrix(o: Int): Matrix? {
    val m = Matrix()
    when (o) {
        2 -> m.postScale(-1f, 1f)
        3 -> m.postRotate(180f)
        4 -> m.postScale(1f, -1f)
        5 -> { m.postRotate(90f); m.postScale(-1f, 1f) }
        6 -> m.postRotate(90f)
        7 -> { m.postRotate(-90f); m.postScale(-1f, 1f) }
        8 -> m.postRotate(-90f)
        else -> return null
    }
    return m
}


data class PostParams(
    val filter: Int, val brightness: Float, val contrast: Float, val saturation: Float,
    val lut: CubeLut?, val beauty: Boolean, val beautyLevel: Float,
    val rollDeg: Float?, val night: Boolean, val maxSide: Int,
    val portraitBlur: Float? = null, val autoEnhance: Boolean = false,
    val ai: AiAdjust? = null, val jpegQuality: Int = 95, val hdrTone: Boolean = false,
    val cropZoom: Float = 1f, val aiStrength: Float = 0.6f,
    val lens: Int = 0, val warmth: Float = 0f, val shadows: Float = 0f, val highlights: Float = 0f,
    val sharpen: Float = 0f, val rotate: Int = 0, val flipH: Boolean = false
) {
    val needed: Boolean
        get() = !FilterLib.isIdentity(filter, brightness, contrast, saturation) || lut != null || beauty ||
            rollDeg != null || night || portraitBlur != null || autoEnhance || ai != null || hdrTone || cropZoom > 1.02f ||
            lens > 0 || warmth != 0f || shadows != 0f || highlights != 0f || sharpen > 0f || rotate != 0 || flipH
}

/**
 * Skin smoothing: bilateral-style edge-preserving blur (box blur gated by colour difference), a YCbCr skin map,
 * and a face-ellipse mask. Returns ARGB where alpha = blend weight and RGB = smoothed target colour.
 */
private fun beautyRegion(px: IntArray, rw: Int, rh: Int, level: Float, eyes: List<PointF>, eyeR: Float, passes: Int): IntArray {
    val radius = max(2, (rw * (0.018f + 0.03f * level)).toInt())
    var blur = px
    repeat(passes) { blur = boxBlur(blur, rw, rh, radius) }
    val sig = 12f + 20f * level
    val out = IntArray(px.size)
    for (y in 0 until rh) for (x in 0 until rw) {
        val i = y * rw + x
        val c = px[i]
        val dx = (x - rw / 2f) / (rw / 2f); val dy = (y - rh / 2f) / (rh / 2f)
        val d2 = dx * dx + dy * dy
        var alpha = 0f; var tr = (c shr 16) and 255; var tg = (c shr 8) and 255; var tb = c and 255
        if (d2 < 1f) {
            val wgt = min(1f, (1f - d2) * 2.2f)
            val bc = blur[i]
            val r = tr; val g = tg; val b = tb
            val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
            val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
            val skin = cb in 74f..130f && cr in 130f..176f
            val ly = 0.299f * r + 0.587f * g + 0.114f * b
            val lb = 0.299f * ((bc shr 16) and 255) + 0.587f * ((bc shr 8) and 255) + 0.114f * (bc and 255)
            val diff = abs(ly - lb)
            val edge = kotlin.math.exp(-(diff * diff) / (2f * sig * sig))
            alpha = (wgt * level * (if (skin) 1f else 0.12f) * (0.3f + 0.7f * edge)).coerceIn(0f, 0.97f)
            var nr = ((bc shr 16) and 255).toFloat(); var ng = ((bc shr 8) and 255).toFloat(); var nb = (bc and 255).toFloat()
            if (skin) {
                val k = 1f + 0.09f * level * wgt
                nr = nr * k + 5f * level * wgt; ng = ng * k + 3f * level * wgt; nb = nb * k + 4f * level * wgt
            }
            tr = nr.toInt().coerceIn(0, 255); tg = ng.toInt().coerceIn(0, 255); tb = nb.toInt().coerceIn(0, 255)
        }
        out[i] = ((alpha * 255f).toInt().coerceIn(0, 255) shl 24) or (tr shl 16) or (tg shl 8) or tb
    }
    for (eye in eyes) {
        val ex = eye.x; val ey = eye.y
        for (y in max(0, (ey - eyeR).toInt())..min(rh - 1, (ey + eyeR).toInt())) {
            for (x in max(0, (ex - eyeR).toInt())..min(rw - 1, (ex + eyeR).toInt())) {
                val dd = kotlin.math.sqrt((x - ex) * (x - ex) + (y - ey) * (y - ey)) / eyeR
                if (dd >= 1f) continue
                val k = 1f + 0.2f * level * (1f - dd)
                val c = px[y * rw + x]
                val old = out[y * rw + x] ushr 24
                val a2 = max(old, (230 * (1f - dd)).toInt())
                out[y * rw + x] = (a2 shl 24) or
                    ((((c shr 16) and 255) * k).toInt().coerceAtMost(255) shl 16) or
                    ((((c shr 8) and 255) * k).toInt().coerceAtMost(255) shl 8) or
                    ((c and 255) * k).toInt().coerceAtMost(255)
            }
        }
    }
    return out
}

private fun faceRegion(bmp: Bitmap, box: Rect): Rect? {
    val fw = box.width(); val fh = box.height()
    val x0 = max(0, box.left - (fw * 0.15f).toInt()); val y0 = max(0, box.top - (fh * 0.2f).toInt())
    val x1 = min(bmp.width, box.right + (fw * 0.15f).toInt()); val y1 = min(bmp.height, box.bottom + (fh * 0.2f).toInt())
    return if (x1 - x0 < 16 || y1 - y0 < 16) null else Rect(x0, y0, x1, y1)
}

private fun beautify(bmp: Bitmap, faces: List<DetFace>, level: Float) {
    for (f in faces) {
        val r = faceRegion(bmp, f.box) ?: continue
        val rw = r.width(); val rh = r.height()
        val px = IntArray(rw * rh)
        bmp.getPixels(px, 0, rw, r.left, r.top, rw, rh)
        val eyes = listOfNotNull(f.leftEye, f.rightEye).map { PointF(it.x - r.left, it.y - r.top) }
        val t = beautyRegion(px, rw, rh, level, eyes, f.box.width() * 0.09f, 3)
        for (i in px.indices) {
            val a = (t[i] ushr 24) / 255f
            if (a <= 0f) continue
            val c = px[i]; val q = t[i]
            val nr = (((c shr 16) and 255) * (1 - a) + ((q shr 16) and 255) * a).toInt()
            val ng = (((c shr 8) and 255) * (1 - a) + ((q shr 8) and 255) * a).toInt()
            val nb = ((c and 255) * (1 - a) + (q and 255) * a).toInt()
            px[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        bmp.setPixels(px, 0, rw, r.left, r.top, rw, rh)
    }
}

class BeautyOverlayResult(val bmp: Bitmap, val x0: Int, val y0: Int)

/** Live-preview overlay: ARGB patch (alpha = smoothing weight) for a face in a small analysis frame. */
fun beautyOverlay(frame: Bitmap, box: Rect, level: Float): BeautyOverlayResult? {
    val r = faceRegion(frame, box) ?: return null
    val rw = r.width(); val rh = r.height()
    val px = IntArray(rw * rh)
    frame.getPixels(px, 0, rw, r.left, r.top, rw, rh)
    val t = beautyRegion(px, rw, rh, level, emptyList(), 0f, 2)
    return BeautyOverlayResult(Bitmap.createBitmap(t, rw, rh, Bitmap.Config.ARGB_8888), r.left, r.top)
}

/** Background blur using ML Kit selfie segmentation, feathered mask and bokeh-style highlights. */
private suspend fun portraitBlur(bmp: Bitmap, strength: Float) {
    val scale = 640f / max(bmp.width, bmp.height)
    val small = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
    val seg = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build())
    val mask = suspendCancellableCoroutine<com.google.mlkit.vision.segmentation.SegmentationMask?> { c ->
        seg.process(InputImage.fromBitmap(small, 0)).addOnSuccessListener { c.resume(it) }.addOnFailureListener { c.resume(null) }
    }
    seg.close()
    if (small !== bmp) small.recycle()
    if (mask == null) return
    val mw = mask.width; val mh = mask.height
    val buf = mask.buffer; buf.rewind()
    val raw = FloatArray(mw * mh) { buf.float }
    if (raw.average() < 0.02) return
    // feather the mask (blur) so hair/shoulder edges blend naturally
    val packed = IntArray(mw * mh) { val v = (raw[it].coerceIn(0f, 1f) * 255f).toInt(); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
    val fm = boxBlur(boxBlur(packed, mw, mh, 2), mw, mh, 2)
    val m = FloatArray(mw * mh) { (fm[it] and 255) / 255f }
    val w = bmp.width; val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val rad = max(8, (max(w, h) * 0.014f * (0.5f + strength)).toInt())
    var bl = px
    repeat(3) { bl = boxBlur(bl, w, h, rad) }
    for (y in 0 until h) {
        val fy = y * (mh - 1f) / max(1, h - 1); val y0 = fy.toInt(); val y1 = min(y0 + 1, mh - 1); val ty = fy - y0
        for (x in 0 until w) {
            val fx = x * (mw - 1f) / max(1, w - 1); val x0 = fx.toInt(); val x1 = min(x0 + 1, mw - 1); val tx = fx - x0
            val v = (m[y0 * mw + x0] * (1 - tx) + m[y0 * mw + x1] * tx) * (1 - ty) + (m[y1 * mw + x0] * (1 - tx) + m[y1 * mw + x1] * tx) * ty
            val t = ((v - 0.3f) / 0.4f).coerceIn(0f, 1f)
            val a = t * t * (3f - 2f * t)
            val i = y * w + x
            val o = px[i]; val b = bl[i]
            var br = (b shr 16) and 255; var bg = (b shr 8) and 255; var bb0 = b and 255
            if (a < 0.5f && (br + bg + bb0) > 600) { br = min(255, br * 9 / 8); bg = min(255, bg * 9 / 8); bb0 = min(255, bb0 * 9 / 8) }
            val r = (((o shr 16) and 255) * a + br * (1 - a)).toInt()
            val g = (((o shr 8) and 255) * a + bg * (1 - a)).toInt()
            val bb = ((o and 255) * a + bb0 * (1 - a)).toInt()
            px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bb
        }
    }
    bmp.setPixels(px, 0, w, 0, 0, w, h)
}

private fun autoLevels(px: IntArray) {
    val hist = IntArray(256)
    for (c in px) hist[(0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)).toInt().coerceIn(0, 255)]++
    val total = px.size
    var acc = 0; var lo = 0; var hi = 255
    for (i in 0..255) { acc += hist[i]; if (acc > total * 0.005) { lo = i; break } }
    acc = 0
    for (i in 255 downTo 0) { acc += hist[i]; if (acc > total * 0.005) { hi = i; break } }
    if (hi - lo < 30) return
    val lo2 = lo * 0.7f
    val sc = (1f + (255f / (hi - lo) - 1f) * 0.7f).coerceIn(1f, 1.5f)
    val t = IntArray(256) { ((it - lo2) * sc).toInt().coerceIn(0, 255) }
    for (i in px.indices) {
        val c = px[i]
        px[i] = (c and -0x1000000) or (t[(c shr 16) and 255] shl 16) or (t[(c shr 8) and 255] shl 8) or t[c and 255]
    }
}

private fun sharpenPx(px: IntArray, w: Int, h: Int, amount: Float) {
    val bl = boxBlur(px, w, h, 2)
    val k = amount * 1.2f
    for (i in px.indices) {
        val o = px[i]; val b = bl[i]
        val r = (((o shr 16) and 255) + k * (((o shr 16) and 255) - ((b shr 16) and 255))).toInt().coerceIn(0, 255)
        val g = (((o shr 8) and 255) + k * (((o shr 8) and 255) - ((b shr 8) and 255))).toInt().coerceIn(0, 255)
        val bb = ((o and 255) + k * ((o and 255) - (b and 255))).toInt().coerceIn(0, 255)
        px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bb
    }
}

/** Single-frame HDR-style local tone mapping (lifts shadows, tames highlights). */
private fun hdrTone(px: IntArray, w: Int, h: Int) {
    val lumPx = IntArray(px.size) { val c = px[it]; val l = ((0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255))).toInt().coerceIn(0, 255); (0xFF shl 24) or (l shl 16) or (l shl 8) or l }
    var bl = lumPx
    val r = max(8, max(w, h) / 40)
    repeat(2) { bl = boxBlur(bl, w, h, r) }
    for (i in px.indices) {
        val lb = (bl[i] and 255) / 255f
        val gain = (1f + 0.6f * (0.5f - lb)).coerceIn(0.8f, 1.7f)
        val c = px[i]
        val rr = (((c shr 16) and 255) * gain).toInt().coerceIn(0, 255)
        val gg = (((c shr 8) and 255) * gain).toInt().coerceIn(0, 255)
        val bb = ((c and 255) * gain).toInt().coerceIn(0, 255)
        px[i] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
    }
}

fun decodeOriented(open: () -> InputStream?, maxSide: Int): Bitmap? {
    val bo = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, bo) }
    if (bo.outWidth <= 0) return null
    var sample = 1
    while (max(bo.outWidth, bo.outHeight) / sample > maxSide * 3 / 2) sample *= 2
    val o = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    var bmp = open()?.use { BitmapFactory.decodeStream(it, null, o) } ?: return null
    val orient = open()?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        ?: ExifInterface.ORIENTATION_NORMAL
    orientMatrix(orient)?.let { m ->
        val nb = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (nb !== bmp) bmp.recycle()
        bmp = nb
    }
    val ms = max(bmp.width, bmp.height)
    if (ms > maxSide) {
        val sc = maxSide.toFloat() / ms
        val nb = Bitmap.createScaledBitmap(bmp, (bmp.width * sc).toInt(), (bmp.height * sc).toInt(), true)
        if (nb !== bmp) bmp.recycle()
        bmp = nb
    }
    return bmp
}

fun jpegForAi(ctx: Context, uri: Uri): ByteArray? = try {
    val b = decodeOriented({ ctx.contentResolver.openInputStream(uri) }, 1024)
    b?.let { val o = java.io.ByteArrayOutputStream(); it.compress(Bitmap.CompressFormat.JPEG, 80, o); it.recycle(); o.toByteArray() }
} catch (e: Throwable) { null }

/** Exposure-fusion of bracketed shots (weights favour well-exposed pixels). */
suspend fun hdrFuse(files: List<File>, maxSide: Int): Bitmap? = withContext(Dispatchers.Default) {
    try {
        val bmps = files.mapNotNull { f -> decodeOriented({ FileInputStream(f) }, maxSide) }
        if (bmps.size < 2) return@withContext null
        val w = bmps[0].width; val h = bmps[0].height
        val pxs = bmps.map { b ->
            val bb = if (b.width != w || b.height != h) Bitmap.createScaledBitmap(b, w, h, true) else b
            IntArray(w * h).also { bb.getPixels(it, 0, w, 0, 0, w, h) }
        }
        bmps.forEach { it.recycle() }
        val weights = pxs.map { px ->
            val wp = IntArray(px.size) {
                val c = px[it]
                val l = (0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)) / 255f
                val v = (kotlin.math.exp(-((l - 0.5f) * (l - 0.5f)) / 0.08f) * 250f + 2f).toInt().coerceIn(0, 255)
                (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
            boxBlur(wp, w, h, 6)
        }
        val out = IntArray(w * h)
        for (i in out.indices) {
            var sw = 0f; var r = 0f; var g = 0f; var b = 0f
            for (k in pxs.indices) {
                val wt = (weights[k][i] and 255) + 1f
                val c = pxs[k][i]
                sw += wt; r += wt * ((c shr 16) and 255); g += wt * ((c shr 8) and 255); b += wt * (c and 255)
            }
            out[i] = (0xFF shl 24) or ((r / sw).toInt().coerceIn(0, 255) shl 16) or ((g / sw).toInt().coerceIn(0, 255) shl 8) or (b / sw).toInt().coerceIn(0, 255)
        }
        Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    } catch (t: Throwable) { null }
}

fun saveBitmap(ctx: Context, bmp: Bitmap, path: String, name: String, quality: Int): Uri? {
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, path)
    }
    val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    val ok = ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) } ?: false
    if (!ok) { ctx.contentResolver.delete(uri, null, null); return null }
    return uri
}

fun copyToOriginals(ctx: Context, uri: Uri, name: String) {
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/CameraX/Originals")
        }
        val dst = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        ctx.contentResolver.openInputStream(uri)?.use { i -> ctx.contentResolver.openOutputStream(dst)?.use { o -> i.copyTo(o) } }
    }
}

/** Blurred, tiny copy of the preview used as frosted-glass backdrop behind panels. */
fun frost(bmp: Bitmap): Bitmap {
    val w = 72; val h = max(1, bmp.height * w / max(1, bmp.width))
    val small = Bitmap.createScaledBitmap(bmp, w, h, true)
    val px = IntArray(w * h)
    small.getPixels(px, 0, w, 0, 0, w, h)
    var b = px
    repeat(2) { b = boxBlur(b, w, h, 2) }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(b, 0, w, 0, 0, w, h)
    return out
}

private fun toneAdjust(px: IntArray, shadows: Float, highlights: Float) {
    for (i in px.indices) {
        val c = px[i]
        val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
        val l = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        val k = 1f + shadows * 0.7f * (1f - l) * (1f - l) - highlights * 0.35f * l * l
        px[i] = (0xFF shl 24) or ((r * k).toInt().coerceIn(0, 255) shl 16) or ((g * k).toInt().coerceIn(0, 255) shl 8) or (b * k).toInt().coerceIn(0, 255)
    }
}

/** Runs the full effect pipeline on a bitmap and returns the result (src is never recycled). */
suspend fun processBitmap(src: Bitmap, p: PostParams): Bitmap {
    var bmp = src
    fun swap(n: Bitmap): Bitmap { if (bmp !== src) bmp.recycle(); bmp = n; return n }
    if (p.rotate != 0 || p.flipH) {
        val m = Matrix()
        if (p.flipH) m.postScale(-1f, 1f)
        m.postRotate(p.rotate * 90f)
        swap(Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true))
    }
    p.rollDeg?.let { roll ->
        val w = bmp.width; val h = bmp.height
        val rad = Math.toRadians(abs(roll).toDouble())
        val ratio = max(w, h).toFloat() / min(w, h)
        val s = (cos(rad) + ratio * sin(rad)).toFloat()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val m = Matrix()
        m.postTranslate(-w / 2f, -h / 2f); m.postRotate(-roll); m.postScale(s, s); m.postTranslate(w / 2f, h / 2f)
        Canvas(out).drawBitmap(bmp, m, Paint(Paint.FILTER_BITMAP_FLAG))
        swap(out)
    }
    if (p.cropZoom > 1.02f) {
        val w = bmp.width; val h = bmp.height
        val cw = (w / p.cropZoom).toInt().coerceAtLeast(96); val ch = (h / p.cropZoom).toInt().coerceAtLeast(96)
        val crop = Bitmap.createBitmap(bmp, (w - cw) / 2, (h - ch) / 2, cw, ch)
        val target = min(max(w, h), max(cw, ch) * 3)
        val sc = target.toFloat() / max(cw, ch)
        val up = Bitmap.createScaledBitmap(crop, (cw * sc).toInt(), (ch * sc).toInt(), true)
        if (crop !== up) crop.recycle()
        swap(up)
    }
    if (!bmp.isMutable) swap(bmp.copy(Bitmap.Config.ARGB_8888, true))
    val k = p.aiStrength
    val ai = p.ai?.let { a ->
        AiAdjust(a.brightness * k, 1f + (a.contrast - 1f) * k, 1f + (a.saturation - 1f) * k, a.warmth * k, a.sharpen * k,
            a.shadows * k, a.highlights * k, a.skin * k, a.blur * k, a.grade, a.subject)
    }
    val person = ai?.subject == "person"
    val blurLevel = p.portraitBlur ?: if (ai != null && person && ai.blur > 0.25f) ai.blur else null
    blurLevel?.let { portraitBlur(bmp, it) }
    val beautyOn = p.beauty || (ai != null && person && ai.skin > 0.25f)
    val beautyLvl = if (p.beauty) p.beautyLevel else (ai?.skin ?: 0f)
    var faces: List<DetFace>? = null
    if (beautyOn || p.lens > 0) faces = detectFaces(bmp)
    if (beautyOn) beautify(bmp, faces.orEmpty(), beautyLvl)
    val w = bmp.width; val h = bmp.height
    val shadows = p.shadows + (ai?.shadows ?: 0f); val highlights = p.highlights + (ai?.highlights ?: 0f)
    val sharp = p.sharpen + (ai?.sharpen ?: 0f)
    if (p.night || p.lut != null || p.autoEnhance || p.hdrTone || sharp > 0.02f || shadows > 0.02f || highlights > 0.02f) {
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        if (p.hdrTone) hdrTone(px, w, h)
        if (p.night) nightEnhance(px, w, h)
        if (p.autoEnhance) autoLevels(px)
        if (shadows > 0.02f || highlights > 0.02f) toneAdjust(px, shadows, highlights)
        if (sharp > 0.02f) sharpenPx(px, w, h, sharp.coerceAtMost(0.8f))
        p.lut?.apply(px)
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }
    val filterIdx = if (p.filter == 0 && ai != null && ai.grade > 0) ai.grade else p.filter
    val warm = p.warmth + (ai?.warmth ?: 0f)
    val needMatrix = !FilterLib.isIdentity(filterIdx, p.brightness, p.contrast, p.saturation) || warm != 0f ||
        (ai != null && (ai.brightness != 0f || ai.contrast != 1f || ai.saturation != 1f))
    if (needMatrix) {
        val m = FilterLib.combined(filterIdx, p.brightness, p.contrast, p.saturation)
        if (ai != null) {
            m.postConcat(FilterLib.contrast(ai.contrast))
            m.postConcat(ColorMatrix().apply { setSaturation(ai.saturation) })
            m.postConcat(FilterLib.brightness(ai.brightness))
        }
        m.postConcat(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, warm * 12f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, -warm * 12f, 0f, 0f, 0f, 1f, 0f)))
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(bmp, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
        swap(out)
    }
    if (p.lens > 0) {
        val cv = Canvas(bmp)
        val now = System.currentTimeMillis()
        faces.orEmpty().forEach { f ->
            Lenses.draw(cv, p.lens, LensFace(RectF(f.box), f.leftEye, f.rightEye, f.nose, f.mouth, f.roll), now)
        }
    }
    return bmp
}

fun applyMatrixBitmap(src: Bitmap, m: ColorMatrix): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
    return out
}

/** Applies every enabled effect to a saved JPEG in place. */
suspend fun postProcess(ctx: Context, uri: Uri, p: PostParams): Boolean = withContext(Dispatchers.Default) {
    try {
        val src = decodeOriented({ ctx.contentResolver.openInputStream(uri) }, p.maxSide) ?: return@withContext false
        val out = processBitmap(src, p)
        if (out !== src) src.recycle()
        val ok = ctx.contentResolver.openOutputStream(uri, "wt")?.use { out.compress(Bitmap.CompressFormat.JPEG, p.jpegQuality, it) } ?: false
        out.recycle()
        ok
    } catch (t: Throwable) { false }
}

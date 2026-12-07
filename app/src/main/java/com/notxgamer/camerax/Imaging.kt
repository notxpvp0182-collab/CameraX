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
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object FilterLib {
    val names = listOf("Original", "Vivid", "Mono", "Sepia", "Cinematic", "Warm", "Cool", "Fade", "Noir")

    fun contrast(c: Float): ColorMatrix {
        val o = 128f * (1 - c)
        return ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, o, 0f, c, 0f, 0f, o, 0f, 0f, c, 0f, o, 0f, 0f, 0f, 1f, 0f))
    }

    fun brightness(b: Float): ColorMatrix {
        val o = b * 255f
        return ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, o, 0f, 1f, 0f, 0f, o, 0f, 0f, 1f, 0f, o, 0f, 0f, 0f, 1f, 0f))
    }

    private fun sat(s: Float) = ColorMatrix().apply { setSaturation(s) }

    fun preset(i: Int): ColorMatrix {
        val m = ColorMatrix()
        when (i) {
            1 -> m.postConcat(sat(1.45f))
            2 -> m.postConcat(sat(0f))
            3 -> {
                m.postConcat(sat(0f))
                m.postConcat(ColorMatrix(floatArrayOf(1.07f, 0f, 0f, 0f, 15f, 0f, 0.95f, 0f, 0f, 8f, 0f, 0f, 0.75f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            }
            4 -> {
                m.postConcat(sat(0.85f))
                m.postConcat(contrast(1.18f))
                m.postConcat(ColorMatrix(floatArrayOf(1.08f, 0f, 0f, 0f, -2f, 0f, 1.0f, 0f, 0f, 0f, 0f, 0f, 0.94f, 0f, 8f, 0f, 0f, 0f, 1f, 0f)))
            }
            5 -> m.postConcat(ColorMatrix(floatArrayOf(1.08f, 0f, 0f, 0f, 6f, 0f, 1.0f, 0f, 0f, 0f, 0f, 0f, 0.9f, 0f, -6f, 0f, 0f, 0f, 1f, 0f)))
            6 -> m.postConcat(ColorMatrix(floatArrayOf(0.92f, 0f, 0f, 0f, -4f, 0f, 1.0f, 0f, 0f, 0f, 0f, 0f, 1.1f, 0f, 8f, 0f, 0f, 0f, 1f, 0f)))
            7 -> {
                m.postConcat(sat(0.85f))
                m.postConcat(contrast(0.82f))
                m.postConcat(brightness(0.05f))
            }
            8 -> {
                m.postConcat(sat(0f))
                m.postConcat(contrast(1.45f))
            }
        }
        return m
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

data class PostParams(
    val filter: Int, val brightness: Float, val contrast: Float, val saturation: Float,
    val lut: CubeLut?, val beauty: Boolean, val beautyLevel: Float,
    val rollDeg: Float?, val night: Boolean, val maxSide: Int
) {
    val needed: Boolean
        get() = !FilterLib.isIdentity(filter, brightness, contrast, saturation) ||
            lut != null || beauty || rollDeg != null || night
}

private data class DetFace(val box: Rect, val leftEye: PointF?, val rightEye: PointF?)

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
            sc(f.getLandmark(FaceLandmark.RIGHT_EYE)?.position)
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

private fun beautify(bmp: Bitmap, faces: List<DetFace>, level: Float) {
    for (f in faces) {
        val fw = f.box.width(); val fh = f.box.height()
        val padX = (fw * 0.12f).toInt(); val padY = (fh * 0.12f).toInt()
        val x0 = max(0, f.box.left - padX); val y0 = max(0, f.box.top - padY)
        val x1 = min(bmp.width, f.box.right + padX); val y1 = min(bmp.height, f.box.bottom + padY)
        val rw = x1 - x0; val rh = y1 - y0
        if (rw < 16 || rh < 16) continue
        val px = IntArray(rw * rh)
        bmp.getPixels(px, 0, rw, x0, y0, rw, rh)
        val radius = max(2, (rw * (0.012f + 0.022f * level)).toInt())
        val blur = boxBlur(boxBlur(px, rw, rh, radius), rw, rh, radius)
        for (y in 0 until rh) for (x in 0 until rw) {
            val dx = (x - rw / 2f) / (rw / 2f); val dy = (y - rh / 2f) / (rh / 2f)
            val d2 = dx * dx + dy * dy
            if (d2 >= 1f) continue
            val wgt = min(1f, (1f - d2) * 2f)
            val i = y * rw + x
            val c = px[i]
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
            val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
            val skin = cb in 77f..127f && cr in 133f..173f
            val a = wgt * level * 0.85f * (if (skin) 1f else 0.2f)
            val bc = blur[i]
            var nr = r + (((bc shr 16) and 255) - r) * a
            var ng = g + (((bc shr 8) and 255) - g) * a
            var nb = b + ((bc and 255) - b) * a
            if (skin) {
                val k = 1f + 0.05f * level * wgt
                nr *= k; ng *= k; nb *= k
            }
            px[i] = (0xFF shl 24) or (nr.toInt().coerceIn(0, 255) shl 16) or (ng.toInt().coerceIn(0, 255) shl 8) or nb.toInt().coerceIn(0, 255)
        }
        // Eye enhancement: soft brighten around eye landmarks.
        val er = fw * 0.09f
        for (eye in listOf(f.leftEye, f.rightEye)) {
            if (eye == null) continue
            val ex = eye.x - x0; val ey = eye.y - y0
            for (y in max(0, (ey - er).toInt())..min(rh - 1, (ey + er).toInt())) {
                for (x in max(0, (ex - er).toInt())..min(rw - 1, (ex + er).toInt())) {
                    val dd = kotlin.math.sqrt((x - ex) * (x - ex) + (y - ey) * (y - ey)) / er
                    if (dd >= 1f) continue
                    val k = 1f + 0.18f * level * (1f - dd)
                    val c = px[y * rw + x]
                    px[y * rw + x] = (0xFF shl 24) or
                        ((((c shr 16) and 255) * k).toInt().coerceAtMost(255) shl 16) or
                        ((((c shr 8) and 255) * k).toInt().coerceAtMost(255) shl 8) or
                        ((c and 255) * k).toInt().coerceAtMost(255)
                }
            }
        }
        bmp.setPixels(px, 0, rw, x0, y0, rw, rh)
    }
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

/**
 * Applies filter / grading / LUT / beauty / horizon straighten / night enhance to a saved JPEG in place.
 * Large photos are downscaled to p.maxSide to protect low-RAM devices.
 */
suspend fun postProcess(ctx: Context, uri: Uri, p: PostParams): Boolean = withContext(Dispatchers.Default) {
    try {
        val cr = ctx.contentResolver
        val bo = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bo) }
        var sample = 1
        while (max(bo.outWidth, bo.outHeight) / sample > p.maxSide * 3 / 2) sample *= 2
        val o = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return@withContext false
        val orient = cr.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        orientMatrix(orient)?.let { m ->
            val nb = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (nb !== bmp) bmp.recycle()
            bmp = nb
        }
        val ms = max(bmp.width, bmp.height)
        if (ms > p.maxSide) {
            val s = p.maxSide.toFloat() / ms
            val nb = Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt(), (bmp.height * s).toInt(), true)
            if (nb !== bmp) bmp.recycle()
            bmp = nb
        }
        // Horizon straighten (rotate and crop-scale to fill the frame).
        p.rollDeg?.let { roll ->
            val w = bmp.width; val h = bmp.height
            val rad = Math.toRadians(abs(roll).toDouble())
            val ratio = max(w, h).toFloat() / min(w, h)
            val s = (cos(rad) + ratio * sin(rad)).toFloat()
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val m = Matrix()
            m.postTranslate(-w / 2f, -h / 2f)
            m.postRotate(-roll)
            m.postScale(s, s)
            m.postTranslate(w / 2f, h / 2f)
            Canvas(out).drawBitmap(bmp, m, Paint(Paint.FILTER_BITMAP_FLAG))
            bmp.recycle(); bmp = out
        }
        if (!bmp.isMutable) {
            val nb = bmp.copy(Bitmap.Config.ARGB_8888, true)
            bmp.recycle(); bmp = nb
        }
        if (p.beauty) beautify(bmp, detectFaces(bmp), p.beautyLevel)
        val w = bmp.width; val h = bmp.height
        if (p.night || p.lut != null) {
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            if (p.night) nightEnhance(px, w, h)
            p.lut?.apply(px)
            bmp.setPixels(px, 0, w, 0, 0, w, h)
        }
        if (!FilterLib.isIdentity(p.filter, p.brightness, p.contrast, p.saturation)) {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val paint = Paint().apply {
                colorFilter = ColorMatrixColorFilter(FilterLib.combined(p.filter, p.brightness, p.contrast, p.saturation))
            }
            Canvas(out).drawBitmap(bmp, 0f, 0f, paint)
            bmp.recycle(); bmp = out
        }
        val ok = cr.openOutputStream(uri, "wt")?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) } ?: false
        bmp.recycle()
        ok
    } catch (t: Throwable) {
        false
    }
}

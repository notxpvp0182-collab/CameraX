package com.notxgamer.camerax

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class LensFace(val box: RectF, val leftEye: PointF?, val rightEye: PointF?, val nose: PointF?, val mouth: PointF?, val roll: Float)

/** Hard-coded face-anchored AR lenses drawn with Canvas (used for the live overlay, GPU video and saved photos). */
object Lenses {
    val names = listOf("Dog", "Cat", "Bunny", "Crown", "Shades", "Clown", "Hearts", "Sparkle", "Devil", "Halo")
    val emoji = listOf("🐶", "🐱", "🐰", "👑", "😎", "🤡", "💖", "✨", "😈", "😇")

    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; style = Paint.Style.FILL }
    private fun line(c: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND }

    private fun heart(c: Canvas, x: Float, y: Float, s: Float, p: Paint) {
        val path = Path()
        path.moveTo(x, y + s * 0.35f)
        path.cubicTo(x - s, y - s * 0.3f, x - s * 0.4f, y - s * 0.95f, x, y - s * 0.4f)
        path.cubicTo(x + s * 0.4f, y - s * 0.95f, x + s, y - s * 0.3f, x, y + s * 0.35f)
        c.drawPath(path, p)
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, p: Paint) {
        val path = Path()
        path.moveTo(x, y - r); path.lineTo(x + r * 0.22f, y - r * 0.22f); path.lineTo(x + r, y); path.lineTo(x + r * 0.22f, y + r * 0.22f)
        path.lineTo(x, y + r); path.lineTo(x - r * 0.22f, y + r * 0.22f); path.lineTo(x - r, y); path.lineTo(x - r * 0.22f, y - r * 0.22f)
        path.close()
        c.drawPath(path, p)
    }

    fun draw(c: Canvas, id: Int, f: LensFace, t: Long) {
        val b = f.box
        val fw = b.width(); val fh = b.height()
        val cx = b.centerX(); val top = b.top
        val le = f.leftEye ?: PointF(cx - fw * 0.22f, top + fh * 0.38f)
        val re = f.rightEye ?: PointF(cx + fw * 0.22f, top + fh * 0.38f)
        val nose = f.nose ?: PointF(cx, top + fh * 0.62f)
        val mouth = f.mouth ?: PointF(cx, top + fh * 0.82f)
        c.save()
        c.rotate(-f.roll, cx, b.centerY())
        when (id) {
            1 -> { // Dog
                for (s in intArrayOf(-1, 1)) {
                    c.save(); c.rotate(s * 18f, cx + s * fw * 0.36f, top + fh * 0.08f)
                    c.drawOval(RectF(cx + s * fw * 0.36f - fw * 0.13f, top - fh * 0.14f, cx + s * fw * 0.36f + fw * 0.13f, top + fh * 0.3f), fill(0xFF8B5A2B.toInt()))
                    c.restore()
                }
                c.drawOval(RectF(nose.x - fw * 0.09f, nose.y - fw * 0.06f, nose.x + fw * 0.09f, nose.y + fw * 0.06f), fill(0xFF1B1B1B.toInt()))
                val tl = fh * 0.16f * (0.65f + 0.35f * sin(t / 180.0).toFloat())
                c.drawRoundRect(RectF(mouth.x - fw * 0.08f, mouth.y, mouth.x + fw * 0.08f, mouth.y + tl), fw * 0.05f, fw * 0.05f, fill(0xFFFF6F91.toInt()))
            }
            2 -> { // Cat
                for (s in intArrayOf(-1, 1)) {
                    val p = Path(); val bx = cx + s * fw * 0.3f
                    p.moveTo(bx - fw * 0.14f, top + fh * 0.12f); p.lineTo(bx + s * fw * 0.06f, top - fh * 0.2f); p.lineTo(bx + fw * 0.14f, top + fh * 0.12f); p.close()
                    c.drawPath(p, fill(0xFF3A3A3A.toInt()))
                    val q = Path()
                    q.moveTo(bx - fw * 0.07f, top + fh * 0.1f); q.lineTo(bx + s * fw * 0.05f, top - fh * 0.1f); q.lineTo(bx + fw * 0.07f, top + fh * 0.1f); q.close()
                    c.drawPath(q, fill(0xFFFF9EB5.toInt()))
                    for (k in -1..1) c.drawLine(nose.x + s * fw * 0.1f, nose.y + k * fh * 0.03f, nose.x + s * fw * 0.5f, nose.y + k * fh * 0.08f, line(0xFFFFFFFF.toInt(), fw * 0.012f))
                }
                heart(c, nose.x, nose.y, fw * 0.07f, fill(0xFFFF6F91.toInt()))
            }
            3 -> { // Bunny
                for (s in intArrayOf(-1, 1)) {
                    val bx = cx + s * fw * 0.2f
                    c.save(); c.rotate(s * 8f, bx, top)
                    c.drawOval(RectF(bx - fw * 0.1f, top - fh * 0.75f, bx + fw * 0.1f, top + fh * 0.05f), fill(0xFFFFFFFF.toInt()))
                    c.drawOval(RectF(bx - fw * 0.05f, top - fh * 0.62f, bx + fw * 0.05f, top - fh * 0.05f), fill(0xFFFFB6C8.toInt()))
                    c.restore()
                }
                c.drawCircle(nose.x, nose.y, fw * 0.035f, fill(0xFFFF6F91.toInt()))
            }
            4 -> { // Crown
                val w = fw * 0.72f; val y0 = top + fh * 0.02f; val h = fh * 0.3f
                val p = Path()
                p.moveTo(cx - w / 2, y0); p.lineTo(cx - w / 2, y0 - h * 0.7f); p.lineTo(cx - w / 4, y0 - h * 0.3f); p.lineTo(cx, y0 - h)
                p.lineTo(cx + w / 4, y0 - h * 0.3f); p.lineTo(cx + w / 2, y0 - h * 0.7f); p.lineTo(cx + w / 2, y0); p.close()
                c.drawPath(p, fill(0xFFFFC62E.toInt())); c.drawPath(p, line(0xFFE09B00.toInt(), fw * 0.015f))
                c.drawCircle(cx, y0 - h * 0.35f, fw * 0.03f, fill(0xFFE53935.toInt()))
            }
            5 -> { // Shades
                val w = fw * 0.36f; val h = fw * 0.2f
                for (e in listOf(le, re)) {
                    c.drawRoundRect(RectF(e.x - w / 2, e.y - h / 2, e.x + w / 2, e.y + h / 2), h * 0.4f, h * 0.4f, fill(0xEE111111.toInt()))
                    c.drawRoundRect(RectF(e.x - w / 2 + w * 0.1f, e.y - h / 2 + h * 0.1f, e.x - w * 0.05f, e.y - h * 0.1f), h * 0.2f, h * 0.2f, fill(0x55FFFFFF))
                }
                c.drawLine(le.x + w / 2, le.y, re.x - w / 2, re.y, line(0xFF111111.toInt(), fw * 0.02f))
            }
            6 -> { // Clown
                c.drawCircle(nose.x, nose.y, fw * 0.1f, fill(0xFFE53935.toInt()))
                c.drawCircle(nose.x - fw * 0.03f, nose.y - fw * 0.03f, fw * 0.025f, fill(0x88FFFFFF.toInt()))
            }
            7 -> { // Hearts
                for (i in 0 until 7) {
                    val a = t / 700.0 + i * 2 * PI / 7
                    val r = fw * (0.72f + 0.08f * sin(t / 400.0 + i).toFloat())
                    heart(c, cx + (cos(a) * r).toFloat(), b.centerY() + (sin(a) * r * 0.8f).toFloat(), fw * (0.07f + 0.02f * (i % 3)), fill(if (i % 2 == 0) 0xFFFF4D79.toInt() else 0xFFFF9EB5.toInt()))
                }
            }
            8 -> { // Sparkle
                for (i in 0 until 9) {
                    val a = i * 2 * PI / 9 + 0.4
                    val r = fw * (0.62f + 0.18f * ((i * 37) % 10) / 10f)
                    val tw = 0.5f + 0.5f * sin(t / 250.0 + i * 1.7).toFloat()
                    star(c, cx + (cos(a) * r).toFloat(), b.centerY() + (sin(a) * r * 0.95f).toFloat(), fw * 0.08f * tw + fw * 0.02f, fill(0xFFFFE66D.toInt()))
                }
            }
            9 -> { // Devil
                for (s in intArrayOf(-1, 1)) {
                    val bx = cx + s * fw * 0.28f
                    val p = Path()
                    p.moveTo(bx - fw * 0.07f, top + fh * 0.1f); p.quadTo(bx + s * fw * 0.12f, top - fh * 0.05f, bx + s * fw * 0.1f, top - fh * 0.26f)
                    p.quadTo(bx + s * fw * 0.0f, top - fh * 0.08f, bx + fw * 0.07f, top + fh * 0.1f); p.close()
                    c.drawPath(p, fill(0xFFD7263D.toInt()))
                }
            }
            10 -> { // Halo
                val y = top - fh * 0.12f + 6f * sin(t / 300.0).toFloat()
                c.drawOval(RectF(cx - fw * 0.32f, y - fh * 0.06f, cx + fw * 0.32f, y + fh * 0.06f), line(0xFFFFD60A.toInt(), fw * 0.035f))
            }
        }
        c.restore()
    }
}

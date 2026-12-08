package com.notxgamer.camerax.ui

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLUtils
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import androidx.core.util.Consumer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Live values read by the GPU every frame. */
class GlParams {
    @Volatile var matrix: FloatArray = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
    @Volatile var beauty = 0f
    @Volatile var faceOn = false
    @Volatile var roll = 0f
    @Volatile var lockHorizon = false
    @Volatile var overlay: Bitmap? = null
}

/**
 * GPU video pipeline (CameraX SurfaceProcessor): colour filter, skin-map bilateral beauty smoothing and
 * horizon lock are applied to the frames that go into the video encoder.
 */
class VideoGlProcessor(private val params: GlParams, private val onError: (Throwable) -> Unit) : SurfaceProcessor {
    private val thread = HandlerThread("camerax-gl").apply { start() }
    private val handler = Handler(thread.looper)
    val executor: Executor = Executor { handler.post(it) }

    private var dpy: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
    private var cfg: EGLConfig? = null
    private var pbuf: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    private var oesTex = 0
    private var ovTex = 0
    private var ovBmp: Bitmap? = null
    private var st: SurfaceTexture? = null
    private val outputs = LinkedHashMap<SurfaceOutput, EGLSurface>()
    private val texMat = FloatArray(16)
    private val outMat = FloatArray(16)
    private var ready = false
    private val verts: FloatBuffer = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 0f, 0f, 1f, -1f, 1f, 0f, -1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)); position(0)
    }

    fun createEffect(): CameraEffect =
        object : CameraEffect(VIDEO_CAPTURE, executor, this@VideoGlProcessor, Consumer<Throwable> { onError(it) }) {}

    override fun onInputSurface(request: SurfaceRequest) {
        handler.post {
            try {
                initGl()
                val tex = SurfaceTexture(oesTex)
                tex.setDefaultBufferSize(request.resolution.width, request.resolution.height)
                val surface = Surface(tex)
                st = tex
                tex.setOnFrameAvailableListener({ drawFrame() }, handler)
                request.provideSurface(surface, executor) {
                    tex.setOnFrameAvailableListener(null)
                    tex.release(); surface.release()
                    if (st === tex) st = null
                }
            } catch (t: Throwable) {
                request.willNotProvideSurface(); onError(t)
            }
        }
    }

    override fun onOutputSurface(output: SurfaceOutput) {
        handler.post {
            try {
                initGl()
                val s = output.getSurface(executor) {
                    outputs.remove(output)?.let { e -> EGL14.eglDestroySurface(dpy, e) }
                    output.close()
                }
                outputs[output] = EGL14.eglCreateWindowSurface(dpy, cfg, s, intArrayOf(EGL14.EGL_NONE), 0)
            } catch (t: Throwable) { onError(t) }
        }
    }

    private fun initGl() {
        if (ready) return
        dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val v = IntArray(2)
        EGL14.eglInitialize(dpy, v, 0, v, 1)
        val attrs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGLExt.EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE
        )
        val cfgs = arrayOfNulls<EGLConfig>(1)
        val n = IntArray(1)
        EGL14.eglChooseConfig(dpy, attrs, 0, cfgs, 0, 1, n, 0)
        cfg = cfgs[0]
        ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        pbuf = EGL14.eglCreatePbufferSurface(dpy, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(dpy, pbuf, pbuf, ctx)
        program = buildProgram()
        val t = IntArray(1)
        GLES20.glGenTextures(1, t, 0)
        oesTex = t[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val t2 = IntArray(1)
        GLES20.glGenTextures(1, t2, 0)
        ovTex = t2[0]
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ovTex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        ready = true
    }

    private fun drawFrame() {
        val tex = st ?: return
        try {
            EGL14.eglMakeCurrent(dpy, pbuf, pbuf, ctx)
            tex.updateTexImage()
            tex.getTransformMatrix(texMat)
            val ts = tex.timestamp
            for ((out, es) in outputs) {
                EGL14.eglMakeCurrent(dpy, es, es, ctx)
                out.updateTransformMatrix(outMat, texMat)
                val sz = out.size
                GLES20.glViewport(0, 0, sz.width, sz.height)
                draw(sz.width, sz.height)
                EGLExt.eglPresentationTimeANDROID(dpy, es, ts)
                EGL14.eglSwapBuffers(dpy, es)
            }
        } catch (t: Throwable) { onError(t) }
    }

    private fun draw(w: Int, h: Int) {
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        fun u(n: String) = GLES20.glGetUniformLocation(program, n)
        GLES20.glUniform1i(u("uSampler"), 0)
        val ov = params.overlay
        if (ov != null && !ov.isRecycled) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ovTex)
            if (ovBmp !== ov) { GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, ov, 0); ovBmp = ov }
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glUniform1i(u("uOv"), 1)
            GLES20.glUniform1f(u("uOvOn"), 1f)
        } else GLES20.glUniform1f(u("uOvOn"), 0f)
        GLES20.glUniformMatrix4fv(u("uTex"), 1, false, outMat, 0)
        val m = params.matrix
        GLES20.glUniformMatrix3fv(u("uCM"), 1, false, floatArrayOf(m[0], m[5], m[10], m[1], m[6], m[11], m[2], m[7], m[12]), 0)
        GLES20.glUniform3f(u("uOff"), m[4] / 255f, m[9] / 255f, m[14] / 255f)
        GLES20.glUniform1f(u("uBeauty"), params.beauty)
        GLES20.glUniform1f(u("uFace"), if (params.faceOn) 1f else 0f)
        val aspect = w.toFloat() / h
        val roll = if (params.lockHorizon) Math.toRadians(params.roll.toDouble()) else 0.0
        val ratio = max(aspect, 1f / aspect)
        val scale = if (roll == 0.0) 1f else (1.0 / (cos(Math.abs(roll)) + ratio * sin(Math.abs(roll)))).toFloat()
        GLES20.glUniform1f(u("uAspect"), aspect)
        GLES20.glUniform1f(u("uRoll"), roll.toFloat())
        GLES20.glUniform1f(u("uScale"), scale)
        GLES20.glUniform2f(u("uTexel"), 1f / w, 1f / h)
        val pos = GLES20.glGetAttribLocation(program, "aPos")
        val quad = GLES20.glGetAttribLocation(program, "aQuad")
        verts.position(0)
        GLES20.glEnableVertexAttribArray(pos)
        GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 16, verts)
        verts.position(2)
        GLES20.glEnableVertexAttribArray(quad)
        GLES20.glVertexAttribPointer(quad, 2, GLES20.GL_FLOAT, false, 16, verts)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(pos)
        GLES20.glDisableVertexAttribArray(quad)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("Shader error: " + GLES20.glGetShaderInfoLog(s))
        return s
    }

    private fun buildProgram(): Int {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, VERT))
        GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, FRAG))
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("Link error: " + GLES20.glGetProgramInfoLog(p))
        return p
    }

    fun shutdown() {
        handler.post {
            runCatching {
                outputs.values.forEach { EGL14.eglDestroySurface(dpy, it) }; outputs.clear()
                if (ready) {
                    EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    EGL14.eglDestroySurface(dpy, pbuf); EGL14.eglDestroyContext(dpy, ctx); EGL14.eglTerminate(dpy)
                }
            }
            ready = false
            thread.quitSafely()
        }
    }

    private companion object {
        const val VERT = """
attribute vec4 aPos;
attribute vec2 aQuad;
varying vec2 vQuad;
void main() { gl_Position = aPos; vQuad = aQuad; }
"""
        const val FRAG = """
#extension GL_OES_EGL_image_external : require
precision mediump float;
varying vec2 vQuad;
uniform samplerExternalOES uSampler;
uniform mat4 uTex;
uniform mat3 uCM;
uniform vec3 uOff;
uniform float uBeauty;
uniform float uFace;
uniform float uAspect;
uniform float uRoll;
uniform float uScale;
uniform vec2 uTexel;
uniform sampler2D uOv;
uniform float uOvOn;

vec3 fetch(vec2 q) {
  vec2 c = q - 0.5;
  c.x *= uAspect;
  float cs = cos(-uRoll);
  float sn = sin(-uRoll);
  c = vec2(c.x * cs - c.y * sn, c.x * sn + c.y * cs);
  c.x /= uAspect;
  c *= uScale;
  vec2 t = (uTex * vec4(c + 0.5, 0.0, 1.0)).xy;
  return texture2D(uSampler, t).rgb;
}

void main() {
  vec3 c = fetch(vQuad);
  vec3 o = c;
  float amt = uBeauty * uFace;
  if (amt > 0.01) {
    float cb = -0.169 * c.r - 0.331 * c.g + 0.5 * c.b + 0.5;
    float cr = 0.5 * c.r - 0.419 * c.g - 0.081 * c.b + 0.5;
    float skin = smoothstep(0.28, 0.31, cb) * (1.0 - smoothstep(0.49, 0.52, cb)) * smoothstep(0.50, 0.53, cr) * (1.0 - smoothstep(0.68, 0.72, cr));
    if (skin > 0.02) {
      vec2 d = uTexel * (2.5 + 3.0 * uBeauty);
      vec3 sum = c;
      float ws = 1.0;
      for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.785398;
        vec2 off = vec2(cos(a), sin(a)) * d;
        vec3 s1 = fetch(vQuad + off);
        float w1 = exp(-dot(s1 - c, s1 - c) * 90.0);
        sum += s1 * w1; ws += w1;
        vec3 s2 = fetch(vQuad + off * 2.0);
        float w2 = exp(-dot(s2 - c, s2 - c) * 90.0) * 0.6;
        sum += s2 * w2; ws += w2;
      }
      vec3 sm = sum / ws;
      float k = amt * skin * 0.95;
      o = mix(c, sm, k);
      o = o * (1.0 + 0.08 * k) + 0.02 * k;
    }
  }
  vec3 r = clamp(uCM * o + uOff, 0.0, 1.0);
  if (uOvOn > 0.5) {
    vec4 ov = texture2D(uOv, vec2(vQuad.x, 1.0 - vQuad.y));
    r = r * (1.0 - ov.a) + ov.rgb;
  }
  gl_FragColor = vec4(clamp(r, 0.0, 1.0), 1.0);
}
"""
    }
}

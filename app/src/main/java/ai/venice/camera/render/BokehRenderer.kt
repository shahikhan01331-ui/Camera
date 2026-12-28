package ai.venice.camera.render

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import ai.venice.camera.util.L
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * অফস্ক্রিন GL পাইপলাইন: coc → scatter-gather ব্লার → কালার ব্লিড → কম্পোজিট।
 * P1: লাইভ প্রিভিউতে একই পাইপলাইন SurfaceTexture দিয়ে চালানো।
 */
class BokehRenderer(private val assets: android.content.res.AssetManager) {

    private lateinit var quad: FloatBuffer
    private var prog: GlProgram? = null
    private var comp: GlProgram? = null
    private var fbo = IntArray(1)

    fun init() {
        quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
        }
        prog = GlProgram(read("shaders/bokeh.vert"), read("shaders/bokeh.frag"))
        comp = GlProgram(read("shaders/bokeh.vert"), read("shaders/composite.frag"))
        GLES30.glGenFramebuffers(1, fbo, 0)
    }

    private fun read(p: String) = assets.open(p).bufferedReader().use { it.readText() }

    fun render(
        color: Bitmap, cocPx: FloatArray, protect: FloatArray, alpha: FloatArray, samples: Int
    ): Bitmap {
        val w = color.width; val h = color.height

        val colorTex = upload(color)
        val cocTex = uploadFloat(cocPx, w, h)
        val protTex = uploadFloat(protect, w, h)
        val alphaTex = uploadFloat(alpha, w, h)

        val blurTex = target(w, h)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[0])
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, blurTex, 0
        )

        prog!!.use()
        bind(prog!!, "uColor", colorTex, 0)
        bind(prog!!, "uCoc", cocTex, 1)
        bind(prog!!, "uProtect", protTex, 2)
        GLES30.glUniform2f(prog!!.u("uTexel"), 1f / w, 1f / h)
        GLES30.glUniform1i(prog!!.u("uSamples"), samples)
        GLES30.glUniform1f(prog!!.u("uMaxRadius"), 40f)
        draw()

        // bleed: ব্লারের একটা অতিরিক্ত ব্লার, এজ কম্পোজিটে ব্যবহার হবে
        val bleedTex = target(w, h)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, bleedTex, 0
        )
        prog!!.use()
        bind(prog!!, "uColor", blurTex, 0)
        bind(prog!!, "uCoc", cocTex, 1)
        bind(prog!!, "uProtect", protTex, 2)
        GLES30.glUniform1i(prog!!.u("uSamples"), samples / 2)
        draw()

        val outTex = target(w, h)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, outTex, 0
        )
        comp!!.use()
        bind(comp!!, "uSharp", colorTex, 0)
        bind(comp!!, "uBlur", blurTex, 1)
        bind(comp!!, "uAlpha", alphaTex, 2)
        bind(comp!!, "uBleed", bleedTex, 3)
        draw()

        return readback(w, h)
    }

    private fun draw() {
        val pos = GLES30.glGetAttribLocation(prog!!.id, "aPos")
        GLES30.glEnableVertexAttribArray(pos)
        GLES30.glVertexAttribPointer(pos, 2, GLES30.GL_FLOAT, false, 0, quad)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(pos)
    }

    private fun bind(p: GlProgram, name: String, tex: Int, unit: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
        GLES30.glUniform1i(p.u(name), unit)
    }

    private fun upload(bmp: Bitmap): Int {
        val t = IntArray(1); GLES30.glGenTextures(1, t, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        clamp()
        return t[0]
    }

    private fun uploadFloat(data: FloatArray, w: Int, h: Int): Int {
        val t = IntArray(1); GLES30.glGenTextures(1, t, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
        val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).position(0)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R32F, w, h, 0, GLES30.GL_RED, GLES30.GL_FLOAT, buf)
        clamp()
        return t[0]
    }

    private fun target(w: Int, h: Int): Int {
        val t = IntArray(1); GLES30.glGenTextures(1, t, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        clamp()
        return t[0]
    }

    private fun clamp() {
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun readback(w: Int, h: Int): Bitmap {
        val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        buf.rewind()
        bmp.copyPixelsFromBuffer(buf)
        L.d("GL", "readback ${w}x$h")
        return bmp
    }

    fun release() {
        prog?.release(); comp?.release()
        GLES30.glDeleteFramebuffers(1, fbo, 0)
    }
}

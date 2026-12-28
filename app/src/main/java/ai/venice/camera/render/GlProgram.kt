package ai.venice.camera.render

import android.opengl.GLES30

/** শেডার কম্পাইল + ইউনিফর্ম হেল্পার। */
class GlProgram(vertSrc: String, fragSrc: String) {

    val id: Int

    init {
        val v = compile(GLES30.GL_VERTEX_SHADER, vertSrc)
        val f = compile(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        id = GLES30.glCreateProgram()
        GLES30.glAttachShader(id, v)
        GLES30.glAttachShader(id, f)
        GLES30.glLinkProgram(id)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, ok, 0)
        require(ok[0] == GLES30.GL_TRUE) { "link failed" }
        GLES30.glDeleteShader(v); GLES30.glDeleteShader(f)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
        require(ok[0] == GLES30.GL_TRUE) { GLES30.glGetShaderInfoLog(s) }
        return s
    }

    fun use() = GLES30.glUseProgram(id)
    fun u(name: String) = GLES30.glGetUniformLocation(id, name)
    fun release() = GLES30.glDeleteProgram(id)
}

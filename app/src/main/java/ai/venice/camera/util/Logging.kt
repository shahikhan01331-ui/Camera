package ai.venice.camera.util

import android.util.Log

object L {
    private const val T = "VNC"
    fun d(tag: String, msg: String) = Log.d(T, "[$tag] $msg")
    fun w(tag: String, msg: String) = Log.w(T, "[$tag] $msg")
    fun e(tag: String, msg: String, t: Throwable? = null) = Log.e(T, "[$tag] $msg", t)
}

package ai.venice.camera.depth

import android.content.Context
import android.graphics.Bitmap
import ai.venice.camera.util.L
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import org.tensorflow.lite.support.common.FileUtil
import kotlin.math.abs

/**
 * মনোকুলার ডেপথ (Depth Anything V2 small, INT8, 256x256)।
 * আউটপুট disparity — ছোট মান = দূর।
 */
class TfliteDepthProvider(private val ctx: Context) : DepthProvider {

    companion object {
        private const val MODEL = "models/depth.tflite"
        private const val IN = 256
        private const val PATCH = 8
    }

    private var delegate: GpuDelegate? = null
    private var interp: Interpreter? = null
    private var conf = 0f

    private fun ensure(): Interpreter {
        interp?.let { return it }
        val opts = Interpreter.Options().apply {
            setNumThreads(4)
            if (CompatibilityList().isDelegateSupportedOnThisDevice) {
                delegate = GpuDelegate()
                addDelegate(delegate)
            }
        }
        return Interpreter(FileUtil.loadMappedFile(ctx, MODEL), opts).also { interp = it }
    }

    override suspend fun estimate(src: Bitmap): FloatArray {
        val small = Bitmap.createScaledBitmap(src, IN, IN, true)
        val inBuf = Array(1) { Array(IN) { Array(IN) { FloatArray(3) } } }
        val px = IntArray(IN * IN).also { small.getPixels(it, 0, IN, 0, 0, IN, IN) }
        for (y in 0 until IN) for (x in 0 until IN) {
            val c = px[y * IN + x]
            inBuf[0][y][x][0] = ((c shr 16) and 0xFF) / 255f
            inBuf[0][y][x][1] = ((c shr 8) and 0xFF) / 255f
            inBuf[0][y][x][2] = (c and 0xFF) / 255f
        }

        val out = Array(1) { Array(IN) { FloatArray(IN) } }
        ensure().run(inBuf, out)

        // কনফিডেন্স: প্রতিবেশী প্যাচের ভ্যারিয়েন্স কম হলে নির্ভরযোগ্য
        var varSum = 0f; var n = 0
        for (y in PATCH until IN - PATCH step PATCH) for (x in PATCH until IN - PATCH step PATCH) {
            val v = out[0][y][x]
            var s = 0f
            for (dy in -1..1) for (dx in -1..1) s += abs(out[0][y + dy][x + dx] - v)
            varSum += s / 9f; n++
        }
        conf = (1f - (varSum / n.coerceAtLeast(1)) * 8f).coerceIn(0f, 1f)

        // ফুল রেজোলিউশনে বাইলিনিয়ার আপস্যাম্পল
        val w = src.width; val h = src.height
        val full = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = y.toFloat() / h * (IN - 1)
            val y0 = fy.toInt(); val y1 = (y0 + 1).coerceAtMost(IN - 1); val ty = fy - y0
            for (x in 0 until w) {
                val fx = x.toFloat() / w * (IN - 1)
                val x0 = fx.toInt(); val x1 = (x0 + 1).coerceAtMost(IN - 1); val tx = fx - x0
                val top = out[0][y0][x0] * (1 - tx) + out[0][y0][x1] * tx
                val bot = out[0][y1][x0] * (1 - tx) + out[0][y1][x1] * tx
                full[y * w + x] = top * (1 - ty) + bot * ty
            }
        }
        L.d("DEPTH", "conf=$conf")
        return full
    }

    override fun lastConfidence(): Float = conf

    fun close() { interp?.close(); delegate?.close() }
}

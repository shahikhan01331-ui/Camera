package ai.venice.camera.matte

import android.graphics.Bitmap

/**
 * বাইনারি সেগমেন্টেশন মাস্কের এজে চুল-লেভেল আলফা।
 * guided filter (RGB গাইড), দুই পাস — বক্স ব্লার ভিত্তিক।
 */
object GuidedFilterMatte {

    private const val R = 4
    private const val EPS = 1e-3f

    fun refine(src: Bitmap, mask: FloatArray, w: Int, h: Int): FloatArray {
        val guide = FloatArray(w * h)
        val px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        for (i in guide.indices) {
            guide[i] = (((px[i] shr 16 and 0xFF) + (px[i] shr 8 and 0xFF) + (px[i] and 0xFF)) / 765f)
        }

        val mG = box(guide, w, h); val mM = box(mask, w, h)
        val mGG = box(FloatArray(w * h) { guide[it] * guide[it] }, w, h)
        val mGM = box(FloatArray(w * h) { guide[it] * mask[it] }, w, h)

        val a = FloatArray(w * h); val b = FloatArray(w * h)
        for (i in a.indices) {
            val varG = mGG[i] - mG[i] * mG[i]
            val cov = mGM[i] - mG[i] * mM[i]
            a[i] = cov / (varG + EPS)
            b[i] = mM[i] - a[i] * mG[i]
        }

        val mA = box(a, w, h); val mB = box(b, w, h)
        return FloatArray(w * h) { (mA[it] * guide[it] + mB[it]).coerceIn(0f, 1f) }
    }

    private fun box(src: FloatArray, w: Int, h: Int): FloatArray {
        val tmp = FloatArray(w * h); val out = FloatArray(w * h)
        for (y in 0 until h) {
            var s = 0f; var c = 0
            for (x in -R..R) { val xx = x.coerceIn(0, w - 1); s += src[y * w + xx]; c++ }
            for (x in 0 until w) {
                tmp[y * w + x] = s / c
                val add = (x + R + 1).coerceAtMost(w - 1); val rem = (x - R).coerceAtLeast(0)
                s += src[y * w + add] - src[y * w + rem]
            }
        }
        for (x in 0 until w) {
            var s = 0f; var c = 0
            for (y in -R..R) { val yy = y.coerceIn(0, h - 1); s += tmp[yy * w + x]; c++ }
            for (y in 0 until h) {
                out[y * w + x] = s / c
                val add = (y + R + 1).coerceAtMost(h - 1); val rem = (y - R).coerceAtLeast(0)
                s += tmp[add * w + x] - tmp[rem * w + x]
            }
        }
        return out
    }
}

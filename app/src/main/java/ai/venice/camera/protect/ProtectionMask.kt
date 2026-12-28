package ai.venice.camera.protect

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * ডেপথ ভুল করে এমন জায়গায় ব্লার কমানো:
 * ফেস বক্স, এজ-ডেনসিটি, সাবজেক্টের চেয়ে কাছের ফোরগ্রাউন্ড।
 */
object ProtectionMask {

    fun build(src: Bitmap, depth: FloatArray, nearestSubject: Float, faces: List<android.graphics.RectF>): FloatArray {
        val w = src.width; val h = src.height
        val gray = IntArray(w * h)
        src.getPixels(gray, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h) { ((gray[it] shr 16 and 0xFF) * 0.299f +
                (gray[it] shr 8 and 0xFF) * 0.587f + (gray[it] and 0xFF) * 0.114f) / 255f }

        val out = FloatArray(w * h) { 1f }

        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val gx = abs(lum[y * w + x + 1] - lum[y * w + x - 1])
            val gy = abs(lum[(y + 1) * w + x] - lum[(y - 1) * w + x])
            val edge = (gx + gy).coerceIn(0f, 1f)
            var k = 1f - edge * 0.5f
            if (depth[y * w + x] < nearestSubject * 0.85f) k *= 0.15f
            out[y * w + x] = k
        }

        for (r in faces) {
            val x0 = (r.left * w).toInt().coerceIn(0, w - 1)
            val x1 = (r.right * w).toInt().coerceIn(0, w - 1)
            val y0 = (r.top * h).toInt().coerceIn(0, h - 1)
            val y1 = (r.bottom * h).toInt().coerceIn(0, h - 1)
            for (y in y0..y1) for (x in x0..x1) out[y * w + x] *= 0.35f
        }
        return out
    }
}

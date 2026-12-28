package ai.venice.camera.depth

import android.graphics.Bitmap

/** ডেপথ সোর্সের ইন্টারফেস — TFLite, vendor DEPTH আউটপুট, বা টেস্ট স্টাব। */
interface DepthProvider {

    /** @return ফ্রেমের সমান মাপের নরমালাইজড inverse-depth (০=দূর, ১=কাছ)। */
    suspend fun estimate(src: Bitmap): FloatArray

    /** গড় কনফিডেন্স ০..১ — কম হলে ব্লার কমাতে হবে। */
    fun lastConfidence(): Float
}

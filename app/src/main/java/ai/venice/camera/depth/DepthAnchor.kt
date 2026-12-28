package ai.venice.camera.depth

/**
 * ML ডেপথ স্কেলহীন। সাবজেক্ট মাস্কের মিডিয়ানকে আসল AF দূরত্বে বসিয়ে
 * পুরো ম্যাপ স্কেল করি — নাহলে ব্লার ভুল জায়গায় পড়ে।
 */
object DepthAnchor {

    private const val MIN_M = 0.25f
    private const val MAX_M = 30f

    fun anchor(disparity: FloatArray, subjectMask: FloatArray, focusMeters: Float): FloatArray {
        val idx = subjectMask.indices.filter { subjectMask[it] > 0.5f }
        if (idx.isEmpty()) return disparity.map { (it * MAX_M).coerceIn(MIN_M, MAX_M) }.toFloatArray()

        val median = idx.map { disparity[it] }.sorted()[idx.size / 2]
        if (median < 1e-4f) return disparity.map { focusMeters }.toFloatArray()

        val k = focusMeters / median
        return FloatArray(disparity.size) { (disparity[it] * k).coerceIn(MIN_M, MAX_M) }
    }
}

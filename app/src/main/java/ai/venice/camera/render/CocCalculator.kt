package ai.venice.camera.render

import kotlin.math.abs

/**
 * ফোকাস প্লেন নয় — স্ল্যাব। স্ল্যাবের ভেতরে coc ≈ ০।
 * পঞ্চম নিয়ম: ডেপথ না থাকলে কখনো ক্র্যাশ করবে না।
 */
object CocCalculator {

    private const val BAND_RATIO = 0.25f
    private const val K = 3.2f
    private const val MAX_PX = 40f

    fun radiusPx(depthM: Float, focusM: Float, confidence: Float, maxPx: Float = MAX_PX): Float {
        if (depthM <= 0.05f || focusM <= 0.05f) return 0f
        val band = focusM * BAND_RATIO
        val excess = (abs(depthM - focusM) - band).coerceAtLeast(0f)
        if (excess == 0f) return 0f
        val coc = excess / (depthM * focusM) * K
        // কনফিডেন্স কমলে ব্লার কমবে, বাড়বে না
        return (coc * confidence.coerceIn(0.15f, 1f)).coerceIn(0f, maxPx)
    }
}

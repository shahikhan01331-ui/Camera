package ai.venice.camera.pipeline

import android.graphics.Bitmap

data class CaptureJob(
    val jpeg: ByteArray,
    val focusMeters: Float,
    val zoom: Float,
    val confidenceFloor: Float = 0.2f,
)

package ai.venice.camera.cam

import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.StreamConfigurationMap
import android.util.Rational
import android.util.Size

/**
 * ৫x জুম। API 30+ এ CONTROL_ZOOM_RATIO দিলে HAL নিজেই ফিজিক্যাল ক্যামেরা বদলায়।
 * পুরোনো পথ: SCALER_CROP_REGION ম্যানুয়ালি।
 */
object LensSelector {

    const val PORTRAIT_ZOOM = 5.0f

    fun applyZoom(builder: CaptureRequest.Builder, zoom: Float, map: StreamConfigurationMap) {
        val active = map.getOutputSizes(android.graphics.ImageFormat.JPEG)?.maxByOrNull { it.width * it.height }
            ?: Size(4000, 3000)
        val ratio = zoom.coerceIn(1.0f, 10.0f)

        runCatching {
            builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, ratio)
        }.onFailure {
            // ফলব্যাক: সেন্সর ক্রপ
            val full = Rational(active.width, active.height)
            val w = (active.width / ratio).toInt().coerceAtLeast(1)
            val h = (active.height / ratio).toInt().coerceAtLeast(1)
            val left = (active.width - w) / 2
            val top = (active.height - h) / 2
            builder.set(
                CaptureRequest.SCALER_CROP_REGION,
                android.graphics.Rect(left, top, left + w, top + h)
            )
            android.util.Log.w("VNC", "zoom fallback via crop, full=$full")
        }
    }
}

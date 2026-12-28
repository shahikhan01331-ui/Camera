package ai.venice.camera.cam

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Size
import ai.venice.camera.util.L

/**
 * P0 — কোনো UI-তে হাত দেওয়ার আগে এটা চালাও।
 * কোন ক্যামেরায় টেলি, DEPTH আউটপুট আর high-speed আছে তা ম্যাপ করে।
 */
class CameraCapabilities(private val manager: CameraManager) {

    data class Cap(
        val cameraId: String,
        val isLogicalMulti: Boolean,
        val hasDepthOutput: Boolean,
        val focalLengths: FloatArray,
        val maxOpticalZoom: Float,
        val supports4k120: Boolean,
        val supports4k60: Boolean,
        val sensorSize: Size,
    )

    fun scan(): List<Cap> = manager.cameraIdList.mapNotNull { id ->
        runCatching {
            val ch = manager.getCameraCharacteristics(id)
            val map = ch[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP] ?: return@runCatching null
            val caps = ch[CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES] ?: IntArray(0)
            val focals = ch[CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS] ?: FloatArray(0)
            val size4k = Size(3840, 2160)

            val highSpeed4k = map.highSpeedVideoSizes.contains(size4k) &&
                map.getHighSpeedVideoFpsRangesFor(size4k).any { it.upper >= 120 }

            Cap(
                cameraId = id,
                isLogicalMulti = caps.contains(
                    android.hardware.camera2.CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA
                ),
                hasDepthOutput = caps.contains(
                    android.hardware.camera2.CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT
                ),
                focalLengths = focals,
                maxOpticalZoom = if (focals.isEmpty()) 1f else focals.max() / focals.min(),
                supports4k120 = highSpeed4k,
                supports4k60 = map.getOutputMinFrameDuration(
                    android.media.MediaCodec::class.java, size4k
                ) <= 1_000_000_000L / 60,
                sensorSize = ch[CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE] ?: Size(0, 0),
            )
        }.onFailure { L.e("CAP", "camera $id probe failed", it) }.getOrNull()
    }

    fun bestRear(): Cap? = scan()
        .filter { it.focalLengths.isNotEmpty() }
        .maxByOrNull { it.maxOpticalZoom * (if (it.supports4k60) 1.5f else 1f) }
}

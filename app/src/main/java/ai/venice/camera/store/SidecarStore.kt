package ai.venice.camera.store

import android.graphics.Bitmap
import org.json.JSONObject
import java.io.File

/** নন-ডেস্ট্রাকটিভ এডিটিংয়ের ভিত্তি: ডেপথ + মেটা আলাদা রাখা। */
data class SidecarMeta(
    val focusMeters: Float,
    val aperture: Float,
    val confidence: Float,
    val zoom: Float,
    val subjectIds: List<Int>,
)

object SidecarStore {

    fun writeDepth(dir: File, base: String, depth: FloatArray, w: Int, h: Int) {
        val buf = java.nio.ByteBuffer.allocate(w * h * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        depth.forEach { buf.putShort(((it / 30f) * 65535f).toInt().coerceIn(0, 65535).toShort()) }
        File(dir, "$base.depth").writeBytes(buf.array())
    }

    fun writeMeta(dir: File, base: String, meta: SidecarMeta) {
        File(dir, "$base.json").writeText(JSONObject().apply {
            put("focusMeters", meta.focusMeters)
            put("aperture", meta.aperture)
            put("confidence", meta.confidence)
            put("zoom", meta.zoom)
            put("subjectIds", meta.subjectIds)
            put("version", 1)
        }.toString())
    }
}

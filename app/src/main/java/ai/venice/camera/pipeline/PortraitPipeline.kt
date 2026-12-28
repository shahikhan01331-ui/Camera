package ai.venice.camera.pipeline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ai.venice.camera.depth.DepthAnchor
import ai.venice.camera.depth.TfliteDepthProvider
import ai.venice.camera.matte.GuidedFilterMatte
import ai.venice.camera.protect.ProtectionMask
import ai.venice.camera.render.BokehRenderer
import ai.venice.camera.render.CocCalculator
import ai.venice.camera.store.MediaSaver
import ai.venice.camera.store.SidecarMeta
import ai.venice.camera.store.SidecarStore
import ai.venice.camera.util.L
import ai.venice.camera.util.Thermal
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * পুরো ফটো পথের অর্কেস্ট্রেশন:
 * ডিকোড → ডেপথ → অ্যাংকর → প্রোটেকশন → ম্যাটিং → ব্লার → কম্পোজিট → সেভ
 */
class PortraitPipeline(
    private val ctx: Context,
    private val depth: TfliteDepthProvider,
    private val thermal: Thermal,
) {

    private val renderer = BokehRenderer(ctx.assets)
    private val saver = MediaSaver(ctx)

    fun run(job: CaptureJob, sidecarDir: File, onDone: (Bitmap?) -> Unit) {
        try {
            val bmp = BitmapFactory.decodeByteArray(job.jpeg, 0, job.jpeg.size)
                ?: return onDone(null)

            val conf = runBlocking { depth.estimate(bmp).also { } }.let { depth.lastConfidence() }
            if (conf < job.confidenceFloor) {
                L.w("PIPE", "low confidence $conf — ব্লার ছাড়া সেভ")
                onDone(saver.let { bmp })
                return
            }

            val rawDepth = runBlocking { depth.estimate(bmp) }
            val w = bmp.width; val h = bmp.height

            // সাবজেক্ট মাস্ক না থাকা পর্যন্ত কেন্দ্রের ৪০% ব্যবহার
            val subject = FloatArray(w * h) { i ->
                val x = i % w; val y = i / w
                val cx = w / 2f; val cy = h / 2f
                val r = minOf(w, h) * 0.4f
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) < r * r) 1f else 0f
            }

            val depthM = DepthAnchor.anchor(rawDepth, subject, job.focusMeters)
            val nearest = subject.indices.filter { subject[it] > 0.5f }.minOf { depthM[it] }

            val protect = ProtectionMask.build(bmp, depthM, nearest, emptyList())

            val coc = FloatArray(w * h) {
                CocCalculator.radiusPx(depthM[it], job.focusMeters, conf)
            }
            val alpha = GuidedFilterMatte.refine(bmp, subject, w, h)

            renderer.init()
            val samples = thermal.sampleBudget(96)
            val out = renderer.render(bmp, coc, protect, alpha, samples)
            renderer.release()

            val base = "IMG_${System.currentTimeMillis()}"
            SidecarStore.writeDepth(sidecarDir, base, depthM, w, h)
            SidecarStore.writeMeta(sidecarDir, base, SidecarMeta(job.focusMeters, 1.8f, conf, job.zoom, emptyList()))

            saver.save(out)
            onDone(out)
        } catch (t: Throwable) {
            L.e("PIPE", "pipeline failed", t)
            onDone(null)
        }
    }
}

package ai.venice.camera.cam

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import ai.venice.camera.util.L
import java.io.File

/** Camera2 ওপেন, সেশন, স্টিল ক্যাপচার। ভিডিও P2 — এখানে ফটো পথই আছে। */
class CameraController(private val ctx: Context) {

    private val thread = HandlerThread("cam").apply { start() }
    private val handler = Handler(thread.looper)

    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var request: CaptureRequest.Builder? = null

    var characteristics: CameraCharacteristics? = null
        private set
    var focusDistanceM: Float = 2.0f
        private set

    fun open(cameraId: String, previewSurface: Surface, stillSize: Size, onReady: () -> Unit) {
        val mgr = ctx.getSystemService(CameraManager::class.java)
        val ch = mgr.getCameraCharacteristics(cameraId)
        characteristics = ch

        reader = ImageReader.newInstance(stillSize.width, stillSize.height, ImageFormat.JPEG, 3).also {
            it.setOnImageAvailableListener({ r -> handleStill(r) }, handler)
        }

        @Suppress("MissingPermission")
        mgr.openCamera(cameraId, object : CameraDevice.StateCallback() {
            override fun onOpened(cam: CameraDevice) {
                device = cam
                val surfaces = listOf(previewSurface, reader!!.surface)
                val b = cam.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                surfaces.forEach { b.addTarget(it) }
                b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                LensSelector.applyZoom(
                    b, LensSelector.PORTRAIT_ZOOM,
                    ch[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]!!
                )
                request = b

                cam.createCaptureSession(surfaces, object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(s: CameraCaptureSession) {
                        session = s
                        s.setRepeatingRequest(b.build(), focusCb, handler)
                        onReady()
                    }
                    override fun onConfigureFailed(s: CameraCaptureSession) {
                        L.e("CAM", "session config failed")
                    }
                }, handler)
            }
            override fun onDisconnected(cam: CameraDevice) { cam.close(); device = null }
            override fun onError(cam: CameraDevice, e: Int) { L.e("CAM", "open error $e") }
        }, handler)
    }

    /** AF ফলাফল থেকে আসল ফোকাস দূরত্ব ধরে রাখি — ডেপথ অ্যাংকরিং এটা ব্যবহার করবে। */
    private val focusCb = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            s: CameraCaptureSession, r: CaptureRequest, res: TotalCaptureResult
        ) {
            res.get(CaptureResult.LENS_FOCUS_DISTANCE)?.let { d ->
                if (d > 0.01f) focusDistanceM = (1f / d).coerceIn(0.3f, 30f)
            }
        }
    }

    var onStill: ((ByteArray, Float) -> Unit)? = null

    fun capture() {
        val b = device?.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE) ?: return
        reader?.surface?.let { b.addTarget(it) }
        b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        b.set(CaptureRequest.JPEG_ORIENTATION, 90)
        session?.capture(b.build(), null, handler)
    }

    private fun handleStill(r: ImageReader) {
        val img = r.acquireLatestImage() ?: return
        try {
            val buf = img.planes[0].buffer
            val bytes = ByteArray(buf.remaining()).also { buf.get(it) }
            onStill?.invoke(bytes, focusDistanceM)
        } finally { img.close() }
    }

    fun close() {
        session?.close(); device?.close(); reader?.close()
        thread.quitSafely()
    }

    fun writeProbeDump(dir: File) {
        runCatching { File(dir, "caps.txt").writeText(characteristics.toString()) }
    }
}

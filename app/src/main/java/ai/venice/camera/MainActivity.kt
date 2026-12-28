package ai.venice.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.os.Bundle
import android.util.Size
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import ai.venice.camera.cam.CameraCapabilities
import ai.venice.camera.cam.CameraController
import ai.venice.camera.cam.LensSelector
import ai.venice.camera.depth.TfliteDepthProvider
import ai.venice.camera.pipeline.CaptureJob
import ai.venice.camera.pipeline.JobQueue
import ai.venice.camera.pipeline.PortraitPipeline
import ai.venice.camera.ui.CameraScreen
import ai.venice.camera.util.Thermal
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var controller: CameraController
    private lateinit var pipeline: PortraitPipeline
    private lateinit var depth: TfliteDepthProvider
    private lateinit var previewView: TextureView

    private val zoom = mutableStateOf(LensSelector.PORTRAIT_ZOOM)
    private val lastShot = mutableStateOf<Bitmap?>(null)

    private val perm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) boot() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) { perm.launch(Manifest.permission.CAMERA); return }

        previewView = TextureView(this)
        setContent {
            CameraScreen(previewView, lastShot.value, zoom.value, ::shoot) { zoom.value = it }
        }
        boot()
    }

    private fun boot() {
        depth = TfliteDepthProvider(this)
        pipeline = PortraitPipeline(this, depth, Thermal(getSystemService(android.os.PowerManager::class.java)))
        controller = CameraController(this)

        val caps = CameraCapabilities(getSystemService(android.hardware.camera2.CameraManager::class.java))
        val cam = caps.bestRear() ?: return

        previewView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                val still = Size(4000, 3000)
                controller.onStill = { jpeg, focus ->
                    JobQueue.submit {
                        pipeline.run(
                            CaptureJob(jpeg, focus, zoom.value),
                            File(cacheDir, "sidecar").apply { mkdirs() }
                        ) { bmp -> runOnUiThread { lastShot.value = bmp } }
                    }
                }
                controller.open(cam.cameraId, android.view.Surface(st), still) {}
            }
            override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(s: SurfaceTexture) = true
            override fun onSurfaceTextureUpdated(s: SurfaceTexture) {}
        }
    }

    private fun shoot() = controller.capture()

    override fun onDestroy() {
        controller.close(); depth.close()
        super.onDestroy()
    }
}

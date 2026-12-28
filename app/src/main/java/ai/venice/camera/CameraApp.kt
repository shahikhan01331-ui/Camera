package ai.venice.camera

import android.app.Application
import ai.venice.camera.pipeline.JobQueue

class CameraApp : Application() {
    override fun onCreate() {
        super.onCreate()
        JobQueue.start(Runtime.getRuntime().availableProcessors().coerceAtMost(3))
    }
}

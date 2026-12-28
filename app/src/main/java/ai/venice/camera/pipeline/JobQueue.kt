package ai.venice.camera.pipeline

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** বাউন্ডেড কিউ — ক্যাপচার থ্রেড কখনো ব্লক হবে না। */
object JobQueue {

    @Volatile private var exec: ThreadPoolExecutor? = null

    fun start(threads: Int) {
        exec = ThreadPoolExecutor(
            threads, threads, 30, TimeUnit.SECONDS,
            LinkedBlockingQueue(4),
            { r -> Thread(r, "vnc-job").apply { priority = Thread.NORM_PRIORITY - 1 } },
            ThreadPoolExecutor.DiscardOldestPolicy()
        )
    }

    fun submit(job: Runnable) { exec?.execute(job) }
}

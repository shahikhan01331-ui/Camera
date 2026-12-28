package ai.venice.camera.util

import android.os.Build
import android.os.PowerManager

/** থার্মাল স্ট্যাটাস অনুযায়ী ব্লার/ফ্রেম রেট বাজেট কমানো। */
class Thermal(private val pm: PowerManager) {

    enum class Level { OK, WARM, HOT }

    fun level(): Level = when (pm.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE, PowerManager.THERMAL_STATUS_LIGHT -> Level.OK
        PowerManager.THERMAL_STATUS_MODERATE -> Level.WARM
        else -> Level.HOT
    }

    /** HOT হলে হাই-স্পিড ভিডিও বন্ধ করে 30fps-এ নামাও। */
    fun shouldDowngradeFps(): Boolean = level() == Level.HOT

    /** WARM হলে ব্লার স্যাম্পল অর্ধেক। */
    fun sampleBudget(base: Int): Int = when (level()) {
        Level.OK -> base
        Level.WARM -> base / 2
        Level.HOT -> base / 4
    }
}

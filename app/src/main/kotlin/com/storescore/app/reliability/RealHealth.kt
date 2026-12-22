package com.storescore.app.reliability

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.storescore.app.core.DeviceHealth
import com.storescore.app.core.Health
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class RealHealth(private val context: Context, private val reliability: Reliability, private val maker: String? = Makers.current()) : Health {
    private val values = MutableStateFlow(look())
    override val state: StateFlow<DeviceHealth> = values

    override fun refresh() { values.value = look() }

    private fun look() = DeviceHealth(
        batteryExempt = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
        exactAlarms = reliability.alarms.exactAllowed,
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        aggressiveMaker = maker,
        recentKills = reliability.guard.recoveriesThisWeek(),
    )

    @SuppressLint("BatteryLife") // Continuous playback in a shop is exactly what the exemption is for; see docs/PERMISSIONS.md.
    override fun requestBatteryExemption() = open(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, own()),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), details(),
    )

    override fun requestExactAlarms() = open(
        *(if (Build.VERSION.SDK_INT >= 31) arrayOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, own())) else emptyArray()), details(),
    )

    override fun openMakerSettings() = open(*Makers.screens(maker).toTypedArray(), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), details())

    private fun own() = Uri.fromParts("package", context.packageName, null)
    private fun details() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, own())

    /** Opens the first screen this phone has. Makers move these around between versions, so every one of them may be missing. */
    private fun open(vararg candidates: Intent) {
        for (i in candidates) try {
            context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: RuntimeException) { Log.i("StoreScore", "no screen for $i") } // ActivityNotFoundException, or SecurityException for screens a maker has closed off
    }
}

/** Phone makers whose own battery managers stop background apps on top of what Android does. */
object Makers {
    private val known = setOf("samsung", "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "vivo", "oneplus")

    fun current(brand: String = Build.BRAND, manufacturer: String = Build.MANUFACTURER): String? =
        listOf(brand, manufacturer).map { it.lowercase() }.firstNotNullOfOrNull { b -> known.firstOrNull { b == it } }

    fun screens(maker: String?): List<Intent> = when (maker) {
        "samsung" -> listOf(
            screen("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            screen("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
            screen("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        )
        "xiaomi", "redmi", "poco" -> listOf(
            screen("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            screen("com.miui.securitycenter", "com.miui.powercenter.PowerSettings"),
        )
        "huawei", "honor" -> listOf(
            screen("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            screen("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            screen("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        )
        "oppo", "realme" -> listOf(
            screen("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            screen("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            screen("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        )
        "vivo" -> listOf(
            screen("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            screen("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
        )
        "oneplus" -> listOf(
            screen("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
            screen("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
        )
        else -> emptyList()
    }

    private fun screen(pkg: String, cls: String) = Intent().setComponent(ComponentName(pkg, cls))
}

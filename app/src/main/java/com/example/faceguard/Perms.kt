package com.example.faceguard

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * FROZEN CONTRACT — never rename or change signatures.
 *
 * Static helpers to check and open each required permission.
 */
object Perms {

    fun camera(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    fun notifications(c: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    fun accessibility(c: Context): Boolean {
        val list = Settings.Secure.getString(
            c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val cn = ComponentName(c.packageName, "com.example.faceguard.service.AppWatcher")
        return list.split(':').any {
            it.equals(cn.flattenToString(), ignoreCase = true) ||
            it.equals(cn.flattenToShortString(), ignoreCase = true)
        }
    }

    fun battery(c: Context) =
        (c.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(c.packageName)

    private fun go(c: Context, i: Intent) =
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun openAccessibility(c: Context) =
        go(c, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    @SuppressLint("BatteryLife")
    fun openBattery(c: Context) = go(c, Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${c.packageName}")))

    fun openAppInfo(c: Context) = go(c, Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${c.packageName}")))

    fun openAutostart(c: Context) {
        // OEM-specific autostart settings for Xiaomi, Oppo, Vivo.
        val targets = listOf(
            "com.miui.securitycenter" to
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to
                "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.vivo.permissionmanager" to
                "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
        )
        for ((pkg, cls) in targets) {
            try { go(c, Intent().setComponent(ComponentName(pkg, cls))); return }
            catch (e: Exception) { android.util.Log.d("FG", "autostart target not found: $pkg", e) }
        }
        openAppInfo(c)   // fallback: open app info if no OEM screen found
    }
}

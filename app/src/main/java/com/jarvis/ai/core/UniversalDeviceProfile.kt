package com.jarvis.ai.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build

data class DeviceCompatibilityReport(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val primaryAbi: String,
    val totalRamMb: Long,
    val ramTier: String,
    val isLowRamDevice: Boolean,
    val recommendedMaxContextTurns: Int
)

object UniversalDeviceProfile {

    fun inspectDevice(context: Context): DeviceCompatibilityReport {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamMb = if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else 0L
        val systemLowRam = activityManager?.isLowRamDevice ?: false
        val isLowRam = systemLowRam || (totalRamMb in 1..3200)

        val ramTier = when {
            totalRamMb <= 0L -> "UNKNOWN"
            totalRamMb <= 3200L -> "LOW RAM (<= 3 GB)"
            totalRamMb <= 6500L -> "MID RAM (4 - 6 GB)"
            else -> "HIGH RAM (8 GB+)"
        }

        val maxContext = when {
            isLowRam -> 4
            totalRamMb <= 6500L -> 8
            else -> 12
        }

        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

        return DeviceCompatibilityReport(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            primaryAbi = primaryAbi,
            totalRamMb = totalRamMb,
            ramTier = ramTier,
            isLowRamDevice = isLowRam,
            recommendedMaxContextTurns = maxContext
        )
    }

    fun shouldReduceAnimationsByDefault(context: Context): Boolean {
        return inspectDevice(context).isLowRamDevice
    }
}

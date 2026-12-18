package dev.shizzi

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import rikka.shizuku.Shizuku

sealed interface ShizukuState {
    data object NotInstalled : ShizukuState
    data object NotRunning : ShizukuState
    data object PermissionRequired : ShizukuState
    data class Ready(val uid: Int, val isRoot: Boolean) : ShizukuState
}

/** Single source of truth for Shizuku availability and authorization in the app process. */
object ShizukuGate {
    const val PERMISSION_REQUEST_CODE = 4103
    private const val ROOT_UID = 0

    fun currentState(context: Context): ShizukuState {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            return if (isInstalled(context)) ShizukuState.NotRunning else ShizukuState.NotInstalled
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return ShizukuState.PermissionRequired

        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
        return ShizukuState.Ready(uid, uid == ROOT_UID)
    }

    fun requestPermission() {
        check(runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            "Shizuku is not running"
        }
        if (runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)) return
        Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
    }

    private fun isInstalled(context: Context): Boolean {
        val packages = listOf("moe.shizuku.privileged.api", "moe.shizuku.redirect")
        return packages.any { name ->
            runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    context.packageManager.getPackageInfo(
                        name,
                        PackageManager.PackageInfoFlags.of(0),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(name, 0)
                }
            }.isSuccess
        }
    }
}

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
        val binderLive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val permissionGranted = binderLive && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val uid = if (permissionGranted) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        return resolveShizukuState(
            isInstalled = isInstalled(context),
            binderLive = binderLive,
            permissionGranted = permissionGranted,
            uid = uid,
        )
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

internal fun resolveShizukuState(
    isInstalled: Boolean,
    binderLive: Boolean,
    permissionGranted: Boolean,
    uid: Int,
): ShizukuState = when {
    !binderLive && isInstalled -> ShizukuState.NotRunning
    !binderLive -> ShizukuState.NotInstalled
    !permissionGranted || uid < 0 -> ShizukuState.PermissionRequired
    else -> ShizukuState.Ready(uid, uid == 0)
}

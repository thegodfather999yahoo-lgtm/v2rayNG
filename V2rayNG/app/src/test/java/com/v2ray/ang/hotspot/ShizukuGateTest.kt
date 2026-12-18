package com.v2ray.ang.hotspot

import dev.shizzi.ShizukuState
import dev.shizzi.resolveShizukuState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ShizukuGateTest {
    @Test
    fun distinguishesNotInstalledAndNotRunning() {
        assertEquals(
            ShizukuState.NotInstalled,
            resolveShizukuState(false, false, false, -1),
        )
        assertEquals(
            ShizukuState.NotRunning,
            resolveShizukuState(true, false, false, -1),
        )
    }

    @Test
    fun requiresPermissionBeforeReportingReady() {
        assertEquals(
            ShizukuState.PermissionRequired,
            resolveShizukuState(true, true, false, 2000),
        )
    }

    @Test
    fun unknownUidNeverCountsAsAuthorized() {
        assertEquals(
            ShizukuState.PermissionRequired,
            resolveShizukuState(true, true, true, -1),
        )
    }

    @Test
    fun reportsAuthorizedShellAndRootIdentities() {
        assertEquals(
            ShizukuState.Ready(uid = 2000, isRoot = false),
            resolveShizukuState(true, true, true, 2000),
        )
        assertEquals(
            ShizukuState.Ready(uid = 0, isRoot = true),
            resolveShizukuState(true, true, true, 0),
        )
    }
}

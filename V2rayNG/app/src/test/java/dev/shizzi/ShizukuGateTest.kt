package dev.shizzi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShizukuGateTest {

    @Test
    fun reportsNotInstalledWhenBinderIsUnavailableAndPackageIsAbsent() {
        assertEquals(
            ShizukuState.NotInstalled,
            resolveShizukuState(
                isInstalled = false,
                binderLive = false,
                permissionGranted = false,
                uid = -1,
            ),
        )
    }

    @Test
    fun reportsNotRunningWhenInstalledButBinderIsUnavailable() {
        assertEquals(
            ShizukuState.NotRunning,
            resolveShizukuState(
                isInstalled = true,
                binderLive = false,
                permissionGranted = false,
                uid = -1,
            ),
        )
    }

    @Test
    fun requiresPermissionWhenBinderIsLiveButPermissionIsMissing() {
        assertEquals(
            ShizukuState.PermissionRequired,
            resolveShizukuState(
                isInstalled = true,
                binderLive = true,
                permissionGranted = false,
                uid = -1,
            ),
        )
    }

    @Test
    fun rejectsInvalidUidEvenWhenPermissionFlagIsTrue() {
        assertEquals(
            ShizukuState.PermissionRequired,
            resolveShizukuState(
                isInstalled = true,
                binderLive = true,
                permissionGranted = true,
                uid = -1,
            ),
        )
    }

    @Test
    fun reportsReadyForRootAndNonRootAuthorizations() {
        assertEquals(
            ShizukuState.Ready(uid = 0, isRoot = true),
            resolveShizukuState(true, true, true, 0),
        )
        assertEquals(
            ShizukuState.Ready(uid = 2000, isRoot = false),
            resolveShizukuState(true, true, true, 2000),
        )
    }

    @Test
    fun bindAttemptRegistryRejectsStaleCallbacksAndPreservesNewAttempt() {
        val registry = BindAttemptRegistry<Any>()
        val first = Any()
        val second = Any()

        registry.activate(first)
        assertTrue(registry.isActive(first))

        registry.activate(second)
        assertFalse(registry.isActive(first))
        assertTrue(registry.isActive(second))
        assertFalse(registry.invalidate(first))
        assertTrue(registry.isActive(second))
        assertTrue(registry.invalidate(second))
        assertFalse(registry.isActive(second))
    }

    @Test
    fun invalidatingActiveAttemptReturnsOnlyTheCurrentToken() {
        val registry = BindAttemptRegistry<Any>()
        val first = Any()
        val second = Any()

        registry.activate(first)
        assertEquals(first, registry.invalidateActive())
        assertEquals(null, registry.invalidateActive())

        registry.activate(second)
        assertEquals(second, registry.invalidateActive())
    }
}

package dev.shizzi

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShizukuBindPolicyTest {

    @Test
    fun clientWaitsLongerThanShizukuUserServiceStartupDeadline() {
        assertTrue(
            ShizukuBindPolicy.BIND_TIMEOUT_MS > ShizukuBindPolicy.USER_SERVICE_START_TIMEOUT_MS,
        )
    }
}

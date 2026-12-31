package dev.shizzi

/**
 * Shizuku allows up to 30 seconds for a UserService process to start.
 * Keep the client deadline above that server-side startup window so slow shell
 * process startup does not become a false bind failure.
 */
internal object ShizukuBindPolicy {
    const val USER_SERVICE_START_TIMEOUT_MS = 30_000L
    const val BIND_TIMEOUT_MS = 35_000L
}

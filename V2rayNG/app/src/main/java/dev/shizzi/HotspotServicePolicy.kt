package dev.shizzi

internal enum class HelperSessionState { IDLE, STARTING, ACTIVE, ERROR }

internal data class HelperSessionStatus(
    val state: HelperSessionState,
    val detail: String,
)

/** Never claim tethering is active until TUN and upstream verification have succeeded. */
internal object HotspotServicePolicy {
    fun start(engineReady: Boolean): HelperSessionStatus =
        if (engineReady) {
            HelperSessionStatus(HelperSessionState.STARTING, "engine accepted start")
        } else {
            HelperSessionStatus(
                HelperSessionState.ERROR,
                "Hotspot engine is not attached; refusing to start without VPN routing.",
            )
        }

    fun stop(): HelperSessionStatus =
        HelperSessionStatus(HelperSessionState.IDLE, "stopped")
}

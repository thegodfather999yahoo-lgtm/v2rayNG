package com.v2ray.ang.ui.mobile

import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import dev.shizzi.HotspotServicePolicy
import dev.shizzi.ShizukuGate
import dev.shizzi.ShizukuState
import dev.shizzi.ShizukuStateObserver
import dev.shizzi.TetherClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

/** In-app control surface for the Shizuku-backed, VPN-only Wi-Fi hotspot. */
class HotspotActivity : BaseComponentActivity() {
    private val tetherClient by lazy { TetherClient(applicationContext) }
    private var shizukuState by mutableStateOf<ShizukuState>(ShizukuState.NotInstalled)
    private var sessionState by mutableStateOf("IDLE")
    private var sessionDetail by mutableStateOf("")
    private var dnsServers by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var cleanupPending by mutableStateOf(false)
    @Volatile
    private var sessionStatusKnown = false
    private lateinit var stateObserver: ShizukuStateObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionDetail = getString(R.string.hotspot_initial_detail)
        tetherClient.onServiceLost = {
            // Fence stale IDLE status immediately, before the UI callback is queued.
            sessionStatusKnown = false
            runOnUiThread {
                sessionState = "ERROR"
                cleanupPending = true
                sessionDetail = getString(R.string.hotspot_helper_disconnected_detail)
            }
        }
        stateObserver = ShizukuStateObserver(this) { state ->
            runOnUiThread {
                shizukuState = state
                if (state is ShizukuState.Ready) refreshStatus()
            }
        }
        stateObserver.start()
        refreshStatus()
    }

    override fun onDestroy() {
        if (::stateObserver.isInitialized) stateObserver.stop()
        tetherClient.onServiceLost = null
        // A daemon may own the active hotspot after this screen closes. Remove it only
        // after a successful status RPC confirms that the session is fully idle.
        val removeIdleHelper = HotspotServicePolicy.shouldRemoveHelperOnExit(
            statusKnown = sessionStatusKnown,
            sessionState = sessionState,
            cleanupPending = cleanupPending,
        )
        tetherClient.unbind(remove = removeIdleHelper)
        super.onDestroy()
    }

    @Composable
    override fun ScreenContent() {
        val colors = MaterialTheme.colorScheme
        val statusColor = when (sessionState.uppercase()) {
            "ACTIVE" -> colors.secondary
            "ERROR" -> colors.error
            else -> colors.outline
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = stringResource(R.string.hotspot_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(R.string.hotspot_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.hotspot_status, sessionStateLabel(sessionState)),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(statusColor, CircleShape),
                        )
                    }
                    Text(
                        text = sessionDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.hotspot_vpn_required),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondary,
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hotspot_shizuku_state, shizukuLabel(shizukuState)),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                    )
                    if (shizukuState !is ShizukuState.Ready) {
                        Button(
                            onClick = {
                                runCatching { ShizukuGate.requestPermission() }
                                    .onFailure {
                                        sessionDetail = it.message
                                            ?: getString(R.string.hotspot_permission_request_failed)
                                    }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.hotspot_grant_permission))
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hotspot_dns_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                    )
                    OutlinedTextField(
                        value = dnsServers,
                        onValueChange = { dnsServers = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.hotspot_dns_label)) },
                        supportingText = { Text(stringResource(R.string.hotspot_dns_hint)) },
                        singleLine = true,
                        enabled = sessionState != "ACTIVE" && !busy,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { runOperation { tetherClient.start(dnsServers = dnsServers) } },
                    enabled = !busy && shizukuState is ShizukuState.Ready && sessionState == "IDLE",
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(stringResource(R.string.hotspot_start))
                }
                OutlinedButton(
                    onClick = { runOperation { tetherClient.stop() } },
                    enabled = !busy && shizukuState is ShizukuState.Ready && sessionState != "IDLE",
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(stringResource(R.string.hotspot_stop))
                }
            }

            TextButton(
                onClick = { refreshStatus() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.hotspot_refresh))
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceVariant.copy(alpha = 0.5f),
            ) {
                Text(
                    text = stringResource(R.string.hotspot_safety_note),
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }

    private fun shizukuLabel(state: ShizukuState): String = when (state) {
        ShizukuState.NotInstalled -> getString(R.string.hotspot_shizuku_not_installed)
        ShizukuState.NotRunning -> getString(R.string.hotspot_shizuku_not_running)
        ShizukuState.PermissionRequired -> getString(R.string.hotspot_shizuku_permission_required)
        is ShizukuState.Ready -> getString(
            if (state.isRoot) R.string.hotspot_shizuku_ready_root
            else R.string.hotspot_shizuku_ready_adb
        )
    }

    private fun sessionStateLabel(state: String): String = getString(
        when (state.uppercase()) {
            "IDLE" -> R.string.hotspot_state_idle
            "STARTING" -> R.string.hotspot_state_starting
            "ACTIVE" -> R.string.hotspot_state_active
            "STOPPING" -> R.string.hotspot_state_stopping
            "ERROR" -> R.string.hotspot_state_error
            else -> R.string.hotspot_state_unknown
        }
    )

    private fun refreshStatus() {
        if (shizukuState !is ShizukuState.Ready) return
        runOperation { tetherClient.status() }
    }

    private fun runOperation(operation: suspend () -> String) {
        if (busy) return
        lifecycleScope.launch {
            sessionStatusKnown = false
            busy = true
            try {
                applyStatus(operation())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                sessionState = "ERROR"
                // A failed RPC leaves helper cleanup state unknown; retain the daemon
                // until a successful status/stop call proves its resources are released.
                cleanupPending = true
                sessionDetail = failure.message ?: failure.javaClass.simpleName
            } finally {
                busy = false
            }
        }
    }

    private fun applyStatus(raw: String) {
        val json = JSONObject(raw)
        sessionState = json.optString("state", "UNKNOWN")
        cleanupPending = json.optBoolean("cleanupPending", sessionState != "IDLE")
        sessionDetail = json.optString("detail").takeIf(String::isNotBlank)
            ?: getString(R.string.hotspot_detail_unavailable)
        sessionStatusKnown = true
    }
}

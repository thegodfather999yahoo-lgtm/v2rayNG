package com.v2ray.ang.ui.mobile

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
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
import dev.shizzi.ShizukuGate
import dev.shizzi.ShizukuState
import dev.shizzi.ShizukuStateObserver
import dev.shizzi.TetherClient
import kotlinx.coroutines.launch
import org.json.JSONObject

/** In-app control surface for the Shizuku-backed, VPN-only Wi-Fi hotspot. */
class HotspotActivity : BaseComponentActivity() {
    private val tetherClient by lazy { TetherClient(applicationContext) }
    private var shizukuState by mutableStateOf<ShizukuState>(ShizukuState.NotInstalled)
    private var sessionState by mutableStateOf("IDLE")
    private var sessionDetail by mutableStateOf("Connect the phone VPN before starting Hotspot.")
    private var dnsServers by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var cleanupPending by mutableStateOf(false)
    private lateinit var stateObserver: ShizukuStateObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tetherClient.onServiceLost = {
            runOnUiThread {
                sessionState = "ERROR"
                cleanupPending = true
                sessionDetail = "Shizuku helper disconnected. Check Shizuku and retry."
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
        // Remove an idle helper to avoid keeping a daemon process alive unnecessarily.
        // Keep a non-idle helper alive so its VPN-loss guard and cleanup retry can finish.
        tetherClient.unbind(remove = !cleanupPending)
        super.onDestroy()
    }

    @Composable
    override fun ScreenContent() {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.hotspot_title))
            Text(stringResource(R.string.hotspot_description))
            Text(stringResource(R.string.hotspot_shizuku_state, shizukuLabel(shizukuState)))
            if (shizukuState !is ShizukuState.Ready) {
                Button(
                    onClick = {
                        runCatching { ShizukuGate.requestPermission() }
                            .onFailure { sessionDetail = it.message ?: "Could not request Shizuku permission." }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.hotspot_grant_permission)) }
            }
            Text(stringResource(R.string.hotspot_vpn_required))
            OutlinedTextField(
                value = dnsServers,
                onValueChange = { dnsServers = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.hotspot_dns_label)) },
                supportingText = { Text(stringResource(R.string.hotspot_dns_hint)) },
                singleLine = true,
                enabled = sessionState != "ACTIVE" && !busy,
            )
            Text(stringResource(R.string.hotspot_status, sessionState))
            Text(sessionDetail)
            Button(
                onClick = { runOperation { tetherClient.start(dnsServers = dnsServers) } },
                enabled = !busy && shizukuState is ShizukuState.Ready && sessionState == "IDLE",
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.hotspot_start)) }
            Button(
                onClick = { runOperation { tetherClient.stop() } },
                enabled = !busy && shizukuState is ShizukuState.Ready && sessionState != "IDLE",
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.hotspot_stop)) }
            TextButton(onClick = { refreshStatus() }, enabled = !busy) {
                Text(stringResource(R.string.hotspot_refresh))
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.hotspot_safety_note))
        }
    }

    private fun shizukuLabel(state: ShizukuState): String = when (state) {
        ShizukuState.NotInstalled -> "Not installed"
        ShizukuState.NotRunning -> "Not running"
        ShizukuState.PermissionRequired -> "Permission required"
        is ShizukuState.Ready -> if (state.isRoot) "Ready (root)" else "Ready (ADB)"
    }

    private fun refreshStatus() {
        if (shizukuState !is ShizukuState.Ready) return
        runOperation { tetherClient.status() }
    }

    private fun runOperation(operation: suspend () -> String) {
        if (busy) return
        lifecycleScope.launch {
            busy = true
            try {
                applyStatus(operation())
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
        sessionDetail = json.optString("detail", "No status detail")
    }
}

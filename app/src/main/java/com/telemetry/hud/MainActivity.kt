package com.telemetry.hud

import android.Manifest
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.text.format.Formatter
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.telemetry.hud.data.HUDWebSocketClient
import com.telemetry.hud.data.MockTelemetryProvider
import com.telemetry.hud.data.TelemetryData
import com.telemetry.hud.data.TelemetryPacketDecoder
import com.telemetry.hud.ui.HUDHomeScreen
import com.telemetry.hud.ui.theme.HUDTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.net.NetworkInterface
import java.util.Collections

// Classe principal
class MainActivity : ComponentActivity() {

    private val telemetryState = MutableStateFlow(TelemetryData())
    private val deviceIpState = MutableStateFlow("0.0.0.0")
    private val serverIpState = MutableStateFlow("192.168.1.15")
    private val isWsConnectedState = MutableStateFlow(false)

    private var simulationJob: Job? = null
    private var watchdogJob: Job? = null
    @Volatile
    private var lastPacketTimestamp: Long = 0L

    private val wsClient by lazy {
        HUDWebSocketClient(
            onTelemetryReceived = { data ->
                lastPacketTimestamp = System.currentTimeMillis()
                telemetryState.value = data
            },
            onConnectionStateChanged = { connected ->
                isWsConnectedState.value = connected
            }
        )
    }

    private val udpReceiver by lazy {
        ProjectCarsUDPReceiver(context = applicationContext) { rawBytes ->
            val decoded = TelemetryPacketDecoder.decode(rawBytes)
            if (decoded != null) {
                lastPacketTimestamp = System.currentTimeMillis()
                telemetryState.value = decoded
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        lifecycleScope.launch {
            udpReceiver.startListening()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Manter a tela ligada no painel do carro
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Carregar IP do Servidor salvo nas preferências
        val prefs = getSharedPreferences("hud_prefs", Context.MODE_PRIVATE)
        val savedServerIp = prefs.getString("server_ip", "192.168.1.15") ?: "192.168.1.15"
        serverIpState.value = savedServerIp

        // Obter IP local da rede
        deviceIpState.value = getLocalIpAddress()

        // Solicitar permissões se necessário
        requestRequiredPermissions()

        // Conectar via WebSocket ao Servidor Relay (porta 8088)
        wsClient.connect(savedServerIp, 8088)

        // Inicia também a escuta UDP local como fallback
        lifecycleScope.launch {
            udpReceiver.startListening()
        }

        // Inicia o monitor de timeout (Watchdog) para conexão de rede
        startWatchdog()

        setContent {
            HUDTheme(darkTheme = true) {
                val telemetryData by telemetryState.collectAsState()
                val deviceIp by deviceIpState.collectAsState()
                val serverIp by serverIpState.collectAsState()
                val isWsConnected by isWsConnectedState.collectAsState()
                var isMirrorMode by remember { mutableStateOf(false) }
                var isUseMph by remember { mutableStateOf(false) }
                var isSimulationMode by remember { mutableStateOf(false) }

                HUDHomeScreen(
                    telemetryData = telemetryData,
                    deviceIp = deviceIp,
                    serverIp = serverIp,
                    isWsConnected = isWsConnected,
                    isMirrorMode = isMirrorMode,
                    isUseMph = isUseMph,
                    isSimulationMode = isSimulationMode,
                    onServerIpChanged = { newIp ->
                        serverIpState.value = newIp
                        prefs.edit().putString("server_ip", newIp).apply()
                        wsClient.connect(newIp, 8088)
                    },
                    onToggleMirrorMode = { isMirrorMode = !isMirrorMode },
                    onToggleUnit = { isUseMph = !isUseMph },
                    onToggleSimulation = {
                        isSimulationMode = !isSimulationMode
                        toggleSimulationMode(isSimulationMode)
                    }
                )
            }
        }
    }

    private fun requestRequiredPermissions() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)

        if (permissions.isNotEmpty()) {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    private fun getLocalIpAddress(): String {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val wifiInfo = wifiManager?.connectionInfo
            if (wifiInfo != null && wifiInfo.ipAddress != 0) {
                @Suppress("DEPRECATION")
                return Formatter.formatIpAddress(wifiInfo.ipAddress)
            }

            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                        val host = addr.hostAddress
                        if (host != null && !host.startsWith("127.")) {
                            return host
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return "127.0.0.1"
    }

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = lifecycleScope.launch {
            while (true) {
                delay(1000)
                if (simulationJob == null && lastPacketTimestamp > 0 && (System.currentTimeMillis() - lastPacketTimestamp > 2500)) {
                    if (telemetryState.value.isConnected) {
                        telemetryState.value = telemetryState.value.copy(isConnected = false)
                    }
                }
            }
        }
    }

    private fun toggleSimulationMode(enable: Boolean) {
        if (enable) {
            wsClient.disconnect()
            udpReceiver.stopListening()
            simulationJob?.cancel()
            simulationJob = lifecycleScope.launch {
                MockTelemetryProvider.generateSimulationFlow().collect { data ->
                    telemetryState.value = data
                }
            }
        } else {
            simulationJob?.cancel()
            simulationJob = null
            lastPacketTimestamp = 0L
            telemetryState.value = TelemetryData()
            wsClient.connect(serverIpState.value, 8088)
            lifecycleScope.launch {
                udpReceiver.startListening()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        watchdogJob?.cancel()
        simulationJob?.cancel()
        wsClient.disconnect()
        udpReceiver.stopListening()
    }
}

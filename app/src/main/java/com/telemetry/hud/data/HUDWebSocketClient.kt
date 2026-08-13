package com.telemetry.hud.data

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente WebSocket de alta performance para se conectar ao Servidor Relay Proxy (hud_relay_server.py).
 */
class HUDWebSocketClient(
    private val onTelemetryReceived: (TelemetryData) -> Unit,
    private val onConnectionStateChanged: (Boolean) -> Unit
) {

    private var client: OkHttpClient? = null
    private var webSocket: WebSocket? = null
    private var lastServerIp: String = ""
    private var lastPort: Int = 8088
    private var isManuallyDisconnected = false

    fun connect(serverIp: String, port: Int = 8088) {
        isManuallyDisconnected = false
        disconnectInternal()

        val cleanIp = serverIp.trim()
        if (cleanIp.isEmpty() || cleanIp == "0.0.0.0") return

        lastServerIp = cleanIp
        lastPort = port

        val wsUrl = "ws://$cleanIp:$port/ws"
        Log.d("HUD_WS", "Iniciando conexão WebSocket com: $wsUrl")

        client = OkHttpClient.Builder()
            .pingInterval(3, TimeUnit.SECONDS) // Mantém o WebSocket ativo enviando pings a cada 3s
            .readTimeout(0, TimeUnit.SECONDS)  // Sem timeout de leitura em streams de longa duração
            .writeTimeout(10, TimeUnit.SECONDS)
            .connectTimeout(5, TimeUnit.SECONDS)
            .build()

        val request = Request.Builder()
            .url(wsUrl)
            .build()

        webSocket = client?.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("HUD_WS", "Conexão WebSocket estabelecida com sucesso com $cleanIp:$port")
                onConnectionStateChanged(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    val telemetry = TelemetryData(
                        gameSource = json.optString("gameSource", "ETS2"),
                        speedKmh = json.optDouble("speedKmh", 0.0).toFloat(),
                        speedMph = json.optDouble("speedMph", 0.0).toFloat(),
                        rpm = json.optInt("rpm", 0),
                        maxRpm = json.optInt("maxRpm", 2500),
                        gear = json.optInt("gear", 0),
                        gearDisplay = json.optString("gearDisplay", "N"),
                        throttle = json.optDouble("throttle", 0.0).toFloat(),
                        brake = json.optDouble("brake", 0.0).toFloat(),
                        retarderLevel = json.optInt("retarder", json.optInt("retarderLevel", 0)),
                        cruiseControlKmh = json.optInt("cruiseControlKmh", 0),
                        blinkerLeft = json.optBoolean("blinkerLeft", false),
                        blinkerRight = json.optBoolean("blinkerRight", false),
                        parkBrake = json.optBoolean("parkBrake", false),
                        fuelPct = json.optDouble("fuelPct", 1.0).toFloat(),
                        truckModel = json.optString("truckModel", "Euro Truck 2"),
                        packetSequence = json.optInt("packetSequence", 0),
                        isConnected = json.optBoolean("isConnected", true),
                        isSimulation = false
                    )
                    onTelemetryReceived(telemetry)
                } catch (e: Exception) {
                    Log.e("HUD_WS", "Erro ao decodificar JSON WebSocket: ${e.message}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("HUD_WS", "Falha no WebSocket: ${t.message}")
                onConnectionStateChanged(false)
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("HUD_WS", "Conexão WebSocket fechada: $reason")
                onConnectionStateChanged(false)
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (!isManuallyDisconnected && lastServerIp.isNotEmpty()) {
            Thread {
                try {
                    Thread.sleep(2000)
                    if (!isManuallyDisconnected && lastServerIp.isNotEmpty()) {
                        Log.d("HUD_WS", "Reconectando automaticamente ao servidor Relay...")
                        connect(lastServerIp, lastPort)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }.start()
        }
    }

    fun disconnect() {
        isManuallyDisconnected = true
        disconnectInternal()
    }

    private fun disconnectInternal() {
        try {
            webSocket?.close(1000, "Desconectado pelo aplicativo")
            client?.dispatcher?.executorService?.shutdown()
        } catch (e: Exception) {
            Log.e("HUD_WS", "Erro ao desconectar WebSocket: ${e.message}")
        } finally {
            webSocket = null
            client = null
        }
    }
}

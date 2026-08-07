package com.telemetry.hud

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

/**
 * Receptor de pacotes UDP na porta 5606 para o jogo Project CARS 2.
 * Adquire WifiManager.MulticastLock para evitar o bloqueio de pacotes broadcast no Android.
 */
class ProjectCarsUDPReceiver(
    private val context: Context,
    private val port: Int = 5606,
    private val onPacketReceived: (ByteArray) -> Unit
) {

    private var socket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile
    private var isRunning = false
    private val bufferSize = 1500 // Tamanho máximo padrão para pacotes UDP do pCARS2

    suspend fun startListening() = withContext(Dispatchers.IO) {
        try {
            stopListening() // Garantir limpeza prévia
            
            acquireMulticastLock()

            socket = DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(port))
            }
            
            isRunning = true
            val buffer = ByteArray(bufferSize)
            val packet = DatagramPacket(buffer, buffer.size)

            Log.d("UDP_RECEIVER", "Servidor UDP iniciado na porta $port (MulticastLock ativo). Aguardando sinal do jogo...")

            while (isRunning) {
                try {
                    val currentSocket = socket ?: break
                    currentSocket.receive(packet)
                    
                    if (packet.length > 0) {
                        val rawData = packet.data.copyOfRange(0, packet.length)
                        onPacketReceived(rawData)
                    }
                } catch (e: Exception) {
                    if (!isRunning) break
                    Log.e("UDP_RECEIVER", "Erro ao receber pacote: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("UDP_RECEIVER", "Erro ao inicializar socket UDP na porta $port: ${e.message}")
        } finally {
            stopListeningInternal()
        }
    }

    private fun acquireMulticastLock() {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                multicastLock = wifiManager.createMulticastLock("ProjectCarsUDPMulticastLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
                Log.d("UDP_RECEIVER", "WifiManager.MulticastLock adquirido com sucesso.")
            }
        } catch (e: Exception) {
            Log.e("UDP_RECEIVER", "Erro ao adquirir MulticastLock: ${e.message}")
        }
    }

    fun stopListening() {
        isRunning = false
        stopListeningInternal()
    }

    private fun stopListeningInternal() {
        try {
            socket?.close()
        } catch (e: Exception) {
            Log.e("UDP_RECEIVER", "Erro ao fechar socket: ${e.message}")
        } finally {
            socket = null
        }

        try {
            multicastLock?.let {
                if (it.isHeld) {
                    it.release()
                    Log.d("UDP_RECEIVER", "WifiManager.MulticastLock liberado.")
                }
            }
        } catch (e: Exception) {
            Log.e("UDP_RECEIVER", "Erro ao liberar MulticastLock: ${e.message}")
        } finally {
            multicastLock = null
            Log.d("UDP_RECEIVER", "Servidor UDP parado.")
        }
    }
}

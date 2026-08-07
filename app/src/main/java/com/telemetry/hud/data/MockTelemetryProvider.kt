package com.telemetry.hud.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.sin

/**
 * Provedor de telemetria simulada para demonstrar o HUD em ação sem a necessidade do jogo.
 */
object MockTelemetryProvider {

    fun generateSimulationFlow(): Flow<TelemetryData> = flow {
        var currentSpeedKmh = 0f
        var currentGear = 1
        var currentRpm = 1200
        val maxRpm = 8500
        val maxGear = 6
        var packetSeq = 0

        while (true) {
            packetSeq++
            
            // Simula aceleração e trocas de marcha esportivas
            currentRpm += 180
            currentSpeedKmh += (currentGear * 1.8f)

            if (currentRpm >= maxRpm) {
                if (currentGear < maxGear) {
                    currentGear++
                    currentRpm = 4500 // Queda de RPM após troca de marcha
                } else {
                    currentRpm = maxRpm - (sin(packetSeq * 0.5) * 200).toInt() // Limitador de giro
                }
            }

            if (currentSpeedKmh > 290f) {
                // Reinicia ciclo após alta velocidade
                currentSpeedKmh = 0f
                currentGear = 1
                currentRpm = 1200
            }

            val gearDisplay = when (currentGear) {
                0 -> "N"
                else -> currentGear.toString()
            }

            val speedMph = currentSpeedKmh * 0.621371f
            val throttleSim = (currentRpm / maxRpm.toFloat()).coerceIn(0.2f, 1.0f)
            val brakeSim = if (currentRpm > 8000) 0.3f else 0.0f

            emit(
                TelemetryData(
                    speedKmh = currentSpeedKmh,
                    speedMph = speedMph,
                    rpm = currentRpm,
                    maxRpm = maxRpm,
                    gear = currentGear,
                    gearDisplay = gearDisplay,
                    throttle = throttleSim,
                    brake = brakeSim,
                    packetSequence = packetSeq,
                    isConnected = true,
                    isSimulation = true
                )
            )

            delay(16) // Aproximadamente 60Hz (como no pCARS2)
        }
    }
}

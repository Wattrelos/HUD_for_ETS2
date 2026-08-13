package com.telemetry.hud.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Provedor de telemetria simulada para demonstrar o HUD do ETS2 em ação sem necessidade do jogo.
 */
object MockTelemetryProvider {

    fun generateSimulationFlow(): Flow<TelemetryData> = flow {
        var currentSpeedKmh = 0f
        var currentGear = 1
        var currentRpm = 800
        val maxRpm = 2500
        val maxGear = 12
        var packetSeq = 0
        var cruiseSpeed = 0
        var blinkerTimer = 0

        while (true) {
            packetSeq++
            blinkerTimer++

            // Simula aceleração e trocas de marcha típicas de caminhão diesel
            currentRpm += 35
            currentSpeedKmh += 0.5f

            if (currentRpm >= 2050) {
                if (currentGear < maxGear) {
                    currentGear++
                    currentRpm = 1100 // Caimento de rotação característico de diesel
                } else {
                    currentRpm = 1450
                    currentSpeedKmh = 85.0f
                    cruiseSpeed = 85
                }
            }

            if (currentSpeedKmh > 90f) {
                currentSpeedKmh = 0f
                currentGear = 1
                currentRpm = 800
                cruiseSpeed = 0
            }

            val gearDisplay = when {
                currentGear == 0 -> "N"
                currentGear < 0 -> "R1"
                else -> currentGear.toString()
            }

            val speedMph = currentSpeedKmh * 0.621371f
            val throttleSim = (currentRpm / maxRpm.toFloat()).coerceIn(0.2f, 0.9f)
            val brakeSim = 0.0f
            val isBlinkerLeft = (blinkerTimer % 40 in 0..19) && (currentGear in 3..4)
            val isBlinkerRight = (blinkerTimer % 40 in 0..19) && (currentGear in 8..9)

            emit(
                TelemetryData(
                    gameSource = "ETS2",
                    speedKmh = currentSpeedKmh,
                    speedMph = speedMph,
                    rpm = currentRpm,
                    maxRpm = maxRpm,
                    gear = currentGear,
                    gearDisplay = gearDisplay,
                    throttle = throttleSim,
                    brake = brakeSim,
                    retarderLevel = if (currentSpeedKmh > 80f && currentRpm < 1200) 2 else 0,
                    cruiseControlKmh = cruiseSpeed,
                    blinkerLeft = isBlinkerLeft,
                    blinkerRight = isBlinkerRight,
                    parkBrake = (currentSpeedKmh == 0f),
                    fuelPct = 0.85f,
                    truckModel = "Scania S 730 V8",
                    packetSequence = packetSeq,
                    isConnected = true,
                    isSimulation = true
                )
            )

            delay(30) // ~33 FPS
        }
    }
}


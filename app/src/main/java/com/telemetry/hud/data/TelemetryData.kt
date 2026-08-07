package com.telemetry.hud.data

/**
 * Modelo de dados de telemetria processados para exibição no HUD.
 */
data class TelemetryData(
    val speedKmh: Float = 0f,
    val speedMph: Float = 0f,
    val rpm: Int = 0,
    val maxRpm: Int = 7000,
    val gear: Int = 0,             // 0 = Neutral, 15 = Reverse, 1..14 = Marchas
    val gearDisplay: String = "N", // "N", "R", "1", "2", etc.
    val throttle: Float = 0f,       // 0.0 a 1.0 (opcional para gauge)
    val brake: Float = 0f,          // 0.0 a 1.0 (opcional para gauge)
    val packetSequence: Int = 0,
    val isConnected: Boolean = false,
    val isSimulation: Boolean = false
)

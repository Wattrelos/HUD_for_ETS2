package com.telemetry.hud.data

/**
 * Modelo de dados de telemetria processados para exibição no HUD (Project CARS & ETS2).
 */
data class TelemetryData(
    val gameSource: String = "ETS2",
    val speedKmh: Float = 0f,
    val speedMph: Float = 0f,
    val rpm: Int = 0,
    val maxRpm: Int = 2500,
    val gear: Int = 0,             // 0 = Neutral, <0 = Reverse, 1..18 = Marchas
    val gearDisplay: String = "N", // "N", "R1", "C1", "1", "2", etc.
    val throttle: Float = 0f,       // 0.0 a 1.0
    val brake: Float = 0f,          // 0.0 a 1.0
    val retarderLevel: Int = 0,     // 0 a 5
    val cruiseControlKmh: Int = 0,  // Velocidade do piloto automático (0 = desligado)
    val blinkerLeft: Boolean = false,
    val blinkerRight: Boolean = false,
    val parkBrake: Boolean = false,
    val fuelPct: Float = 1.0f,      // Nível de combustível 0.0 a 1.0
    val truckModel: String = "Euro Truck 2",
    val packetSequence: Int = 0,
    val isConnected: Boolean = false,
    val isSimulation: Boolean = false
)


package com.telemetry.hud.data

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decodificador binário compatível com Project CARS 1 (Modo 1367 bytes)
 * e Project CARS 2 v2 (Modo 1347 bytes, Packet Type 0).
 */
object TelemetryPacketDecoder {

    /**
     * Decodifica os bytes brutos recebidos via UDP.
     * Suporta ambos os formatos de protocolo (pCARS 1 e pCARS 2).
     */
    fun decode(bytes: ByteArray): TelemetryData? {
        if (bytes.size < 135) return null

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        val speedMs: Float
        val rpm: Int
        val maxRpm: Int
        val gearIndex: Int
        val throttleRaw: Int
        val brakeRaw: Int
        val packetNumber: Int

        if (bytes.size >= 1360) {
            // --- PROTOCOLO PROJECT CARS 1 (1367 BYTES) ---
            packetNumber = buffer.getShort(0).toInt() and 0xFFFF
            speedMs = buffer.getFloat(120)
            rpm = buffer.getShort(124).toInt() and 0xFFFF
            val maxRpmRaw = buffer.getShort(126).toInt() and 0xFFFF
            maxRpm = if (maxRpmRaw > 0) maxRpmRaw else 7000

            val gearByte = bytes[128].toInt() and 0xFF
            gearIndex = gearByte and 0x0F

            throttleRaw = bytes[6].toInt() and 0xFF
            brakeRaw = bytes[7].toInt() and 0xFF
        } else {
            // --- PROTOCOLO PROJECT CARS 2 V2 (1347 BYTES, PACKET TYPE 0 - TELEMETRY) ---
            packetNumber = buffer.getInt(0)

            // No header base do pCARS 2 (12 bytes):
            // byte 10 = mPacketType (0 = TelemetryData)
            val packetType = bytes[10].toInt() and 0xFF
            if (packetType != 0) return null

            // Offset 29 = sBrake (uint8, 0..255)
            // Offset 30 = sThrottle (uint8, 0..255)
            brakeRaw = bytes[29].toInt() and 0xFF
            throttleRaw = bytes[30].toInt() and 0xFF

            // Offset 36 = sSpeed (Float 4 bytes, m/s)
            speedMs = buffer.getFloat(36)

            // Offset 40 = sRpm (uint16 2 bytes)
            rpm = buffer.getShort(40).toInt() and 0xFFFF

            // Offset 42 = sMaxRpm (uint16 2 bytes)
            val maxRpmRaw = buffer.getShort(42).toInt() and 0xFFFF
            maxRpm = if (maxRpmRaw > 0) maxRpmRaw else 7000

            // Offset 45 = sGearNumGears (uint8)
            // Bits 0..3 (Low 4 bits) = sGear (Marcha Atual: 0=N, 15=R, 1..14=1..14)
            // Bits 4..7 (High 4 bits) = sNumGears (Total de marchas do carro)
            val gearRaw = bytes[45].toInt() and 0xFF
            gearIndex = gearRaw and 0x0F
        }

        val speedKmh = (speedMs * 3.6f).coerceAtLeast(0f)
        val speedMph = (speedMs * 2.23694f).coerceAtLeast(0f)

        val gearDisplay = when (gearIndex) {
            15 -> "R"
            0 -> "N"
            else -> gearIndex.toString()
        }

        return TelemetryData(
            speedKmh = speedKmh,
            speedMph = speedMph,
            rpm = rpm,
            maxRpm = maxRpm,
            gear = gearIndex,
            gearDisplay = gearDisplay,
            throttle = (throttleRaw / 255f).coerceIn(0f, 1f),
            brake = (brakeRaw / 255f).coerceIn(0f, 1f),
            packetSequence = packetNumber,
            isConnected = true,
            isSimulation = false
        )
    }
}

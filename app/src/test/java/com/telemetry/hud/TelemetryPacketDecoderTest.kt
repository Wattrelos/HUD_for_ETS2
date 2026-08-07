package com.telemetry.hud

import com.telemetry.hud.data.TelemetryPacketDecoder
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class TelemetryPacketDecoderTest {

    @Test
    fun testDecodePCars1Protocol1367Bytes() {
        val bytes = ByteArray(1367)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        // Build version / Sequence at 0
        buffer.putShort(0, 1108.toShort())

        // Throttle & Brake at offset 6 e 7
        bytes[6] = 200.toByte()
        bytes[7] = 50.toByte()

        // Speed at offset 120 (33.33 m/s = 120 Km/h)
        buffer.putFloat(120, 33.333336f)

        // RPM at offset 124 (2800 RPM)
        buffer.putShort(124, 2800.toShort())

        // Max RPM at offset 126 (7500 RPM)
        buffer.putShort(126, 7500.toShort())

        // Gear at offset 128 (2 = Marcha 2)
        bytes[128] = 2.toByte()

        val decoded = TelemetryPacketDecoder.decode(bytes)

        assertNotNull(decoded)
        assertEquals(120f, decoded!!.speedKmh, 0.5f)
        assertEquals(2800, decoded.rpm)
        assertEquals(7500, decoded.maxRpm)
        assertEquals(2, decoded.gear)
        assertEquals("2", decoded.gearDisplay)
        assertTrue(decoded.isConnected)
    }

    @Test
    fun testDecodePCars2Protocol1347Bytes() {
        val bytes = ByteArray(1347)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        // Packet base header: packetNumber (offset 0..3), mPacketType at byte 10 = 0 (TelemetryData)
        buffer.putInt(0, 1001)
        bytes[10] = 0 // Telemetry type 0

        // Brake (offset 29) & Throttle (offset 30)
        bytes[29] = 128.toByte() // ~50% freio
        bytes[30] = 255.toByte() // 100% acelerador

        // Speed (offset 36) = 33.33 m/s = 120 Km/h
        buffer.putFloat(36, 33.333336f)

        // RPM (offset 40) = 6500, MaxRPM (offset 42) = 8000
        buffer.putShort(40, 6500.toShort())
        buffer.putShort(42, 8000.toShort())

        // Gear (offset 45): 0x94 -> High 4 bits = 9 (numGears), Low 4 bits = 4 (current gear)
        bytes[45] = 0x94.toByte()

        val decoded = TelemetryPacketDecoder.decode(bytes)

        assertNotNull(decoded)
        assertEquals(120f, decoded!!.speedKmh, 0.5f)
        assertEquals(6500, decoded.rpm)
        assertEquals(8000, decoded.maxRpm)
        assertEquals(4, decoded.gear)
        assertEquals("4", decoded.gearDisplay)
        assertEquals(1.0f, decoded.throttle, 0.01f)
        assertEquals(0.5f, decoded.brake, 0.05f)
        assertTrue(decoded.isConnected)
    }
}

package com.aslishot.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LightTest {
    @Test fun knownTorchResponse() {
        val size = Size(16, 16)
        val mask = GrayImage(size, ByteArray(size.pixels) { 255.toByte() })
        val slots = List(6) { index -> LightSlot(index % 2 == 1, size, FloatArray(size.pixels) { if (index % 2 == 1) 104f else 80f }, BooleanArray(size.pixels) { true }) }
        val metrics = requireNotNull(Light.measure(slots, mask).metrics)
        assertEquals(0.3, metrics.relativeChange, 1e-9)
        assertEquals(1.0, requireNotNull(metrics.correlation), 1e-9)
        assertEquals(0.0, metrics.noiseCode)
        assertEquals(1.0, metrics.transitionPositiveFraction)
        val constant = slots.map { it.copy(values = FloatArray(size.pixels) { 80f }) }
        assertNull(requireNotNull(Light.measure(constant, mask).metrics).correlation)
        assertEquals("INSUFFICIENT_PIXELS", Light.measure(slots.map { it.copy(valid = BooleanArray(size.pixels)) }, mask).reason)
    }
}

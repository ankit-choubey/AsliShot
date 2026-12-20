package com.aslishot.engine.v5

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.serialization.json.*
import kotlin.test.Test
import kotlin.test.assertEquals

class RawDepthTest {
    @Test
    fun sharedVectors() {
        val cases = Json.parseToJsonElement(File("../fixtures/v5/raw-depth.json").readText()).jsonArray
        val depths = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        for (mm in listOf(600,33000,0,900)) depths.putShort(mm.toShort())
        for (entry in cases) {
            val case = entry.jsonObject
            fun item(key: String) = case.getValue(key).jsonPrimitive
            val target = case.getValue("mask").jsonArray.map { it.jsonPrimitive.int.toByte() }.toByteArray()
            val measured = RawDepth.summarize(
                2,2,depths.array(),byteArrayOf(-1, 200.toByte(), -1,10),target,
                item("frame").long,item("depth").long,item("confidence").long,item("prior").longOrNull,
                100,2,item("coverage").double,
            )
            val expected = DepthSummary(item("reason").content,item("target").int,item("accepted").int,item("median").doubleOrNull)
            assertEquals(expected, measured)
        }
    }
}

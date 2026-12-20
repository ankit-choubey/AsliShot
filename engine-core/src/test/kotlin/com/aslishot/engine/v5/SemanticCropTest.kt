package com.aslishot.engine.v5

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SemanticCropTest {
    @Test
    fun sharedVectors() {
        val cases = Json.parseToJsonElement(File("../fixtures/v5/semantic-crop.json").readText()).jsonArray
        for (entry in cases) {
            val case = entry.jsonObject
            fun values(key: String) = case.getValue(key).jsonArray.map { it.jsonPrimitive.int }
            val (aw, ah) = values("analysis")
            val (ow, oh) = values("original")
            val (l, t, r, b) = values("box")
            val target = InspectionTarget(TargetKind.EXPECTED_COMPONENT, PixelBox(l, t, r, b))
            fun actual() = SemanticCrop.originalBox(target, aw, ah, ow, oh, case.getValue("rotation").jsonPrimitive.int)
            if (case.getValue("expected") == kotlinx.serialization.json.JsonNull) {
                assertFailsWith<IllegalArgumentException> { actual() }
            } else {
                val (el, et, er, eb) = values("expected")
                assertEquals(PixelBox(el, et, er, eb), actual())
            }
        }
    }
}

package com.aslishot.engine.v5

import java.io.File
import kotlinx.serialization.json.*
import kotlin.test.Test
import kotlin.test.assertEquals

class RecoveryTest {
    @Test
    fun sharedVectors() {
        val cases = Json.parseToJsonElement(File("../fixtures/v5/recovery.json").readText()).jsonArray
        for (entry in cases) {
            val case = entry.jsonObject
            fun value(key: String) = case.getValue(key).jsonPrimitive
            fun actions(key: String) = case.getValue(key).jsonArray.map { NextAction.valueOf(it.jsonPrimitive.content) }.toSet()
            val context = RecoveryContext(
                ClaimCategory.valueOf(value("category").content), EvidenceGap.valueOf(value("gap").content),
                value("integrity_invalid").boolean, value("product_mismatch").boolean,
                value("capture_consented").boolean, value("safe_to_capture").boolean,
                value("remaining_attempts").int, value("remaining_millis").long,
                actions("available_actions"), actions("completed_actions"),
            )
            assertEquals(NextAction.valueOf(value("expected").content), Recovery.next(context))
        }
    }
}

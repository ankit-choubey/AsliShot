package com.aslishot.engine.opencv

import com.aslishot.engine.*
import java.io.File
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import nu.pattern.OpenCV
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionParityTest {
    @Test fun sharedSyntheticExport() {
        OpenCV.loadLocally()
        val session=Wire.json.decodeFromString<CaptureSession>(File("../../fixtures/synthetic-light-session.json").readText())
        val config=Wire.json.decodeFromString<Thresholds>(File("../../config/thresholds.v4.dev.json").readText())
        val size=session.frameSize
        val base=ByteArray(size.pixels){ i->val x=i%size.width;val y=i/size.width;(65+(x*73+y*151+(x*y*13)%256)%35).toByte() }
        val masks=mapOf("obj.png" to GrayImage(size,ByteArray(size.pixels){255.toByte()}),"claim.png" to GrayImage(size,ByteArray(size.pixels){if(it%192<96)255.toByte()else 0}),"ref.png" to GrayImage(size,ByteArray(size.pixels){if(it%192>=96)255.toByte()else 0}))
        var mainPixels=base
        val source=object:FrameSource {
            override fun readGray(relativePath:String):GrayImage {
                val frame=session.frames.first { it.path==relativePath }
                return GrayImage(size,ByteArray(size.pixels){(base[it].toInt()+if(frame.actualTorch==true)24 else 0).toByte()})
            }
            override fun readMask(relativePath:String)=masks.getValue(relativePath)
            override fun readMainGray(relativePath:String)=MainImage(GrayImage(size,mainPixels),size.width,size.height)
        }
        val result=Engine(OpenCvBackend()).analyze(session,source,config)
        assertEquals(Outcome.INCONCLUSIVE,result.outcome)
        assertEquals(State.SUPPORTED,result.observations.first { it.id=="light-claim" }.state)
        assertTrue(result.observations.none { it.id=="engine-invalid" })
        val output=File("build/fixture-analysis.json")
        output.parentFile.mkdirs(); output.writeText(Wire.json.encodeToString(result))
        val separate=session.copy(mainPhoto=session.mainPhoto!!.copy(timestampNs="1010000000"),transforms=mapOf("main_to_analysis" to listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)))
        val linked=Engine(OpenCvBackend()).analyze(separate,source,config).observations.first { it.id=="anchor" }
        assertEquals(State.SUPPORTED,linked.state)
        assertEquals("IMAGE_VERIFIED",linked.metrics["original_link_method"]?.content)
        mainPixels=ByteArray(size.pixels){80}
        val unlinked=Engine(OpenCvBackend()).analyze(separate,source,config).observations.first { it.id=="anchor" }
        assertEquals(State.INCONCLUSIVE,unlinked.state)
        assertTrue("ORIGINAL_LINK_UNPROVEN" in unlinked.reasonCodes)
    }
}

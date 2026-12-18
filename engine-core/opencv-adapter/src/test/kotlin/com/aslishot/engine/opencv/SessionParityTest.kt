package com.aslishot.engine.opencv

import com.aslishot.engine.*
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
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

    @Test fun motionReplayWithKnownDisparity() {
        val root = System.getenv("ASLISHOT_MOTION_FIXTURES")?.let(::File) ?: return
        OpenCV.loadLocally()
        val config = Wire.json.decodeFromString<Thresholds>(File("../../config/thresholds.v4.dev.json").readText())
        for ((scenario, expectedDelta) in listOf("planar" to 0.0, "recessed" to 6.0)) {
            val directory = File(root, scenario)
            val session = Wire.json.decodeFromString<CaptureSession>(File(directory, "session.json").readText())
            fun readImage(path: String): GrayImage {
                val raster = ImageIO.read(File(directory, path)).raster
                val size = session.frameSize
                require(raster.width == size.width && raster.height == size.height)
                return GrayImage(size, ByteArray(size.pixels) {
                    raster.getSample(it % size.width, it / size.width, 0).toByte()
                })
            }
            val source = object : FrameSource {
                override fun readGray(relativePath: String) = readImage(relativePath)
                override fun readMask(relativePath: String) = readImage(relativePath)
                override fun readSensors(relativePath: String): List<SensorSample> =
                    File(directory, relativePath).readLines().drop(1).map { line ->
                        val (timestamp, x, y, z, accuracy) = line.split(",")
                        SensorSample(timestamp.toLong(), x.toDouble(), y.toDouble(), z.toDouble(),
                            accuracy.toInt(), line.substringAfterLast(","))
                    }
            }
            val result = Engine(OpenCvBackend()).analyze(session, source, config)
            val observations = result.observations.associateBy { it.id }
            for (id in listOf("anchor", "light-claim", "motion", "geometry-local")) {
                assertEquals(State.SUPPORTED, observations.getValue(id).state, "$scenario $id")
            }
            val delta = observations.getValue("geometry-local").metrics.getValue("median_residual_delta_px")!!.content.toDouble()
            assertTrue(abs(delta - expectedDelta) <= 1.0, "$scenario residual delta $delta")
            assertEquals(State.INCONCLUSIVE, observations.getValue("motion-timing").state)
            assertEquals(Outcome.INCONCLUSIVE, result.outcome)
        }
    }


    @Test fun unstableReferenceExtrapolationAbstains() {
        OpenCV.loadLocally()
        val reference = (20..64 step 8).flatMap { x -> (20..64 step 8).map { y -> Point(x.toDouble(), y.toDouble()) } }
        val moved = reference.mapIndexed { i,p ->
            Point(p.x + 20 + .3*kotlin.math.sin(i*.7), p.y + .3*kotlin.math.cos(i*1.3))
        }
        val claim = reference.map { Point(it.x+150, it.y+150) }
        val (fit, validation) = Geometry.splitReference(Correspondences(reference,moved))
        val result = Geometry.compareLocal(OpenCvBackend(), fit, validation,
            Correspondences(claim, claim.map { Point(it.x+20,it.y) }))
        assertEquals("REFERENCE_PROJECTION_UNSTABLE",result.reason)
        assertEquals(null,result.deltaPx)
    }


    @Test fun nearbyAffineFallbackPreservesPlaneAndRelief() {
        OpenCV.loadLocally()
        val reference = (20..64 step 8).flatMap { x -> (20..64 step 8).map { y -> Point(x.toDouble(),y.toDouble()) } }
        val moved = reference.mapIndexed { i,p ->
            Point(p.x+20+.5*kotlin.math.sin(i*.7),p.y+.5*kotlin.math.cos(i*1.3))
        }
        val claim = reference.map { Point(it.x+75,it.y) }
        val (fit, validation) = Geometry.splitReference(Correspondences(reference,moved))
        for (relief in listOf(0.0,5.0)) {
            val result = Geometry.compareLocal(OpenCvBackend(),fit,validation,
                Correspondences(claim,claim.map { Point(it.x+20,it.y+relief) }))
            assertEquals("LOCAL_AFFINE",result.projectionModel)
            assertTrue(abs(result.deltaPx!!-relief) < 1.0)
        }
    }


    @Test fun minimumReferencePointCountRetainsEightHeldoutPoints() {
        OpenCV.loadLocally()
        val all = (20..99 step 15).flatMap { x -> (20..79 step 15).map { y -> Point(x.toDouble(),y.toDouble()) } }
        for (count in 20..23) {
            val reference = all.take(count)
            val (fit, validation) = Geometry.splitReference(Correspondences(reference,reference.map { Point(it.x+20,it.y) }))
            assertEquals(8,validation.source.size)
            assertTrue(fit.source.size >= 12 && fit.source.toSet().intersect(validation.source.toSet()).isEmpty())
            val claim = reference.take(16).map { Point(it.x+75,it.y) }
            val result = Geometry.compareLocal(OpenCvBackend(),fit,validation,
                Correspondences(claim,claim.map { Point(it.x+20,it.y+4) }))
            assertEquals(4.0,result.deltaPx!!,.001)
        }
    }

}

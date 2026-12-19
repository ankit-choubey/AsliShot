package com.aslishot.app

import com.aslishot.app.capture.CaptureRecording
import com.aslishot.app.capture.DeviceInfo
import com.aslishot.app.capture.FrameMeta
import com.aslishot.app.capture.FrameTag
import com.aslishot.app.capture.MotionDirection
import com.aslishot.app.capture.RecordedFrame
import com.aslishot.app.capture.RegionMasks
import com.aslishot.app.capture.SessionAssembler
import com.aslishot.app.capture.TorchCommand
import com.aslishot.app.evidence.EvidencePackager
import com.aslishot.app.evidence.EvidenceSigner
import com.aslishot.app.evidence.EvidenceVerifier
import com.aslishot.app.lab.LabExporter
import com.aslishot.engine.Engine
import com.aslishot.engine.EvidenceDigests
import com.aslishot.engine.GrayImage
import com.aslishot.engine.Outcome
import com.aslishot.engine.SensorSample
import com.aslishot.engine.Size
import com.aslishot.engine.Thresholds
import com.aslishot.engine.Wire
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Synthetic fixture: checks wiring and formats only. It is not a camera, physics or accuracy test. */
class SessionEvidenceTest {
    private val root = File(System.getProperty("user.dir")).let { if (File(it, "../../config").exists()) File(it, "../..") else File(it, "../../..") }
    private val configBytes = File(root, "config/thresholds.v4.dev.json").readBytes()
    private val modelManifestBytes = File(root, "models/manifest.json").readBytes()
    private val config = Wire.json.decodeFromString<Thresholds>(configBytes.toString(Charsets.UTF_8))

    private class SoftwareSigner : EvidenceSigner {
        private val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        override val publicKeyDer: ByteArray = pair.public.encoded
        override val securityLevel = "SOFTWARE"
        override fun sign(data: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(data); sign() }
    }

    private val jpeg = javaClass.getResourceAsStream("/anchor-64x48.jpg")!!.readBytes()
    private val w = 64
    private val h = 48

    private fun recording(): CaptureRecording {
        val frames = mutableListOf<RecordedFrame>()
        var t = 1_000_000_000L
        fun add(tag: FrameTag, value: Int) {
            frames += RecordedFrame(t, t + 5_000_000, tag, ByteArray(w * h) { i -> (value + (i % w) * 2 + (i / w)).coerceAtMost(240).toByte() }, null)
            t += 66_000_000
        }
        add(FrameTag.MAIN, 60)
        val pattern = listOf(false, true, false, true, true, false)
        val torch = mutableListOf<TorchCommand>()
        pattern.forEachIndexed { slot, on ->
            torch += TorchCommand(slot, on, t, t + 30_000_000, on, "OBSERVED")
            repeat(4) { add(FrameTag.torch(slot, on), if (on) 84 else 60) }
        }
        val prompt = t
        repeat(6) { add(FrameTag.MOTION, 60) }
        val gyro = (0 until 20).map { SensorSample(1_000_000_000L + it * 10_000_000L, 0.0, 0.0, 0.0, 3, "GYROSCOPE") }
        val metas = frames.associate { f ->
            f.timestampNs to FrameMeta(10_000_000L, 100, 3, 3, 2.0f, if (f.tag.phase == "POSE1_ON") 3 else 2)
        }
        return CaptureRecording(
            device = DeviceInfo("Test Device", "Android 14 (API 34)", "0", "FULL", "REALTIME", true, true, true, true, false),
            width = w, height = h, frames = frames, torch = torch,
            motion = MotionDirection.LEFT, motionPromptNs = prompt,
            gyro = gyro, accel = emptyList(), metaFor = metas::get, errors = emptyList(), torchSkipped = false,
        )
    }

    private fun box(l: Int, t: Int, r: Int, b: Int) = GrayImage(Size(w, h), ByteArray(w * h) { i ->
        if (i % w in l until r && i / w in t until b) 255.toByte() else 0
    })

    private fun regions() = RegionMasks(box(4, 4, 60, 44), box(8, 8, 28, 40), box(36, 8, 56, 40), "MANUAL_ROI")

    @Test fun sessionIsValidAndEngineStaysInconclusive() {
        val assembled = SessionAssembler.assemble(recording(), regions(), "claim-test-1", 0, config.configVersion, EvidenceDigests.sha256(modelManifestBytes), jpeg)
        Wire.validateSession(assembled.session)
        val result = Engine(null).analyze(assembled.session, assembled.frameSource, config)
        assertEquals(Outcome.INCONCLUSIVE, result.outcome)
        assertTrue(result.observations.any { "CV_BACKEND_UNAVAILABLE" in it.reasonCodes })
        val slots = assembled.session.frames.filter { it.pose == 1 }
        assertTrue("settled slot frames exist", slots.any { it.settled })
        assertTrue("every torch event has a stable frame", assembled.session.torchEvents.all { it.firstStableFrameId != null })
    }

    @Test fun signedPackageVerifiesAndDetectsTampering() {
        val signer = SoftwareSigner()
        val assembled = SessionAssembler.assemble(recording(), regions(), "claim-test-2", 0, config.configVersion, EvidenceDigests.sha256(modelManifestBytes), jpeg)
        val result = Engine(null).analyze(assembled.session, assembled.frameSource, config)
        val pkg = EvidencePackager.build(
            claimId = "claim-test-2", receiptId = "receipt-test-2",
            attempts = listOf(assembled.session to result), mainJpeg = assembled.mainJpeg,
            extraFiles = mapOf("regions/claim.png" to assembled.maskPng("regions/claim.png")),
            configBytes = configBytes, modelManifestBytes = modelManifestBytes, signer = signer, localTimestamp = "2026-12-19T10:00:00+05:30",
        )
        assertEquals(IntegrityOk, EvidenceVerifier.verify(pkg.zipBytes, signer.publicKeyDer).reason)
        assertFalse(EvidenceVerifier.verify(pkg.zipBytes, SoftwareSigner().publicKeyDer).valid)

        // Change one byte of main.jpg and re-zip: must be caught.
        val entries = EvidenceVerifier.readEntries(pkg.zipBytes).toMutableMap()
        entries["main.jpg"] = entries.getValue("main.jpg").clone().also { it[0] = (it[0] + 1).toByte() }
        val tampered = ByteArrayOutputStream().also { bytes -> ZipOutputStream(bytes).use { z -> entries.forEach { (k, v) -> z.putNextEntry(ZipEntry(k)); z.write(v); z.closeEntry() } } }.toByteArray()
        assertEquals("PAYLOAD_MISMATCH", EvidenceVerifier.verify(tampered, signer.publicKeyDer).reason)

        // Save artefacts so the independent Python verifier can be run on them (see android/README.md).
        val out = File(System.getProperty("user.dir"), "build/test-artifacts").apply { mkdirs() }
        File(out, "evidence.zip").writeBytes(pkg.zipBytes)
        File(out, "public.pem").writeText(signer.publicKeyPem)
        File(out, "tampered.zip").writeBytes(tampered)
    }

    @Test fun labExportWritesLoadableFolder() {
        val assembled = SessionAssembler.assemble(recording(), regions(), "claim-test-3", 0, config.configVersion, null, jpeg)
        val result = Engine(null).analyze(assembled.session, assembled.frameSource, config)
        val out = File(System.getProperty("user.dir"), "build/test-artifacts/exports").apply { deleteRecursively(); mkdirs() }
        val folder = LabExporter.export(out, assembled, result, EvidenceDigests.sha256(configBytes))
        for (path in Wire.sessionPaths(assembled.session)) assertTrue(path, File(folder, path).isFile)
        assertTrue(File(folder, "native-run.json").isFile)
        val csv = File(folder, "sensors/gyro.csv").readLines()
        assertEquals("timestamp_ns,x,y,z,accuracy,source", csv.first())
        ZipInputStream(ByteArrayInputStream(LabExporter.zip(folder, File(out, "export.zip")).readBytes())).use { assertTrue(it.nextEntry != null) }
    }

    private companion object { const val IntegrityOk = "VALID_UNDER_SUPPLIED_KEY" }
}

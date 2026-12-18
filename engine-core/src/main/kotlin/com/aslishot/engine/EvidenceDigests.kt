package com.aslishot.engine

import java.io.InputStream
import java.security.MessageDigest

/** Hash exact bytes. No filesystem or Android dependency; the caller provides a bounded stream. */
object EvidenceDigests {
    private const val MAX_ENTRY_BYTES=32L*1024*1024
    private fun hex(bytes:ByteArray)=bytes.joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
    fun sha256(bytes:ByteArray):String=hex(digest(bytes))

    private fun hash(open:InputStream,cap:Long):Pair<Long,ByteArray> = open.use { stream ->
        val md=MessageDigest.getInstance("SHA-256")
        val buffer=ByteArray(64*1024)
        var count=0L
        while(true) {
            val n=stream.read(buffer)
            if(n<0)break
            if(n==0)continue
            count+=n
            require(count<=cap) { "input exceeds byte limit" }
            md.update(buffer,0,n)
        }
        count to md.digest()
    }

    /** Suitable for build/provisioned asset verification on device; no network. */
    fun verifyAsset(open:InputStream,expectedBytes:Long,expectedSha256:String):Boolean {
        if(expectedBytes !in 1..64L*1024*1024 || !Wire.isSha256(expectedSha256)) {
            open.close();return false
        }
        return try { val (size,sha)=hash(open,expectedBytes); size==expectedBytes && hex(sha)==expectedSha256 }
        catch (_:Exception) { false }
    }

    // UTF-8 unsigned byte order equals Python's Unicode code-point ordering for valid paths.
    private fun sortedPaths(paths:List<String>):List<String> = paths.sortedWith { a,b ->
        val left=a.toByteArray(Charsets.UTF_8);val right=b.toByteArray(Charsets.UTF_8)
        var order=0
        for(i in 0 until minOf(left.size,right.size)) {
            order=(left[i].toInt() and 255)-(right[i].toInt() and 255)
            if(order!=0)break
        }
        if(order==0)left.size-right.size else order
    }

    /** Reproduces Python load_session's digest of exact exported bytes, including session.json. */
    fun sessionSha256(session:CaptureSession,open:(String)->InputStream):String {
        Wire.validateSession(session)
        val md=MessageDigest.getInstance("SHA-256")
        for(path in sortedPaths(Wire.sessionPaths(session))) {
            val (_,sha)=hash(open(path),if(path=="session.json")2L*1024*1024 else MAX_ENTRY_BYTES)
            md.update(path.toByteArray(Charsets.UTF_8));md.update(0.toByte());md.update(sha)
        }
        return hex(md.digest())
    }

    fun manifestFiles(paths:List<String>,open:(String)->InputStream):List<ManifestFile> {
        require(paths.distinct().size==paths.size && paths.none { it in setOf("manifest.json","manifest.sig") })
        require(paths.size<=198)
        paths.forEach(Wire::safePath)
        return sortedPaths(paths).map { path->val (size,sha)=hash(open(path),MAX_ENTRY_BYTES);ManifestFile(path,size,hex(sha)) }
    }
}

/** Combines one or two independent attempts without ambiguous observation or dependency IDs. */
object ReceiptBuilder {
    fun build(receiptId:String, sessions:List<CaptureSession>, results:List<AnalysisResult>,
        configSha256:String, signerKeyId:String?):Receipt {
        require(Wire.isId(receiptId) && Wire.isSha256(configSha256) && (signerKeyId==null || Wire.isSha256(signerKeyId)))
        require(sessions.size in 1..2 && sessions.size==results.size)
        sessions.forEach(Wire::validateSession)
        require(sessions.zipWithNext().all { (a,b)-> a.claimId==b.claimId && a.attempt+1==b.attempt && a.configVersion==b.configVersion && a.modelManifestSha256==b.modelManifestSha256 })
        require(sessions.map { it.sessionId }.distinct().size==sessions.size)
        val observations=mutableListOf<Observation>()
        for((session,result) in sessions.zip(results)) {
            require(result.sessionId==session.sessionId && result.configVersion==session.configVersion && result.source==session.source)
            require(result.outcome==Outcome.INCONCLUSIVE && result.observations.isNotEmpty())
            require(result.reasonCodes.isNotEmpty() && result.reasonCodes.all(Wire::isId) && result.reasonCodes.distinct().size==result.reasonCodes.size)
            val ids=result.observations.map { it.id }.toSet()
            require(ids.size==result.observations.size)
            val frameIds=session.frames.map { it.id }.toSet()
            val byId=result.observations.associateBy { it.id }
            val resolved=mutableSetOf<String>()
            while(resolved.size<ids.size) {
                val ready=result.observations.filter { it.id !in resolved && it.dependsOn.all { dep->dep in resolved } }
                require(ready.isNotEmpty())
                for(obs in ready) {
                    require(obs.sessionId==session.sessionId && obs.configVersion==session.configVersion && obs.captureIds.all { it in frameIds })
                    require(obs.reasonCodes.isNotEmpty() && obs.reasonCodes.all(Wire::isId))
                    require(obs.state!=State.SUPPORTED || obs.dependsOn.all { byId[it]?.state==State.SUPPORTED })
                    val id="${session.sessionId}.${obs.id}"
                    require(Wire.isId(id))
                    observations.add(obs.copy(id=id,dependsOn=obs.dependsOn.map { "${session.sessionId}.$it" }))
                    resolved.add(obs.id)
                }
            }
        }
        val last=sessions.last()
        return Receipt(receiptId=receiptId,sessionIds=sessions.map { it.sessionId },claimId=last.claimId,outcome=Outcome.INCONCLUSIVE,
            observations=observations,limitations=listOf("Descriptive evidence; no assertion of damage cause or presentation identity."),configVersion=last.configVersion,
            configSha256=configSha256,policyVersion="policy-v1",modelManifestSha256=last.modelManifestSha256,signerKeyId=signerKeyId,
            sourceMix=sessions.map { it.source }.distinct(),reasonCodes=results.last().reasonCodes)
    }
}

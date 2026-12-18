package com.aslishot.engine

import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonPrimitive

/** Bytes are contiguous, upright, 8-bit Y or binary mask 0/255. */
data class GrayImage(val size: Size, val pixels: ByteArray) {
    init { require(pixels.size == size.pixels) }
    operator fun get(index: Int): Int = pixels[index].toInt() and 255
}

interface FrameSource {
    fun readGray(relativePath: String): GrayImage
    fun readMask(relativePath: String): GrayImage
    fun readSensors(relativePath: String): List<SensorSample> = emptyList()
    fun readMainGray(relativePath: String): MainImage? = null
}

data class Point(val x: Double, val y: Double)
data class Track(val start: Point, val end: Point, val valid: Boolean, val forwardBackwardError: Double)
data class Homography(val matrix: DoubleArray, val inliers: BooleanArray)
data class RegisteredFrame(val image: GrayImage, val validMask: GrayImage)

/** Device adapter implements CV primitives; all evidence decisions live in this module. */
interface CvPrimitives {
    fun corners(image: GrayImage, mask: GrayImage, maximum: Int): List<Point>
    fun track(from: GrayImage, to: GrayImage, points: List<Point>, maxBackwardError: Double): List<Track>
    fun homography(from: List<Point>, to: List<Point>, thresholdPx: Double): Homography?
    fun warpToAnchor(image: GrayImage, anchorToImage: DoubleArray, target: Size): RegisteredFrame?
}

@Serializable
data class AnalysisResult(val observations: List<Observation>, val outcome: Outcome, @SerialName("reason_codes") val reasonCodes: List<String>, val source: Source, @SerialName("session_id") val sessionId: String, @SerialName("config_version") val configVersion: String)

private data class StableSlots(val slots: List<LightSlot>, val captures: List<String>, val reason: String?)

class Engine(private val cv: CvPrimitives? = null) {
    fun analyze(session: CaptureSession, frames: FrameSource, config: Thresholds): AnalysisResult {
        val observations=mutableListOf<Observation>()
        fun add(id: String, kind: String, scope: Scope, proposition: String, metrics: Map<String,JsonPrimitive?> = emptyMap(), reasons: List<String> = emptyList(), deps: List<String> = emptyList(), captures: List<String> = emptyList()): Boolean {
            val supported=reasons.isEmpty() && deps.all { dep -> observations.any { it.id==dep && it.state==State.SUPPORTED } }
            val units=metrics.keys.associateWith { key -> when {
                key.endsWith("_px") -> "pixel"
                key.endsWith("_deg") -> "degree"
                key.endsWith("_ms") -> "millisecond"
                key.endsWith("_code") -> "Y_code"
                key=="laplacian_variance" -> "Y_code_squared"
                key in setOf("pixels","valid_pixels","n","reference_n","claim_n","transition_count") -> "count"
                key in setOf("original_link_method","response_band","plane_band","timing_band","reference_projection_model") -> "category"
                listOf("fraction","coverage","relative","normalized","retention").any { it in key } -> "fraction"
                else -> "unitless"
            } }
            observations.add(Observation(id,kind,proposition,scope,session.sessionId,captures.distinct(),if(supported)State.SUPPORTED else State.INCONCLUSIVE,metrics,units,
                reasons.ifEmpty { listOf(if(supported) "MEASUREMENT_COLLECTED" else "DEPENDENCY_UNSUPPORTED") }.distinct(),deps,config.configVersion,"${kind.lowercase()}-v${if (kind == "GEOMETRY_COMPARISON") 3 else 1}",listOf("Descriptive evidence; no assertion of damage cause or presentation identity.")))
            return supported
        }
        fun finish(): AnalysisResult {
            val (outcome,reasons)=Policy.decide(session.source,config,observations)
            return AnalysisResult(observations.toList(),outcome,reasons,session.source,session.sessionId,config.configVersion)
        }
        try { Wire.validateSession(session) } catch (_:IllegalArgumentException) {
            add("engine-invalid","SESSION",Scope.SESSION,"valid input and available engine",reasons=listOf("SESSION_OR_CV_UNAVAILABLE"));return finish()
        }
        if(session.configVersion!=config.configVersion) {
            add("session","SESSION",Scope.SESSION,"session configuration matches",reasons=listOf("CONFIG_MISMATCH")); return finish()
        }
        val regions=session.regionSet
        if(regions==null || !regions.userConfirmed) {
            add("anchor","DAMAGE_ANCHOR",Scope.CLAIM,"disputed-region continuity",reasons=listOf("REGIONS_UNCONFIRMED")); return finish()
        }
        if(cv==null) {
            add("anchor","DAMAGE_ANCHOR",Scope.CLAIM,"disputed-region continuity",reasons=listOf("CV_BACKEND_UNAVAILABLE")); return finish()
        }
        try {
            val anchorIndex=session.frames.indexOfFirst { it.id==regions.anchorFrameId }
            require(anchorIndex>=0)
            val records=session.frames.drop(anchorIndex)
            if (session.frameSize.pixels.toLong()>config.analysisWidth.toLong()*config.analysisHeight || records.size.toLong()*session.frameSize.pixels>128L*1024*1024) {
                add("session","SESSION",Scope.SESSION,"bounded frame memory",reasons=listOf("FRAME_BUDGET_EXCEEDED")); return finish()
            }
            val images=records.associate { f -> f.id to frames.readGray(Wire.safePath(f.path)).also { require(it.size==session.frameSize) } }
            val anchor=images.getValue(regions.anchorFrameId)
            val maskPaths=linkedMapOf(Scope.OBJECT to regions.objectMask,Scope.CLAIM to regions.claimMask)
            regions.referenceMask?.let { maskPaths[Scope.REFERENCE]=it }; regions.backgroundMask?.let { maskPaths[Scope.BACKGROUND]=it }
            val masks=maskPaths.mapValues { (_,path)-> frames.readMask(Wire.safePath(path)).also { require(it.size==session.frameSize && it.pixels.all { b -> b.toInt()==0 || b.toInt()==-1 }) } }
            validateMasks(masks)
            val quality=mutableMapOf<Scope,Boolean>()
            for((scope,mask) in masks) {
                val m=Quality.measure(anchor,mask)
                quality[scope]=add("quality-${scope.name.lowercase()}","QUALITY",scope,"region quality prerequisites",mapOf("pixels" to JsonPrimitive(m.pixels),"glare_fraction" to JsonPrimitive(m.glareFraction),"dark_fraction" to JsonPrimitive(m.darkFraction),"valid_fraction" to JsonPrimitive(m.validFraction),"laplacian_variance" to m.laplacianVariance?.let(::JsonPrimitive)),m.reasons(config),captures=listOf(regions.anchorFrameId))
            }
            val points=masks.filterKeys { it!=Scope.BACKGROUND }.mapValues { (_,mask)-> cv.corners(anchor,mask,400) }
            val promptTime=if(session.device.timestampSource=="REALTIME") session.motionRequest?.let { Wire.timestamp(it.promptElapsedNs) } else null
            val motionIndices=records.indices.filter { records[it].phase=="MOTION" && promptTime!=null && Wire.timestamp(records[it].timestampNs)>=promptTime }
            val motionWindow=motionIndices.size>=2 && motionIndices==(motionIndices.first()..motionIndices.last()).toList()
            val motionStart=if(motionWindow)motionIndices.first() else 0
            val last=if(motionWindow)motionIndices.last() else records.lastIndex
            val sequence=records.take(last+1)
            val sequenceImages=sequence.map { images.getValue(it.id) }
            val tracks=points.mapValues { (_,p)-> Tracking.chain(cv,sequenceImages,p,config.lkFbMaxPx,motionStart) }
            val ids=sequence.map { it.id }
            val retention=tracks.getValue(Scope.CLAIM).retention
            val claimPoints=points.getValue(Scope.CLAIM)
            val finalClaimPoints=tracks.getValue(Scope.CLAIM).matches.target
            val imageLink=OriginalLink.verify(session,frames,cv,anchor,points,config)
            val anchorReason=Anchor.reason(session,ids,retention,config.trackRetentionMin,imageLink) ?: when {
                claimPoints.size<config.minClaimCorners || finalClaimPoints.size<config.minClaimCorners || !Tracking.spread(claimPoints) || !Tracking.spread(finalClaimPoints) -> "ANCHOR_INSUFFICIENT_POINTS"
                quality[Scope.CLAIM]!=true -> "QUALITY_INVALID"
                else -> null
            }
            val anchorMetrics=mutableMapOf("track_retention" to JsonPrimitive(retention.minOrNull()?:0.0))
            if(imageLink)anchorMetrics["original_link_method"]=JsonPrimitive("IMAGE_VERIFIED")
            val anchored=add("anchor","DAMAGE_ANCHOR",Scope.CLAIM,"continuous disputed region linked to original",anchorMetrics,listOfNotNull(anchorReason),listOf("quality-claim"),ids)
            val stable=stableSlots(cv,session,config,records,images,anchor,points.getValue(Scope.OBJECT))
            val lights=mutableMapOf<Scope,LightMetrics?>()
            for((scope,mask) in masks) {
                val result=if(stable.reason==null) Light.measure(stable.slots,mask) else LightMeasurement(null,stable.reason)
                val m=result.metrics
                val reasons=mutableListOf<String>()
                result.reason?.let { reasons.add(it) }
                if(m!=null) {
                    if(m.coverage<config.minValidFraction) reasons.add("LOW_VALID_COVERAGE")
                    if(m.validPixels<config.minRoiPixels) reasons.add("ROI_TOO_SMALL")
                }
                if(quality[scope]!=true) reasons.add("QUALITY_INVALID")
                if(scope==Scope.CLAIM && !anchored) reasons.add("ANCHOR_UNPROVEN")
                val deps=listOf("quality-${scope.name.lowercase()}")+if(scope==Scope.CLAIM)listOf("anchor")else emptyList()
                val lightMetrics=m?.toMetrics()?.toMutableMap()?:mutableMapOf()
                if(m!=null)lightMetrics["response_band"]=JsonPrimitive(if(reasons.isNotEmpty())"UNAVAILABLE"else if(m.correlation!=null && m.correlation>=config.torchCorrMin && m.relativeChange>=config.torchRelChangeMin && m.snrProxy>=config.torchMinSnr)"RESPONDS_DEV"else "WEAK_OR_AMBIGUOUS_DEV")
                val ok=add("light-${scope.name.lowercase()}","LIGHT_RESPONSE",scope,"registered controlled illumination measurement",lightMetrics,reasons,deps,stable.captures)
                lights[scope]=if(ok)m else null
            }
            val cl=lights[Scope.CLAIM]; val ref=lights[Scope.REFERENCE]
            val referenceValid=regions.referenceComparability=="REVIEWED" && cl!=null && ref!=null
            val comparison=if(referenceValid && cl!=null && ref!=null) mapOf("relative_response_delta" to JsonPrimitive(cl.pixelRelativeMedian-ref.pixelRelativeMedian),"claim_coverage" to JsonPrimitive(cl.coverage),"reference_coverage" to JsonPrimitive(ref.coverage)) else emptyMap()
            add("light-local","LIGHT_COMPARISON",Scope.CLAIM,"claim response relative to comparable reference",comparison,if(referenceValid)emptyList()else listOf("NO_VALID_COMPARABLE_REFERENCE"),if(Scope.REFERENCE in masks)listOf("light-claim","light-reference")else emptyList(),stable.captures)
            val rotation=if(motionWindow && session.device.timestampSource=="REALTIME" && session.gyroPath!=null) {
                Motion.rotationDegrees(frames.readSensors(Wire.safePath(session.gyroPath)),Wire.timestamp(records[motionStart].timestampNs),Wire.timestamp(records[last].timestampNs))
            } else null
            val obj=tracks.getValue(Scope.OBJECT).matches
            val dir=Motion.direction(obj,session.motionRequest?.direction,rotation,config.minFlowPx,config.maxRotationDeg)
            val validMotion=motionWindow && dir.state=="MATCHES" && anchored && quality[Scope.OBJECT]==true
            val dirMetrics=buildMap { dir.medianDx?.let { put("median_dx_px",JsonPrimitive(it)) }; dir.medianDy?.let { put("median_dy_px",JsonPrimitive(it)) }; dir.rotationDeg?.let { put("rotation_deg",JsonPrimitive(it)) } }
            add("motion","MOTION",Scope.SESSION,"requested lateral image movement with limited measured rotation",dirMetrics,if(validMotion)emptyList()else listOf(dir.reason?:if(dir.state=="MISMATCH")"MOTION_MISMATCH"else "MOTION_UNPROVEN"),listOf("anchor","quality-object"),ids)
            var timing=TimingResult(null,null,"INSUFFICIENT_TIMING_SAMPLES")
            if(motionWindow) {
                val start=motionStart
                val times=sequence.drop(start).map { Wire.timestamp(it.timestampNs) }
                val flows=tracks.getValue(Scope.OBJECT).flowEnergy.drop(start)
                if(times.size==flows.size+1 && flows.all { it!=null }) {
                    val velocity=DoubleArray(flows.size) { i->flows[i]!!/((times[i+1]-times[i])/1e9) }
                    val acceleration=session.accelPath?.let { frames.readSensors(Wire.safePath(it)) } ?: emptyList()
                    timing=Motion.timing(times,velocity,acceleration,session.device.timestampSource)
                }
            }
            val timingReason=timing.reason ?: if(!validMotion)"MOTION_UNPROVEN"else null
            val timingMetrics=buildMap {
                timing.correlation?.let{put("energy_correlation",JsonPrimitive(it))};timing.onsetDifferenceMs?.let{put("onset_difference_ms",JsonPrimitive(it))}
                val corr=timing.correlation; val onset=timing.onsetDifferenceMs
                if(corr!=null && onset!=null)put("timing_band",JsonPrimitive(if(corr>=config.motionEnergyCorrMin && onset<=config.motionOnsetToleranceMs)"MATCHES_DEV"else "WEAK_OR_MISMATCH_DEV"))
            }
            add("motion-timing","MOTION_TIMING",Scope.SESSION,"sensor and vision motion energy timing measurement",timingMetrics,listOfNotNull(timingReason),listOf("motion"),ids)
            val h=if(validMotion && obj.source.size>=config.minObjectCorners && Tracking.spread(obj.source))cv.homography(obj.source,obj.target,config.ransacThresholdPx)else null
            val g=if(h!=null)Geometry.summary(obj,h.matrix,config.ransacThresholdPx)else null
            val geomMetrics: MutableMap<String,JsonPrimitive?> = g?.toMetrics()?.toMutableMap()?:mutableMapOf()
            if(g!=null && h!=null && h.inliers.isNotEmpty()) {
                val fraction=h.inliers.count { it }.toDouble()/h.inliers.size
                geomMetrics["ransac_inlier_fraction"]=JsonPrimitive(fraction)
                geomMetrics["plane_band"]=JsonPrimitive(when {
                    g.medianResidualPx<=config.geometryPlanarResidualPx && fraction>=config.geometryPlanarInlierMin -> "PLANAR_COMPATIBLE_DEV"
                    g.medianResidualPx>=config.geometryNonplanarResidualPx && fraction<=config.geometryNonplanarInlierMax -> "NONPLANAR_COMPATIBLE_DEV"
                    else -> "AMBIGUOUS_DEV"
                })
            }
            add("geometry-object","GEOMETRY",Scope.OBJECT,"object-wide plane compatibility measurement",geomMetrics,if(g!=null)emptyList()else listOf("INADEQUATE_GEOMETRY"),listOf("motion"),ids)
            val referenceTracks=tracks[Scope.REFERENCE]?.matches; val claimTracks=tracks.getValue(Scope.CLAIM).matches
            val local=if(validMotion && regions.referenceComparability=="REVIEWED" && quality[Scope.REFERENCE]==true && referenceTracks!=null && referenceTracks.source.size>=config.minRefCorners && claimTracks.source.size>=config.minClaimCorners) {
                val (fit,valSet)=Geometry.splitReference(referenceTracks)
                Geometry.compareLocal(cv,fit,valSet,claimTracks,config.minFlowPx,config.ransacThresholdPx)
            } else null
            val metrics=buildMap<String,JsonPrimitive?> {
                local?.reference?.toMetrics()?.forEach { (k,v)->put("reference_$k",v) }; local?.claim?.toMetrics()?.forEach { (k,v)->put("claim_$k",v) }
                local?.deltaPx?.let { put("median_residual_delta_px",JsonPrimitive(it)) }; local?.normalizedDelta?.let { put("normalized_delta",JsonPrimitive(it)) }; local?.projectionModel?.let { put("reference_projection_model",JsonPrimitive(it)) }
            }
            add("geometry-local","GEOMETRY_COMPARISON",Scope.CLAIM,"held-out local reference residual comparison",metrics,if(local!=null && local.reason==null)emptyList()else listOf(local?.reason?:"NO_VALID_COMPARABLE_REFERENCE"),listOf("motion")+if(Scope.REFERENCE in masks)listOf("quality-reference")else emptyList(),ids)
        } catch (problem: Exception) {
            observations.clear()
            add("engine-invalid","SESSION",Scope.SESSION,"valid input and available engine",reasons=listOf("SESSION_OR_CV_UNAVAILABLE"))
        }
        return finish()
    }

    private fun validateMasks(masks: Map<Scope,GrayImage>) {
        val obj=masks.getValue(Scope.OBJECT); val claim=masks.getValue(Scope.CLAIM)
        for(i in obj.pixels.indices) {
            require(claim[i]==0 || obj[i]!=0)
            require(masks[Scope.REFERENCE]?.get(i)!=255 || (obj[i]!=0 && claim[i]==0))
            require(masks[Scope.BACKGROUND]?.get(i)!=255 || obj[i]==0)
        }
    }

    private fun stableSlots(cv: CvPrimitives, session: CaptureSession, config: Thresholds, records: List<Frame>, images: Map<String,GrayImage>, anchor: GrayImage, points: List<Point>): StableSlots {
        fun unavailable(reason:String)=StableSlots(emptyList(),emptyList(),reason)
        if(session.device.timestampSource!="REALTIME") return unavailable("UNKNOWN_TIMEBASE")
        val byId=records.associateBy { it.id }
        val events=session.torchEvents.filter { it.pose==1 }.sortedBy { it.slot }
        val commands=events.map { Wire.timestamp(it.commandElapsedNs) }
        if(commands.zipWithNext().any { (a,b)->b<=a })return unavailable("TORCH_EVENT_ORDER_INVALID")
        val promptTime=session.motionRequest?.let { Wire.timestamp(it.promptElapsedNs) }
        val accepted=events.mapIndexedNotNull { index,event ->
            val stable=byId[event.firstStableFrameId]
            if(event.status!="OBSERVED" || event.clockBasis!="REALTIME" || event.reportedState==null || event.reportedState!=event.requested || stable==null || event.futureCompletedElapsedNs==null) return@mapIndexedNotNull null
            val earliest=maxOf(Wire.timestamp(stable.timestampNs),Wire.timestamp(event.futureCompletedElapsedNs))
            if(stable.pose!=event.pose || stable.slot!=event.slot)return@mapIndexedNotNull null
            val cutoff=listOfNotNull(commands.getOrNull(index+1),promptTime).minOrNull()
            val phase=if(event.reportedState==true)"POSE1_ON" else "POSE1_OFF"
            val group=records.filter { f -> f.pose==event.pose && f.slot==event.slot && f.phase==phase && (cutoff==null || Wire.timestamp(f.timestampNs)<cutoff) && f.settled && f.actualTorch==event.reportedState && f.metadataMatch=="EXACT" && Wire.timestamp(f.timestampNs)>=earliest && f.iso!=null && f.iso>0 && f.exposureNs!=null && Wire.timestamp(f.exposureNs)>0 && f.focusDiopters!=null }
            if(group.size>=config.minStableFramesPerSlot)event to group else null
        }
        if(accepted.isEmpty())return unavailable("NO_OBSERVED_STABLE_SLOTS")
        if(points.size<config.minObjectCorners || !Tracking.spread(points))return unavailable("INSUFFICIENT_REGISTRATION_POINTS")
        val flat=accepted.flatMap { it.second }
        val iso=median(flat.map { it.iso!!.toDouble() }.toDoubleArray()); val exposure=median(flat.map { Wire.timestamp(it.exposureNs!!).toDouble() }.toDoubleArray()); val focus=median(flat.map { it.focusDiopters!! }.toDoubleArray())
        val slots=mutableListOf<LightSlot>(); val used=mutableListOf<String>()
        for((event,group) in accepted) {
            val aligned=mutableListOf<RegisteredFrame>(); val selected=mutableListOf<String>()
            for(frame in group) {
                if(abs(frame.iso!!-iso)/iso>config.maxIsoRelativeDrift || abs(Wire.timestamp(frame.exposureNs!!)-exposure)/exposure>config.maxExposureRelativeDrift || abs(frame.focusDiopters!!-focus)>.1)continue
                val image=images.getValue(frame.id)
                val tracks=cv.track(anchor,image,points,config.lkFbMaxPx).filter { it.valid && it.forwardBackwardError<=config.lkFbMaxPx && it.end.x in 0.0..(image.size.width-1.0) && it.end.y in 0.0..(image.size.height-1.0) }
                if(tracks.size<config.minObjectCorners || !Tracking.spread(tracks.map { it.start }))continue
                if(median(tracks.map { hypot(it.end.x-it.start.x,it.end.y-it.start.y) }.toDoubleArray())>5)continue
                val h=cv.homography(tracks.map { it.start },tracks.map { it.end },config.ransacThresholdPx)?:continue
                if(h.inliers.size!=tracks.size || h.inliers.count { it }.toDouble()/tracks.size<.8 || !Tracking.spread(tracks.filterIndexed { i,_->h.inliers[i] }.map { it.start }))continue
                val result=cv.warpToAnchor(image,h.matrix,anchor.size)?:continue
                aligned.add(result); selected.add(frame.id)
            }
            if(aligned.size>=config.minStableFramesPerSlot) { slots.add(Light.slot(event.reportedState!!,aligned)); used.addAll(selected) }
        }
        if(slots.count { it.on }<config.minOnSlots || slots.count { !it.on }<config.minOffSlots)return unavailable("INSUFFICIENT_STABLE_SLOTS")
        return StableSlots(slots,used,null)
    }
}

private fun LightMetrics.toMetrics()=mapOf("coverage" to JsonPrimitive(coverage),"correlation" to correlation?.let(::JsonPrimitive),"delta_code" to JsonPrimitive(deltaCode),"relative_change" to JsonPrimitive(relativeChange),"pixel_relative_median" to JsonPrimitive(pixelRelativeMedian),"noise_code" to JsonPrimitive(noiseCode),"snr_proxy" to JsonPrimitive(snrProxy),"valid_pixels" to JsonPrimitive(validPixels),"transition_count" to JsonPrimitive(transitionCount),"transition_positive_fraction" to JsonPrimitive(transitionPositiveFraction))
private fun GeometryMetrics.toMetrics(): Map<String,JsonPrimitive?> = mapOf("n" to JsonPrimitive(count),"median_residual_px" to JsonPrimitive(medianResidualPx),"p90_residual_px" to JsonPrimitive(p90ResidualPx),"within_threshold_fraction" to JsonPrimitive(withinThresholdFraction),"median_flow_px" to JsonPrimitive(medianFlowPx),"normalized_residual" to JsonPrimitive(normalizedResidual))

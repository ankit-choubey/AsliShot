package com.aslishot.engine

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

data class GeometryMetrics(val count: Int, val medianResidualPx: Double, val p90ResidualPx: Double,
    val withinThresholdFraction: Double, val medianFlowPx: Double, val normalizedResidual: Double)
data class LocalGeometry(val reference: GeometryMetrics?, val claim: GeometryMetrics?, val deltaPx: Double?, val normalizedDelta: Double?, val reason: String?, val projectionModel: String? = null)
data class Correspondences(val source: List<Point>, val target: List<Point>) {
    init { require(source.size == target.size) }
}
data class TrackChain(val matches: Correspondences, val retention: List<Double>, val flowEnergy: List<Double?>)

object Tracking {
    fun spread(points: List<Point>, minimumSpan: Double = 6.0): Boolean {
        if (points.size < 3 || points.any { !it.x.isFinite() || !it.y.isFinite() }) return false
        if (points.maxOf { it.x } - points.minOf { it.x } < minimumSpan || points.maxOf { it.y } - points.minOf { it.y } < minimumSpan) return false
        val cx = points.map { it.x }.average(); val cy = points.map { it.y }.average()
        var xx = 0.0; var yy = 0.0; var xy = 0.0
        for (p in points) { val x = p.x-cx; val y = p.y-cy; xx += x*x; yy += y*y; xy += x*y }
        val minEigen = (xx + yy - sqrt((xx-yy)*(xx-yy) + 4*xy*xy)) / (2*points.size)
        return minEigen >= minimumSpan*minimumSpan/9
    }

    fun chain(cv: CvPrimitives, images: List<GrayImage>, initial: List<Point>, fbMax: Double, measurementStart: Int = 0): TrackChain {
        require(images.isNotEmpty() && measurementStart in images.indices)
        var source = initial
        var target = initial
        val retention = mutableListOf<Double>()
        val flowEnergy = mutableListOf<Double?>()
        for ((index,pair) in images.zipWithNext().withIndex()) {
            val (first,second)=pair
            if(index==measurementStart) source=target
            val tracks = cv.track(first, second, target, fbMax)
            require(tracks.size == target.size)
            val good = tracks.indices.filter { i ->
                val t = tracks[i]
                t.valid && t.forwardBackwardError.isFinite() && t.forwardBackwardError <= fbMax &&
                    t.end.x.isFinite() && t.end.y.isFinite() && t.end.x >= 0 && t.end.x < second.size.width && t.end.y >= 0 && t.end.y < second.size.height
            }
            flowEnergy.add(if(good.isEmpty())null else median(good.map { i -> hypot(tracks[i].end.x-target[i].x,tracks[i].end.y-target[i].y) }.toDoubleArray()))
            source = good.map { source[it] }
            target = good.map { tracks[it].end }
            retention.add(target.size.toDouble() / max(initial.size,1))
        }
        if(measurementStart==images.lastIndex) source=target
        return TrackChain(Correspondences(source, target), retention, flowEnergy)
    }
}

object Geometry {
    private fun project(point: Point, matrix: DoubleArray): Point? {
        val denominator = matrix[6]*point.x + matrix[7]*point.y + matrix[8]
        if (!denominator.isFinite() || kotlin.math.abs(denominator) < 1e-9) return null
        val x = (matrix[0]*point.x + matrix[1]*point.y + matrix[2])/denominator
        val y = (matrix[3]*point.x + matrix[4]*point.y + matrix[5])/denominator
        if (!x.isFinite() || !y.isFinite()) return null
        return Point(x,y)
    }

    fun summary(matches: Correspondences, matrix: DoubleArray, threshold: Double): GeometryMetrics? {
        if (matrix.size != 9 || matches.source.isEmpty() || matrix.any { !it.isFinite() }) return null
        val count = matches.source.size
        val errors = DoubleArray(count); val flow = DoubleArray(count)
        for (i in 0 until count) {
            val p = matches.source[i]; val q = matches.target[i]
            val projected = project(p,matrix) ?: return null
            errors[i] = hypot(projected.x-q.x, projected.y-q.y); flow[i] = hypot(q.x-p.x,q.y-p.y)
            if (!errors[i].isFinite() || !flow[i].isFinite()) return null
        }
        val within = errors.count { it <= threshold }.toDouble() / count
        val medError = median(errors)
        val position = .9*(count-1); val lower = position.toInt()
        val p90 = errors[lower] + (errors[(lower+1).coerceAtMost(count-1)]-errors[lower])*(position-lower)
        val medFlow = median(flow)
        return GeometryMetrics(count, medError, p90, within, medFlow, medError/max(medFlow,1e-6))
    }

    private fun validationPositions(count: Int, fold: Int): Set<Int> =
        if (count in 20..23) (0 until 8).map { (it*count/8+fold)%count }.toSet()
        else (fold until count step 3).toSet()

    fun splitReference(matches: Correspondences): Pair<Correspondences, Correspondences> {
        val order = matches.source.indices.sortedWith(compareBy({matches.source[it].y},{matches.source[it].x}))
        val positions = validationPositions(order.size,1)
        val validation = order.filterIndexed { i, _ -> i in positions }
        val fit = order.filterIndexed { i, _ -> i !in positions }
        fun select(indices: List<Int>) = Correspondences(indices.map { matches.source[it] },indices.map { matches.target[it] })
        return select(fit) to select(validation)
    }

    private fun affineReference(matches: Correspondences, threshold: Double): Homography? {
        if (matches.source.size < 12 || !Tracking.spread(matches.source) || !Tracking.spread(matches.target)) return null
        fun fit(points: Correspondences): DoubleArray? {
            val cx = points.source.map { it.x }.average()
            val cy = points.source.map { it.y }.average()
            val tx = points.target.map { it.x }.average()
            val ty = points.target.map { it.y }.average()
            var xx = 0.0; var xy = 0.0; var yy = 0.0
            var xu = 0.0; var yu = 0.0; var xv = 0.0; var yv = 0.0
            for ((p,q) in points.source.zip(points.target)) {
                val x = p.x-cx; val y = p.y-cy; val u = q.x-tx; val v = q.y-ty
                xx += x*x; xy += x*y; yy += y*y
                xu += x*u; yu += y*u; xv += x*v; yv += y*v
            }
            val determinant = xx*yy-xy*xy
            if (determinant <= 1e-9) return null
            val a = (yy*xu-xy*yu)/determinant; val b = (xx*yu-xy*xu)/determinant
            val c = (yy*xv-xy*yv)/determinant; val d = (xx*yv-xy*xv)/determinant
            if (kotlin.math.abs(a*d-b*c) <= 1e-9) return null
            val matrix = doubleArrayOf(a,b,tx-a*cx-b*cy,c,d,ty-c*cx-d*cy,0.0,0.0,1.0)
            return matrix.takeIf { it.all(Double::isFinite) }
        }
        fun inliers(matrix: DoubleArray): BooleanArray = BooleanArray(matches.source.size) { i ->
            val q = matches.target[i]
            project(matches.source[i],matrix)?.let { hypot(it.x-q.x,it.y-q.y) <= threshold } ?: false
        }
        val initial = fit(matches) ?: return null
        val good = inliers(initial)
        val indices = matches.source.indices.filter { good[it] }
        if (indices.size.toDouble()/matches.source.size < .8 || !Tracking.spread(indices.map { matches.source[it] })) return null
        val refined = fit(Correspondences(indices.map { matches.source[it] },indices.map { matches.target[it] })) ?: return null
        return Homography(refined,inliers(refined))
    }

    fun compareLocal(cv: CvPrimitives, fit: Correspondences, validation: Correspondences, claim: Correspondences,
        minimumFlow: Double = 12.0, threshold: Double = 2.0): LocalGeometry {
        fun unavailable(reason: String) = LocalGeometry(null,null,null,null,reason)
        if (validation.source.size < 8 || claim.source.size < 12) return unavailable("TOO_FEW_HELDOUT_POINTS")
        if (!Tracking.spread(fit.source) || !Tracking.spread(validation.source) || !Tracking.spread(claim.source)) return unavailable("INSUFFICIENT_SPREAD")
        val primary = compareModel(fit,validation,claim,minimumFlow,threshold,"HOMOGRAPHY") {
            cv.homography(it.source,it.target,threshold)
        }
        if (primary.reason != "REFERENCE_PROJECTION_UNSTABLE") return primary
        val reference = fit.source + validation.source
        val cx = reference.map { it.x }.average(); val cy = reference.map { it.y }.average()
        val radius = hypot(reference.maxOf { it.x }-reference.minOf { it.x },reference.maxOf { it.y }-reference.minOf { it.y })
        if (claim.source.maxOf { hypot(it.x-cx,it.y-cy) } > 2*radius) return primary
        val alternate = compareModel(fit,validation,claim,minimumFlow,threshold,"LOCAL_AFFINE") {
            affineReference(it,threshold)
        }
        return if (alternate.reason == null) alternate else primary
    }

    private fun compareModel(fit: Correspondences, validation: Correspondences, claim: Correspondences,
        minimumFlow: Double, threshold: Double, model: String, estimator: (Correspondences) -> Homography?): LocalGeometry {
        fun unavailable(reason: String, reference: GeometryMetrics? = null) = LocalGeometry(reference, null, null, null, reason)
        if (fit.source.size < 12) return unavailable("UNRELIABLE_REFERENCE_PLANE")
        val h = estimator(fit) ?: return unavailable("UNRELIABLE_REFERENCE_PLANE")
        if (h.inliers.size != fit.source.size || h.inliers.count { it }.toDouble()/fit.source.size < .8 || !Tracking.spread(fit.source.filterIndexed { i,_ -> h.inliers[i] })) return unavailable("UNRELIABLE_REFERENCE_PLANE")
        val ref = summary(validation,h.matrix,threshold) ?: return unavailable("INADEQUATE_GEOMETRY")
        val cl = summary(claim,h.matrix,threshold) ?: return unavailable("INADEQUATE_GEOMETRY")
        if (minOf(ref.medianFlowPx,cl.medianFlowPx) < minimumFlow) return unavailable("INADEQUATE_GEOMETRY")
        if (ref.medianResidualPx > threshold || (model == "LOCAL_AFFINE" && ref.p90ResidualPx > threshold)) return unavailable("HELDOUT_REFERENCE_ERROR",ref)
        // A reference fit must remain stable when extrapolated to claim points.
        val all = Correspondences(fit.source + validation.source, fit.target + validation.target)
        val order = all.source.indices.sortedWith(compareBy({all.source[it].y},{all.source[it].x}))
        fun select(indices: List<Int>) = Correspondences(indices.map { all.source[it] },indices.map { all.target[it] })
        val primary = claim.source.map { project(it,h.matrix) ?: return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref) }
        for (fold in listOf(0,2)) {
            val positions = validationPositions(order.size,fold)
            val alternateFit = select(order.filterIndexed { i,_ -> i !in positions })
            val alternateValidation = select(order.filterIndexed { i,_ -> i in positions })
            if (alternateFit.source.size < 12) return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref)
            val alternate = estimator(alternateFit) ?: return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref)
            if (alternate.matrix.size != 9 || alternate.inliers.size != alternateFit.source.size ||
                alternate.inliers.count { it }.toDouble()/alternateFit.source.size < .8 ||
                !Tracking.spread(alternateFit.source.filterIndexed { i,_ -> alternate.inliers[i] }))
                return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref)
            val validationMetrics = summary(alternateValidation,alternate.matrix,threshold)
                ?: return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref)
            val differences = claim.source.mapIndexed { i,p ->
                val projected = project(p,alternate.matrix) ?: return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref)
                hypot(projected.x-primary[i].x,projected.y-primary[i].y)
            }.toDoubleArray()
            if (validationMetrics.medianResidualPx > threshold ||
                (model == "LOCAL_AFFINE" && validationMetrics.p90ResidualPx > threshold) || median(differences) > threshold)
                return unavailable("REFERENCE_PROJECTION_UNSTABLE",ref)
        }
        return LocalGeometry(ref,cl,cl.medianResidualPx-ref.medianResidualPx,cl.normalizedResidual-ref.normalizedResidual,null,model)
    }
}

package com.aslishot.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

/** Upright grayscale sampled from the exact original JPEG, with unsampled upright dimensions. */
data class MainImage(val image: GrayImage, val originalWidth: Int, val originalHeight: Int) {
    init {
        require(originalWidth>0 && originalHeight>0 && originalWidth.toLong()*originalHeight<=40_000_000)
        require(image.size.width<=originalWidth && image.size.height<=originalHeight)
    }
}

object OriginalLink {
    private fun inverse(matrix: List<Double>): DoubleArray? {
        if(matrix.size!=9 || matrix.any { !it.isFinite() })return null
        val (a,b,c)=matrix.take(3)
        val (d,e,f)=matrix.drop(3).take(3)
        val (g,h,i)=matrix.drop(6)
        val adj=doubleArrayOf(e*i-f*h,c*h-b*i,b*f-c*e,f*g-d*i,a*i-c*g,c*d-a*f,d*h-e*g,b*g-a*h,a*e-b*d)
        val det=a*adj[0]+b*adj[3]+c*adj[6]
        if(!det.isFinite() || abs(det)<1e-12)return null
        return DoubleArray(9){adj[it]/det}.takeIf { it.all(Double::isFinite) }
    }

    fun verify(session: CaptureSession, source: FrameSource, cv: CvPrimitives, anchor: GrayImage,
        points: Map<Scope,List<Point>>, config: Thresholds): Boolean {
        val photo=session.mainPhoto ?: return false
        val regions=session.regionSet ?: return false
        if(photo.continuityStatus!="LINKED" || photo.analysisFrameId!=regions.anchorFrameId || session.device.timestampSource!="REALTIME")return false
        val frame=session.frames.firstOrNull { it.id==regions.anchorFrameId } ?: return false
        val timestamp=photo.timestampNs?.let(Wire::timestamp) ?: return false
        val difference=abs(timestamp-Wire.timestamp(frame.timestampNs))
        if(difference==0L || difference>150_000_000L)return false
        val transform=session.transforms["main_to_analysis"] ?: return false
        val anchorToOriginal=inverse(transform) ?: return false
        return try {
            val main=source.readMainGray(Wire.safePath(photo.path)) ?: return false
            val sx=main.image.size.width.toDouble()/main.originalWidth
            val sy=main.image.size.height.toDouble()/main.originalHeight
            val anchorToSample=DoubleArray(9)
            for(j in 0..2) {
                anchorToSample[j]=sx*anchorToOriginal[j]+(sx-1)/2*anchorToOriginal[6+j]
                anchorToSample[3+j]=sy*anchorToOriginal[3+j]+(sy-1)/2*anchorToOriginal[6+j]
                anchorToSample[6+j]=anchorToOriginal[6+j]
            }
            val registered=cv.warpToAnchor(main.image,anchorToSample,anchor.size) ?: return false
            fun inside(p:Point):Boolean {
                if(!p.x.isFinite()||!p.y.isFinite()||p.x<0||p.y<0||p.x>=anchor.size.width||p.y>=anchor.size.height)return false
                return registered.validMask[floor(p.y).toInt()*anchor.size.width+floor(p.x).toInt()]==255
            }
            for((scope,minimum) in listOf(Scope.OBJECT to config.minObjectCorners,Scope.CLAIM to config.minClaimCorners)) {
                val candidates=points[scope].orEmpty()
                if(candidates.size<minimum || !Tracking.spread(candidates))return false
                val matches=cv.track(anchor,registered.image,candidates,config.lkFbMaxPx).filter {
                    it.valid && it.forwardBackwardError<=config.lkFbMaxPx && inside(it.start) && inside(it.end)
                }
                val starts=matches.map { it.start }; val ends=matches.map { it.end }
                if(matches.size<minimum || matches.size.toDouble()/candidates.size<config.trackRetentionMin || !Tracking.spread(starts))return false
                if(matches.count { hypot(it.end.x-it.start.x,it.end.y-it.start.y)<=3 }.toDouble()/matches.size<.8)return false
                val h=cv.homography(starts,ends,config.ransacThresholdPx) ?: return false
                if(h.inliers.size!=matches.size || h.inliers.count { it }.toDouble()/matches.size<.8)return false
            }
            true
        } catch (_:Exception) { false }
    }
}

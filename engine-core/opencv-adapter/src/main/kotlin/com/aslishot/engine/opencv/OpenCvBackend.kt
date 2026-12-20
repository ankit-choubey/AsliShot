package com.aslishot.engine.opencv

import com.aslishot.engine.*
import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Scalar
import org.opencv.core.TermCriteria
import org.opencv.core.Point as CvPoint
import org.opencv.core.Size as CvSize
import org.opencv.imgproc.Imgproc
import org.opencv.video.Video
import kotlin.math.abs
import kotlin.math.hypot

/** OpenCV Java API implementation shared by desktop and Android. Caller initializes native OpenCV. */
class OpenCvBackend : CvPrimitives {
    private class Mats : AutoCloseable {
        private val values=mutableListOf<Mat>()
        fun <T:Mat> own(mat:T):T { values.add(mat); return mat }
        fun gray(image:GrayImage):Mat=own(Mat(image.size.height,image.size.width,CvType.CV_8UC1)).also { it.put(0,0,image.pixels) }
        fun points(points:List<Point>):MatOfPoint2f=own(MatOfPoint2f(*points.map { CvPoint(it.x,it.y) }.toTypedArray()))
        override fun close() { values.asReversed().forEach { it.release() } }
    }

    override fun corners(image:GrayImage,mask:GrayImage,maximum:Int):List<Point> {
        require(image.size==mask.size && maximum>0)
        return Mats().use { m ->
            val output=m.own(MatOfPoint())
            Imgproc.goodFeaturesToTrack(m.gray(image),output,maximum,.01,6.0,m.gray(mask),7,false,.04)
            output.toArray().map { Point(it.x,it.y) }
        }
    }

    override fun track(from:GrayImage,to:GrayImage,points:List<Point>,maxBackwardError:Double):List<Track> {
        require(from.size==to.size)
        if(points.isEmpty())return emptyList()
        return Mats().use { m ->
            val first=m.own(Mat()); val second=m.own(Mat())
            Imgproc.equalizeHist(m.gray(from),first); Imgproc.equalizeHist(m.gray(to),second)
            val src=m.points(points); val next=m.own(MatOfPoint2f()); val status=m.own(MatOfByte()); val error=m.own(MatOfFloat())
            val window=CvSize(21.0,21.0); val criteria=TermCriteria(TermCriteria.COUNT or TermCriteria.EPS,30,.01)
            Video.calcOpticalFlowPyrLK(first,second,src,next,status,error,window,3,criteria)
            val dest=next.toArray(); val forward=status.toArray()
            if(dest.size!=points.size || forward.size!=points.size)return@use points.map { Track(it,it,false,Double.POSITIVE_INFINITY) }
            val safe=m.points(dest.map { if(it.x.isFinite()&&it.y.isFinite())Point(it.x,it.y)else Point(0.0,0.0) })
            val back=m.own(MatOfPoint2f()); val reverse=m.own(MatOfByte()); val backwardError=m.own(MatOfFloat())
            Video.calcOpticalFlowPyrLK(second,first,safe,back,reverse,backwardError,window,3,criteria)
            val backwards=back.toArray(); val reversed=reverse.toArray()
            if(backwards.size!=points.size || reversed.size!=points.size)return@use points.map { Track(it,it,false,Double.POSITIVE_INFINITY) }
            points.indices.map { i ->
                val p=points[i]; val q=dest[i]; val b=backwards[i]; val fb=hypot(b.x-p.x,b.y-p.y)
                val valid=forward[i].toInt()!=0 && reversed[i].toInt()!=0 && q.x.isFinite() && q.y.isFinite() && fb.isFinite() && fb<=maxBackwardError && q.x>=0 && q.x<to.size.width && q.y>=0 && q.y<to.size.height
                Track(p,Point(q.x,q.y),valid,fb)
            }
        }
    }

    override fun homography(from:List<Point>,to:List<Point>,thresholdPx:Double):Homography? {
        if(from.size!=to.size || from.size<12 || from.any { !it.x.isFinite() || !it.y.isFinite() } || to.any { !it.x.isFinite() || !it.y.isFinite() })return null
        if(!Tracking.spread(from) || !Tracking.spread(to))return null
        return Mats().use { m ->
            val mask=m.own(Mat()); Core.setRNGSeed(42)
            val matrix=m.own(Calib3d.findHomography(m.points(from),m.points(to),Calib3d.RANSAC,thresholdPx,mask))
            if(matrix.empty() || matrix.rows()!=3 || matrix.cols()!=3 || abs(Core.determinant(matrix))<1e-12)return@use null
            val values=DoubleArray(9); matrix.get(0,0,values)
            if(values.any { !it.isFinite() } || abs(values[8])<1e-9)return@use null
            val scale=values[8]; val inliers=ByteArray(from.size); mask.get(0,0,inliers)
            Homography(DoubleArray(9){values[it]/scale},BooleanArray(inliers.size){inliers[it].toInt()!=0})
        }
    }

    override fun warpToAnchor(image:GrayImage,anchorToImage:DoubleArray,target:Size):RegisteredFrame? {
        if(anchorToImage.size!=9 || anchorToImage.any { !it.isFinite() })return null
        return Mats().use { m ->
            val h=m.own(Mat(3,3,CvType.CV_64FC1)); h.put(0,0,*anchorToImage)
            if(abs(Core.determinant(h))<1e-12)return@use null
            val output=m.own(Mat()); val validity=m.own(Mat()); val full=m.own(Mat(image.size.height,image.size.width,CvType.CV_8UC1,Scalar(255.0)))
            val size=CvSize(target.width.toDouble(),target.height.toDouble()); val flags=Imgproc.INTER_LINEAR or Imgproc.WARP_INVERSE_MAP
            Imgproc.warpPerspective(m.gray(image),output,h,size,flags,Core.BORDER_CONSTANT,Scalar(0.0))
            Imgproc.warpPerspective(full,validity,h,size,flags,Core.BORDER_CONSTANT,Scalar(0.0))
            val y=ByteArray(target.pixels); val mask=ByteArray(target.pixels); output.get(0,0,y); validity.get(0,0,mask)
            RegisteredFrame(GrayImage(target,y),GrayImage(target,ByteArray(mask.size){if(mask[it].toInt()==-1) (-1).toByte() else 0}))
        }
    }
}

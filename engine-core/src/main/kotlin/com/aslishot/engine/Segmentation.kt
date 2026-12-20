package com.aslishot.engine

import kotlin.math.floor

data class RgbImage(val size: Size, val rgb: ByteArray) {
    init { require(rgb.size==size.pixels*3) }
}
data class ConfidenceMask(val size: Size, val values: FloatArray) {
    init { require(values.size==size.pixels) }
}

/** Adapter runs the pinned MediaPipe task on one upright RGB still, returns foreground confidence mask. */
fun interface SegmentationRuntime {
    fun segment(image: RgbImage, normalizedX: Float, normalizedY: Float): ConfidenceMask?
}

data class RegionSelection(val mask: GrayImage?, val requiresConfirmation: Boolean, val reason: String?)

object Segmentation {
    fun fromTap(runtime: SegmentationRuntime?, image: RgbImage, x: Int, y: Int): RegionSelection {
        if(x !in 0 until image.size.width || y !in 0 until image.size.height)return RegionSelection(null,true,"TAP_OUTSIDE_IMAGE")
        if(runtime==null)return RegionSelection(null,true,"SEGMENTER_UNAVAILABLE")
        return try {
            val output=runtime.segment(image,(x+.5f)/image.size.width,(y+.5f)/image.size.height)?:return RegionSelection(null,true,"SEGMENTER_UNAVAILABLE")
            if(output.values.any { !it.isFinite() || it<0f || it>1f })return RegionSelection(null,true,"INVALID_MODEL_MASK")
            val resized=resizeMask(output,image.size)
            val component=componentAt(resized,image.size,x,y)
            if(component==null)RegionSelection(null,true,"TAP_NOT_IN_FOREGROUND")else RegionSelection(GrayImage(image.size,component),true,null)
        } catch (_:Exception) { RegionSelection(null,true,"SEGMENTER_UNAVAILABLE") }
    }

    /** Manual fallback in upright coordinates, half-open box. Always requires explicit confirmation. */
    fun manualRectangle(size:Size,left:Int,top:Int,right:Int,bottom:Int):RegionSelection {
        if(left<0 || top<0 || right>size.width || bottom>size.height || right<=left || bottom<=top)return RegionSelection(null,true,"INVALID_MANUAL_ROI")
        return RegionSelection(GrayImage(size,ByteArray(size.pixels){ i->if(i%size.width in left until right && i/size.width in top until bottom)255.toByte()else 0 }),true,"MANUAL_ROI")
    }

    private fun resizeMask(source:ConfidenceMask,target:Size):BooleanArray {
        val result=BooleanArray(target.pixels)
        for(y in 0 until target.height)for(x in 0 until target.width) {
            val sx=((x+.5)*source.size.width/target.width-.5).coerceIn(0.0,source.size.width-1.0)
            val sy=((y+.5)*source.size.height/target.height-.5).coerceIn(0.0,source.size.height-1.0)
            val x0=floor(sx).toInt(); val x1=(x0+1).coerceAtMost(source.size.width-1)
            val y0=floor(sy).toInt(); val y1=(y0+1).coerceAtMost(source.size.height-1)
            val fx=sx-x0; val fy=sy-y0
            val a=source.values[y0*source.size.width+x0]*(1-fx)+source.values[y0*source.size.width+x1]*fx
            val b=source.values[y1*source.size.width+x0]*(1-fx)+source.values[y1*source.size.width+x1]*fx
            result[y*target.width+x]=a*(1-fy)+b*fy>=.5
        }
        return result
    }

    private fun componentAt(binary:BooleanArray,size:Size,x:Int,y:Int):ByteArray? {
        val start=y*size.width+x
        if(!binary[start])return null
        val result=ByteArray(binary.size); val queue=IntArray(binary.size); var head=0; var tail=0
        fun visit(index:Int) { if(binary[index] && result[index].toInt()==0) { result[index]=255.toByte(); queue[tail++]=index } }
        visit(start)
        while(head<tail) {
            val p=queue[head++]; val px=p%size.width; val py=p/size.width
            if(px>0)visit(p-1); if(px+1<size.width)visit(p+1); if(py>0)visit(p-size.width); if(py+1<size.height)visit(p+size.width)
        }
        return result
    }
}

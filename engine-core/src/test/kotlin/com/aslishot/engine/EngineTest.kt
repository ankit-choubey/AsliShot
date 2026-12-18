package com.aslishot.engine

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.decodeFromString

class EngineTest {
    @Test fun syntheticStationarySessionWithObservedSlots() {
        val seed = Wire.json.decodeFromString<CaptureSession>(File("../fixtures/partial-session.json").readText())
        val config = Wire.json.decodeFromString<Thresholds>(File("../config/thresholds.v4.dev.json").readText())
        val size=Size(192,192)
        val base=ByteArray(size.pixels) { (80+((it/192+it%192)%2)*20).toByte() }
        val masks=mapOf("object.png" to GrayImage(size,ByteArray(size.pixels){255.toByte()}),"claim.png" to GrayImage(size,ByteArray(size.pixels){if(it%192<96)255.toByte()else 0}),"ref.png" to GrayImage(size,ByteArray(size.pixels){if(it%192>=96)255.toByte()else 0}))
        val records=List(13) { i ->
            val state=i>0 && ((i-1)/2)%2==1
            val stamp=(1_000_000_000L+i*50_000_000L).toString()
            Frame("f$i","f$i.png",stamp,stamp,if(i==0)"MAIN" else if(state)"POSE1_ON" else "POSE1_OFF",if(i==0)0 else 1,if(i==0)null else (i-1)/2,state,true,"10000000",100,true,true,1.0,"READY","EXACT",0,emptyList())
        }
        val events=List(6) { i -> val f=records[1+i*2]; TorchEvent(1,i,f.actualTorch!!,(Wire.timestamp(f.timestampNs)-10_000_000).toString(),(Wire.timestamp(f.timestampNs)-1_000_000).toString(),f.actualTorch,f.id,"REALTIME","OBSERVED") }
        val session=seed.copy(device=seed.device.copy(timestampSource="REALTIME"),frameSize=size,mainPhoto=MainPhoto("main.jpg",Source.REPLAY_LAB,records[0].timestampNs,"f0","LINKED"),regionSet=RegionSet("f0","object.png","claim.png","ref.png",null,true,"REVIEWED","ANALYSIS_UPRIGHT"),poseCount=1,frames=records,torchEvents=events,sessionErrors=emptyList())
        val frameSource=object:FrameSource {
            override fun readGray(relativePath:String):GrayImage {
                val f=records.first { it.path==relativePath }
                return GrayImage(size,ByteArray(size.pixels){ (base[it].toInt()+if(f.actualTorch==true)24 else 0).toByte() })
            }
            override fun readMask(relativePath:String)=masks.getValue(relativePath)
        }
        // Explicitly synthetic identity correspondence primitive; no claim of OpenCV parity.
        val cv=object:CvPrimitives {
            override fun corners(image:GrayImage,mask:GrayImage,maximum:Int):List<Point> = (12 until 180 step 12).flatMap { y-> (12 until 180 step 12).filter { x->mask[y*192+x]!=0 }.map { x->Point(x.toDouble(),y.toDouble()) } }.take(maximum)
            override fun track(from:GrayImage,to:GrayImage,points:List<Point>,maxBackwardError:Double)=points.map { Track(it,it,true,0.0) }
            override fun homography(from:List<Point>,to:List<Point>,thresholdPx:Double)=Homography(doubleArrayOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0),BooleanArray(from.size){true})
            override fun warpToAnchor(image:GrayImage,anchorToImage:DoubleArray,target:Size)=RegisteredFrame(image,masks.getValue("object.png"))
        }
        val result=Engine(cv).analyze(session,frameSource,config)
        assertEquals(Outcome.INCONCLUSIVE,result.outcome)
        val claim=result.observations.first { it.id=="light-claim" }
        assertEquals(State.SUPPORTED,claim.state)
        assertEquals(24.0,claim.metrics.getValue("delta_code")!!.content.toDouble(),1e-8)
        assertTrue(result.observations.none { it.id=="engine-invalid" })
        val unstable = result.observations.first { it.id=="geometry-local" }.copy(state=State.INCONCLUSIVE,reasonCodes=listOf("REFERENCE_PROJECTION_UNSTABLE"))
        assertEquals("SELECT_REFERENCE",Policy.recovery(listOf(unstable),0,config,true,1.0,30.0))
        assertEquals(null,Policy.recovery(listOf(unstable),1,config,true,1.0,30.0))
        assertEquals(null,Policy.recovery(listOf(unstable),0,config,true,28.0,30.0))
        val lateEvents=events.toMutableList()
        lateEvents[1]=lateEvents[1].copy(commandElapsedNs=records[2].timestampNs,futureCompletedElapsedNs=(Wire.timestamp(records[2].timestampNs)+1).toString())
        val late=Engine(cv).analyze(session.copy(torchEvents=lateEvents),frameSource,config).observations.first { it.id=="light-object" }
        assertTrue("f1" !in late.captureIds && "f2" !in late.captureIds)
        assertEquals(State.SUPPORTED,late.state)
        assertEquals("RETAKE_CLAIM_REGION",Policy.recovery(Engine().analyze(seed,frameSource,config).observations,0,config,true,0.0,30.0))
    }
}

package com.aslishot.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SegmentationTest {
    @Test fun selectsTapComponentAndManualFallback() {
        val size=Size(8,8); val image=RgbImage(size,ByteArray(size.pixels*3))
        val runtime=SegmentationRuntime { _,x,y ->
            assertEquals(1.5f/8,x); assertEquals(1.5f/8,y)
            ConfidenceMask(size,FloatArray(size.pixels){i->if(i%8<3&&i/8<3 || i%8>=5&&i/8>=5)1f else 0f})
        }
        val region=Segmentation.fromTap(runtime,image,1,1)
        assertTrue(region.requiresConfirmation)
        assertEquals(9,region.mask!!.pixels.count { it.toInt()!=0 })
        assertNull(Segmentation.fromTap(null,image,1,1).mask)
        assertEquals(12,Segmentation.manualRectangle(size,0,0,3,4).mask!!.pixels.count { it.toInt()!=0 })
    }
}

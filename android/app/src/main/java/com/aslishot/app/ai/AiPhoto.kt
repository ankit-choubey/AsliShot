package com.aslishot.app.ai

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/** The picture as the model gets it. */
object AiPhoto {
    private const val DAMAGE_LONG_SIDE = 1280

    /** Damage checks get the photo enlarged: at capture size the model missed a part that had snapped off. */
    fun jpeg(photo: Bitmap, kind: ClaimKind): ByteArray {
        val longest = maxOf(photo.width, photo.height)
        val sized = if (kind == ClaimKind.DAMAGE && longest < DAMAGE_LONG_SIDE) {
            Bitmap.createScaledBitmap(photo, photo.width * DAMAGE_LONG_SIDE / longest, photo.height * DAMAGE_LONG_SIDE / longest, true)
        } else photo
        return ByteArrayOutputStream().also { sized.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
    }
}

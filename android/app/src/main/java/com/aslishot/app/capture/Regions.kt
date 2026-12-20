package com.aslishot.app.capture

import com.aslishot.engine.GrayImage
import com.aslishot.engine.Size
import kotlin.math.max
import kotlin.math.min

/** A rectangle in analysis-frame pixels, half-open: [left, right) × [top, bottom). */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top

    fun clamped(size: Size) = PixelRect(
        left.coerceIn(0, size.width), top.coerceIn(0, size.height),
        right.coerceIn(0, size.width), bottom.coerceIn(0, size.height),
    )

    companion object {
        fun fromCorners(x1: Int, y1: Int, x2: Int, y2: Int) = PixelRect(min(x1, x2), min(y1, y2), max(x1, x2), max(y1, y2))
    }
}

/**
 * Builds the masks the engine requires (engine-core Engine.validateMasks):
 * damage inside the item, clean area inside the item and outside the damage, all 0/255 at frame size.
 */
object Regions {
    const val MIN_PIXELS = 120

    fun rectMask(size: Size, rect: PixelRect): GrayImage {
        val r = rect.clamped(size)
        val pixels = ByteArray(size.pixels)
        for (y in r.top until r.bottom) for (x in r.left until r.right) pixels[y * size.width + x] = 255.toByte()
        return GrayImage(size, pixels)
    }

    fun count(mask: GrayImage) = mask.pixels.count { it.toInt() != 0 }

    private fun combine(a: GrayImage, b: GrayImage, keep: (Boolean, Boolean) -> Boolean): GrayImage {
        require(a.size == b.size)
        return GrayImage(a.size, ByteArray(a.size.pixels) { i -> if (keep(a[i] != 0, b[i] != 0)) 255.toByte() else 0 })
    }

    fun intersect(a: GrayImage, b: GrayImage) = combine(a, b) { x, y -> x && y }
    fun subtract(a: GrayImage, b: GrayImage) = combine(a, b) { x, y -> x && !y }

    sealed interface Built {
        data class Ok(val masks: RegionMasks) : Built
        data class Problem(val message: String) : Built
    }

    fun build(objectMask: GrayImage, objectMethod: String, damage: PixelRect?, clean: PixelRect?): Built {
        if (count(objectMask) < MIN_PIXELS) return Built.Problem("The item outline is too small. Tap the item again or draw a bigger box.")
        val damageRect = damage ?: return Built.Problem("Mark the damaged part first.")
        val claim = intersect(objectMask, rectMask(objectMask.size, damageRect))
        if (count(claim) < MIN_PIXELS) return Built.Problem("The damage box must be on the item. Draw it over the damaged part.")
        val reference = clean?.let { subtract(intersect(objectMask, rectMask(objectMask.size, it)), claim) }
        if (reference != null && count(reference) < MIN_PIXELS) return Built.Problem("The clean-area box must be on the item and away from the damage.")
        return Built.Ok(RegionMasks(objectMask, claim, reference, objectMethod))
    }
}

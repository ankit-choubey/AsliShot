package com.aslishot.engine

import kotlin.math.sqrt

internal fun median(values: DoubleArray): Double {
    require(values.isNotEmpty())
    values.sort()
    val middle = values.size / 2
    return if (values.size % 2 == 0) (values[middle - 1] + values[middle]) / 2 else values[middle]
}

internal fun correlation(a: DoubleArray, b: DoubleArray): Double? {
    require(a.size == b.size && a.isNotEmpty())
    val am = a.average(); val bm = b.average()
    var aa = 0.0; var bb = 0.0; var ab = 0.0
    for (i in a.indices) {
        val x = a[i] - am; val y = b[i] - bm
        aa += x * x; bb += y * y; ab += x * y
    }
    if (aa / a.size < 1e-12 || bb / b.size < 1e-12) return null
    return (ab / sqrt(aa * bb)).coerceIn(-1.0, 1.0)
}

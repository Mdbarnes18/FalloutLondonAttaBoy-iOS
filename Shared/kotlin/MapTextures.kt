package com.falloutlondon.companion

data class MapProfile(val id: String, val label: String, val file: String,
    val left: Double, val top: Double, val right: Double, val bottom: Double)

/** Same anchors as Apps/Apple/Sources/MapTextureProfile.swift. */
fun mapProfiles(game: String): List<MapProfile> = if (game != "COMMONWEALTH") listOf(
    MapProfile("greyscale-4k", "GREYSCALE 4K", "London/mapgreyscale-4k.png", 138.0, 138.0, 3958.0, 3958.0)
) else listOf(
    MapProfile("default", "ORIGINAL", "Commonwealth/mapgreyscale.png", 69.0, 69.0, 1979.0, 1979.0),
    MapProfile("defaultcolor", "COLOR", "Commonwealth/mapcolor.png", 69.0, 69.0, 1979.0, 1979.0),
    MapProfile("greyscale-4k", "GREYSCALE 4K", "Commonwealth/mapgreyscale-4k.png", 138.0, 138.0, 3958.0, 3958.0),
    MapProfile("threadlevel-4k", "THREAT LEVEL", "Commonwealth/mapthreatlevel-4k.png", 138.0, 138.0, 3958.0, 3958.0),
    MapProfile("satview", "SATELLITE", "Commonwealth/satview.jpg", -58.0, 454.0, 3852.0, 4350.0),
    MapProfile("satview-color", "SATELLITE COLOR", "Commonwealth/satview-color.jpg", -58.0, 454.0, 3852.0, 4350.0)
)

/** World position to 0..1 image position. Not clamped, matching iOS. */
fun mapPoint(p: MapProfile, x: Double, y: Double, width: Int, height: Int): Pair<Double, Double> {
    val u = (x + 135168.0) / (114688.0 + 135168.0)
    val v = (y - 102400.0) / (-147456.0 - 102400.0)
    return (p.left + u * (p.right - p.left)) / width to (p.top + v * (p.bottom - p.top)) / height
}

/** Invert the two axes for both a tile and the game's rotating local grid. */
internal data class LocalFrame(
    val nw: Pair<Double, Double>, val ne: Pair<Double, Double>, val sw: Pair<Double, Double>
) {
    private val ex = ne.first - nw.first
    private val ey = ne.second - nw.second
    private val sx = sw.first - nw.first
    private val sy = sw.second - nw.second
    val aspect get() = (kotlin.math.hypot(ex, ey) / kotlin.math.hypot(sx, sy)).toFloat()
    fun project(x: Double, y: Double): Pair<Double, Double>? {
        val determinant = ex * sy - ey * sx
        if (!determinant.isFinite() || kotlin.math.abs(determinant) <= 1e-6) return null
        val u = ((x - nw.first) * sy - (y - nw.second) * sx) / determinant
        val v = (ex * (y - nw.second) - ey * (x - nw.first)) / determinant
        return if (u in 0.0..1.0 && v in 0.0..1.0) u to v else null
    }
}

internal fun PipboyLocalMapUpdate.frame(): LocalFrame {
    fun point(p: Pair<Float, Float>) = p.first.toDouble() to p.second.toDouble()
    return LocalFrame(point(northWest), point(northEast), point(southWest))
}

internal fun localPoint(map: PipboyLocalMapUpdate, x: Double, y: Double) = map.frame().project(x, y)

package com.falloutlondon.companion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MapProfile(val id: String, val label: String, val file: String,
    val left: Double, val top: Double, val right: Double, val bottom: Double)

/** Same anchors as Sources/MapTextureProfile.swift. */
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

private class MapTexture(val bitmap: ImageBitmap, val width: Int, val height: Int)

@Composable
fun WorldMapTexture(game: String, locations: List<Triple<String, Double, Double>>, playerX: Double?, playerY: Double?,
    zoom: Float, tint: Color, modifier: Modifier) {
    val profiles = mapProfiles(game)
    var selected by remember(game) { mutableStateOf(profiles.first()) }
    var pan by remember(game, zoom) { mutableStateOf(Offset.Zero) }
    val assets = androidx.compose.ui.platform.LocalContext.current.assets
    val texture by produceState<Pair<MapProfile, MapTexture?>?>(null, selected) {
        value = selected to withContext(Dispatchers.IO) {
            runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                assets.open(selected.file).use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = if (bounds.outWidth > 2048) 2 else 1 }
                val bitmap = assets.open(selected.file).use { android.graphics.BitmapFactory.decodeStream(it, null, options) }!!
                MapTexture(bitmap.asImageBitmap(), bounds.outWidth, bounds.outHeight)
            }.getOrNull()
        }
    }
    Column(modifier) {
        if (profiles.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
            profiles.forEach { p ->
                Text(p.label, color = if (p == selected) tint else tint.copy(alpha = .45f),
                    fontFamily = FontFamily.Monospace, fontSize = 10.sp,
                    modifier = Modifier.clickable { selected = p }.padding(6.dp))
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()
            .pointerInput(game, zoom) { detectDragGestures { change, drag -> change.consume(); pan += drag } },
            contentAlignment = Alignment.Center) {
            val map = texture
            if (map == null || map.first != selected) Text("LOADING MAP…", color = tint, fontSize = 10.sp)
            else if (map.second == null) Text("MAP TEXTURE NOT FOUND", color = tint, fontSize = 10.sp)
            else {
                val t = map.second!!
                Canvas(Modifier.aspectRatio(t.width.toFloat() / t.height).graphicsLayer {
                    scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
                }) {
                    drawImage(t.bitmap, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                    fun at(x: Double, y: Double): Offset {
                        val (nx, ny) = mapPoint(selected, x, y, t.width, t.height)
                        return Offset((nx * size.width).toFloat(), (ny * size.height).toFloat())
                    }
                    locations.forEach { drawCircle(tint, radius = 5f / zoom, center = at(it.second, it.third)) }
                    if (playerX != null && playerY != null) {
                        drawCircle(tint, radius = 10f / zoom, center = at(playerX, playerY))
                        drawCircle(Color.White, radius = 4f / zoom, center = at(playerX, playerY))
                    }
                }
            }
        }
    }
}

package com.falloutlondon.companion

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun localColor(pixel: Byte): Int {
    val level = pixel.toInt() and 255
    return (0xff shl 24) or (level shl 16) or ((level * 176 / 255) shl 8) or (level * 61 / 255)
}

@Composable
internal fun WorldMap(s: Session) {
    val profiles = remember(s.world) { mapProfiles(s.world) }
    val profileKey = "profile_${s.world}"
    var profile by remember { mutableStateOf(profiles.firstOrNull { it.id == s.device.get(profileKey) } ?: profiles.first()) }
    var local by remember { mutableStateOf(false) }
    val snapshot = if (local) s.game.local else null
    var zoom by remember(profile, local) { mutableFloatStateOf(1f) }
    var pan by remember(profile, local) { mutableStateOf(Offset.Zero) }
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<Long?>(null) }
    val places = s.game.locations
    val current = places.firstOrNull { it.id == chosen }
    val position = s.game.position
    val result by produceState<Result<Texture>?>(null, profile, local, snapshot) {
        value = null
        val requested = profile
        val isLocal = local
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (isLocal) {
                    val map = requireNotNull(snapshot)
                    Texture(s.device.local(map), map.width, map.height)
                } else s.device.map(requested.file)
            }
        }
    }
    Page("MAP", s.world + "  /  " + if (local) "LOCAL SNAPSHOT" else profile.label) {
        Strip {
            Action("WORLD", selected = !local) { local = false }
            Action("LOCAL", selected = local) { local = true }
            Action("REQUEST LOCAL", s.live) { local = true; s.send(Command(13, emptyList())) }
            Action("CHANGE WORLD") { s.settings = true }
        }
        if (profiles.size > 1 && !local) Strip {
            profiles.forEach { p -> Action(p.label, selected = p == profile) {
                profile = p
                s.device.put(profileKey, p.id)
            } }
        }
        PairLayout({
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().background(Panel)
                .pointerInput(local, profile) {
                    detectTransformGestures { _, offset, factor, _ ->
                        zoom = (zoom * factor).coerceIn(1f, 8f)
                        pan = if (zoom == 1f) Offset.Zero else pan + offset
                    }
                }, contentAlignment = Alignment.Center) {
                val texture = result?.getOrNull()
                when {
                    local && snapshot == null -> Print("No local map received", Muted)
                    result == null -> Print("Loading map…", Amber)
                    texture == null -> Print("Map unavailable · ${profile.file}", Danger)
                    else -> Canvas(Modifier.aspectRatio(texture.width.toFloat() / texture.height).graphicsLayer {
                        scaleX = zoom; scaleY = zoom
                        val boundX = size.width * (zoom - 1f) / 2f
                        val boundY = size.height * (zoom - 1f) / 2f
                        translationX = pan.x.coerceIn(-boundX, boundX)
                        translationY = pan.y.coerceIn(-boundY, boundY)
                    }.pointerInput(places, texture, local) {
                        if (!local) detectTapGestures { location ->
                            fun distance(item: Location): Float {
                                val (u,v) = mapPoint(profile, item.x, item.y, texture.width, texture.height)
                                return (location - Offset((size.width * u).toFloat(), (size.height * v).toFloat())).getDistance()
                            }
                            val nearest = places.minByOrNull(::distance)
                            if (nearest != null && distance(nearest) * zoom <= 22.dp.toPx()) chosen = nearest.id
                        }
                    }) {
                        drawImage(texture.image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                        fun point(x: Double, y: Double): Offset {
                            val (u, v) = mapPoint(profile, x, y, texture.width, texture.height)
                            return Offset((size.width * u).toFloat(), (size.height * v).toFloat())
                        }
                        if (!local) {
                            places.forEach {
                                val center = point(it.x, it.y)
                                drawCircle(Night, 5.dp.toPx() / zoom, center)
                                drawCircle(if (it.id == chosen) Danger else if (it.cleared) Muted else Amber, 3.dp.toPx() / zoom, center)
                            }
                            position?.let {
                                val center = point(it.first, it.second)
                                drawCircle(Night, 9.dp.toPx() / zoom, center)
                                drawCircle(Amber, 7.dp.toPx() / zoom, center)
                                drawCircle(Color.White, 3.dp.toPx() / zoom, center)
                            }
                        } else if (snapshot != null && position != null) {
                            localPoint(snapshot, position.first, position.second)?.let { (u,v) ->
                                val center = Offset((u * size.width).toFloat(), (v * size.height).toFloat())
                                drawCircle(Night, 8.dp.toPx() / zoom, center)
                                drawCircle(Amber, 6.dp.toPx() / zoom, center)
                            }
                        }
                    }
                }
            }
            Strip {
                Action("−", zoom > 1f) {
                    zoom = (zoom / 1.5f).coerceAtLeast(1f)
                    if (zoom == 1f) pan = Offset.Zero
                }
                Action("RESET") { zoom = 1f; pan = Offset.Zero }
                Action("+", zoom < 8f) { zoom = (zoom * 1.5f).coerceAtMost(8f) }
                listOf("←" to Offset(60f,0f), "↑" to Offset(0f,60f), "↓" to Offset(0f,-60f), "→" to Offset(-60f,0f)).forEach {
                    Action(it.first, zoom > 1f) { pan += it.second }
                }
            }
        }, {
            Block("PLAYER POSITION") {
                Print(position?.let { "X ${it.first.fmt()}  Y ${it.second.fmt()}" } ?: "No player position available", Muted)
                Strip {
                    Action("MARK PLAYER", s.live && position != null) {
                        position?.let { s.send(Command(6, listOf(it.first, it.second, true))) }
                    }
                    Action("CLEAR MARKER", s.live) { s.send(Command(7, emptyList())) }
                }
            }
            Block("LOCATIONS · ${places.size}") {
                Field("SEARCH LOCATIONS", query) { query = it }
                if (places.isEmpty()) Print("Discovered locations appear when the game sends them.", Muted)
                if (current != null) key(current.id) {
                    val key = "note_${s.world}_${current.name.hashCode()}"
                    var note by remember { mutableStateOf(s.device.get(key).orEmpty()) }
                    Print(current.name, Amber, 15, true)
                    Field("LOCAL NOTE", note) { note = it.take(500) }
                    Strip {
                        Action("SAVE NOTE") { s.device.put(key, note); s.message = "Note saved on this device" }
                        Confirm("TRAVEL", "Travel to ${current.name}?", s.live && current.discovered) {
                            s.send(Command(9, listOf(current.id)))
                        }
                    }
                }
                val matches = places.filter { it.name.contains(query, true) }
                var count by remember(query) { mutableIntStateOf(20) }
                matches.take(count).forEach { place ->
                    Action(place.name + if (place.cleared) "  /  CLEARED" else "", selected = chosen == place.id) {
                        local = false
                        chosen = place.id
                    }
                }
                if (matches.size > count) Action("SHOW MORE") { count += 20 }
            }
        })
    }
}

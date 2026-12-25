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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal fun localColor(pixel: Byte): Int {
    val level = pixel.toInt() and 255
    return (0xff shl 24) or (level shl 16) or ((level * 176 / 255) shl 8) or (level * 61 / 255)
}

private fun shift(length: Float, zoom: Float, focus: Float, pan: Float): Float {
    val limit = length * (zoom - 1) / 2
    return ((.5f - focus) * length * zoom + pan).coerceIn(-limit,limit)
}

@Composable
internal fun WorldMap(s: Session) {
    val profiles = remember(s.world) { mapProfiles(s.world) }
    val profileKey = "profile_${s.world}"
    var profile by remember { mutableStateOf(profiles.firstOrNull { it.id == s.device.get(profileKey) } ?: profiles.first()) }
    var local by remember { mutableStateOf(false) }
    val map = s.game.map
    val cellKey = map.revision
    val transition = if (s.live) map.phase.message else null
    var retry by remember { mutableIntStateOf(0) }
    val usableTile = map.usableTile(s.game.local)
    val snapshot = if (local) usableTile else null
    val pending = LocalMapRequest.pending(local, s.live, map, snapshot != null, retry)
    LaunchedEffect(pending) {
        val request = pending ?: return@LaunchedEffect
        for (wait in LocalMapRequest.delaysMS) {
            delay(wait)
            if (!local || !s.live || s.game.map.usableTile(s.game.local) != null) break
            s.requestLocalMap(request.revision)
        }
    }
    val axes = snapshot?.frame() ?: map.grid
    val places = if (local) map.localPins else map.worldPins
    val player = if (local) map.localPlayer else map.worldPlayer
    var zoom by remember(profile, local, cellKey) { mutableFloatStateOf(1f) }
    var pan by remember(profile, local, cellKey) { mutableStateOf(Offset.Zero) }
    var focus by remember(profile, local, cellKey) { mutableStateOf(Offset(.5f,.5f)) }
    var query by remember(local, cellKey) { mutableStateOf("") }
    var chosen by remember(local, cellKey) { mutableStateOf<Long?>(null) }
    val current = places.firstOrNull { it.id == chosen }
    val result by key(profile, local, snapshot) {
        produceState<Result<Texture>?>(null) {
            val requested = profile
            val isLocal = local
            value = withContext(Dispatchers.IO) {
                runCatching {
                    if (isLocal) {
                        val tile = requireNotNull(snapshot)
                        Texture(s.device.local(tile), tile.width, tile.height)
                    } else s.device.map(requested.file)
                }
            }
        }
    }
    val texture = result?.getOrNull()
    fun project(x: Double, y: Double): Offset? {
        val (u,v) = if (local) axes?.project(x,y) ?: return null
            else if (texture != null) mapPoint(profile, x, y, texture.width, texture.height) else return null
        if (u !in 0.0..1.0 || v !in 0.0..1.0) return null
        return Offset(u.toFloat(), v.toFloat())
    }
    val me = player?.let { project(it.x, it.y) }
    val pins = places.mapNotNull { p -> project(p.x, p.y)?.let { p to it } }
    fun centerAt(point: Offset) { focus = point; zoom = maxOf(2f, zoom); pan = Offset.Zero }
    fun reset() { zoom = 1f; pan = Offset.Zero; focus = Offset(.5f,.5f) }
    val label = if (!local) profile.label else if (snapshot == null) "LOCAL GRID" else "LOCAL SNAPSHOT"
    Page("MAP", s.world + "  /  " + label) {
        Strip {
            Action("WORLD", selected = !local) { local = false }
            Action("LOCAL", selected = local) { local = true }
            Action("REQUEST LOCAL", s.live && transition == null) {
                local = true
                reset()
                if (usableTile == null) retry++ else s.requestLocalMap(cellKey, manualRequest = true)
            }
            Action("CHANGE WORLD") { s.settings = true }
        }
        if (transition != null) {
            Print(transition, Amber)
            return@Page
        }
        if (profiles.size > 1 && !local) Strip {
            profiles.forEach { p -> Action(p.label, selected = p == profile) {
                profile = p
                s.device.put(profileKey, p.id)
            } }
        }
        PairLayout({
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().background(Panel)
                .pointerInput(local, profile, cellKey) {
                    detectTransformGestures { _, offset, factor, _ ->
                        zoom = (zoom * factor).coerceIn(1f, 8f)
                        if (zoom == 1f) reset() else pan += offset
                    }
                }, contentAlignment = Alignment.Center) {
                val ratio = texture?.let { it.width.toFloat() / it.height }
                    ?: if (local && snapshot == null) axes?.aspect else null
                when {
                    ratio != null && ratio.isFinite() && ratio > 0 -> {
                        val livePins by rememberUpdatedState(pins)
                        fun onScreen(point: Offset, width: Float, height: Float) = Offset(
                            (.5f + (point.x - .5f)*zoom)*width + shift(width, zoom, focus.x, pan.x),
                            (.5f + (point.y - .5f)*zoom)*height + shift(height, zoom, focus.y, pan.y))
                        Canvas(Modifier.aspectRatio(ratio).pointerInput(local,profile,cellKey) {
                            detectTapGestures { click ->
                                fun distance(p: Offset) = (click - onScreen(p, size.width.toFloat(), size.height.toFloat())).getDistance()
                                val nearest = livePins.minByOrNull { distance(it.second) }
                                if (nearest != null && distance(nearest.second) <= 22.dp.toPx()) chosen = nearest.first.id
                            }
                        }) {
                            fun point(p: Offset) = onScreen(p,size.width,size.height)
                            val origin = point(Offset.Zero)
                            if (texture != null) {
                                drawImage(texture.image,
                                    dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                                    dstSize = IntSize((size.width*zoom).roundToInt(),(size.height*zoom).roundToInt()))
                            } else for (i in 0..12) {
                                val ink = Amber.copy(if (i == 6) .32f else .14f)
                                val t = i/12f
                                drawLine(ink, point(Offset(t,0f)), point(Offset(t,1f)))
                                drawLine(ink, point(Offset(0f,t)), point(Offset(1f,t)))
                            }
                            val here = me?.let { point(it) }
                            for ((pin, pos) in pins) {
                                val at = point(pos)
                                drawPin(pin.kind, at, pin.id == chosen, here != null && (at-here).getDistance() < 12.dp.toPx())
                            }
                            if (here != null) drawPlayer(here, player?.rotation)
                        }
                    }
                    local && snapshot == null -> Print("Waiting for local map coordinates", Muted)
                    result == null -> Print("Loading map…", Amber)
                    else -> Print("Map unavailable · $label", Danger)
                }
            }
            Strip {
                Action("−", zoom > 1f) {
                    zoom = (zoom / 1.5f).coerceAtLeast(1f)
                    if (zoom == 1f) reset()
                }
                Action("RESET") { reset() }
                Action("+", zoom < 8f) { zoom = (zoom * 1.5f).coerceAtMost(8f) }
                Action("FIND ME", me != null) { me?.let { centerAt(it) } }
                listOf("←" to Offset(60f,0f), "↑" to Offset(0f,60f), "↓" to Offset(0f,-60f), "→" to Offset(-60f,0f)).forEach {
                    Action(it.first, zoom > 1f) { pan += it.second }
                }
            }
            Strip {
                Canvas(Modifier.size(32.dp)) { drawPlayer(center, null) }
                Print("YOU", Amber, 11, true)
                for (kind in PinKind.entries.filter { k -> places.any { it.kind == k } }) {
                    Canvas(Modifier.size(20.dp)) { drawPin(kind, center) }
                    Print(kind.name, Amber, 11, true)
                }
            }
        }, {
            Block("PLAYER POSITION") {
                if (map.name.isNotBlank()) Print(map.name, Pale, 14, true)
                if (map.cell.isNotBlank()) Print(map.cell)
                Print(player?.let { "X ${it.x.fmt()}  Y ${it.y.fmt()}" } ?: "No player position available", Muted)
                if (player != null && me == null && (local || result != null)) Print("Position outside this map")
                if (!local) Strip {
                    Action("SET PIN HERE", s.live && player != null) {
                        player?.let { s.send(Command(6, listOf(it.x, it.y, true))) }
                    }
                    Action("CLEAR PIN", s.live) { s.send(Command(7, emptyList())) }
                } else if (snapshot == null && axes != null) Print(if (s.live) "The grid shows your position while the game supplies a map. Request Local retries." else "Offline coordinates on a grid.", Muted)
            }
            Block("LOCATIONS · ${places.size}") {
                Field("SEARCH LOCATIONS", query) { query = it }
                if (!local && places.none { it.discovered }) Print("No discovered locations reported yet.", Muted)
                if (local && places.isEmpty()) Print("No visible doors or objectives.", Muted)
                if (current != null) key(local, cellKey, current.id) {
                    val scope = if (local) "local_${map.cell}_" else ""
                    val noteKey = "note_${s.world}_$scope${current.name.hashCode()}"
                    var note by remember { mutableStateOf(s.device.get(noteKey).orEmpty()) }
                    Print(current.name, Amber, 15, true)
                    Print("X ${current.x.fmt()}  Y ${current.y.fmt()}")
                    if (project(current.x,current.y) == null) Print("Outside this map")
                    if (current.kind != PinKind.CUSTOM) {
                        Field("LOCAL NOTE", note) { note = it.take(500) }
                        Strip {
                            Action("SAVE NOTE") { s.device.put(noteKey, note); s.message = "Note saved on this device" }
                            if (!local && current.discovered) Confirm("TRAVEL", "Travel to ${current.name}?", s.live) {
                                s.send(Command(9, listOf(current.id)))
                            }
                        }
                    }
                }
                val matches = places.filter { it.name.contains(query, true) }
                var count by remember(query, local, cellKey) { mutableIntStateOf(20) }
                matches.take(count).forEach { place ->
                    Action(place.name + "  /  " + place.kind.name, selected = chosen == place.id) {
                        chosen = place.id
                        project(place.x,place.y)?.let { centerAt(it) }
                    }
                }
                if (matches.size > count) Action("SHOW MORE") { count += 20 }
            }
        })
    }
}

package com.falloutlondon.companion

internal data class MapPlayer(val x: Double, val y: Double, val rotation: Double?)
internal enum class PinKind { DISCOVERED, VISIBLE, CLEARED, OBJECTIVE, DOOR, CUSTOM }
internal data class Location(val id: Long, val name: String, val x: Double, val y: Double, val kind: PinKind) {
    val discovered get() = kind == PinKind.DISCOVERED || kind == PinKind.CLEARED
}

internal data class MapReadings(
    val name: String = "", val cell: String = "",
    val worldPlayer: MapPlayer? = null, val localPlayer: MapPlayer? = null,
    val worldPins: List<Location> = emptyList(), val localPins: List<Location> = emptyList(),
    val grid: LocalFrame? = null, val revision: Long = 0, val phase: MapPhase = MapPhase.READY
) {
    /** A stale interior tile cannot locate a player who has moved to a different grid. */
    fun usableTile(tile: PipboyLocalMapUpdate?): PipboyLocalMapUpdate? {
        if (tile == null || localPlayer == null) return tile
        val p = localPlayer
        return if (localPoint(tile, p.x, p.y) == null && grid?.project(p.x, p.y) != null) null else tile
    }

    companion object {
        fun read(db: PipboyDatabase): MapReadings {
            if (db.objectChildren().isEmpty()) return MapReadings()
            fun num(path: String) = db.value(path).number()?.takeIf { kotlin.math.abs(it) < 1e12 }
            fun player(layer: String): MapPlayer? {
                val base = "map.$layer.player."
                return MapPlayer(num(base+"x") ?: return null, num(base+"y") ?: return null, num(base+"rotation"))
            }
            fun corner(name: String): Pair<Double,Double>? {
                val base = "map.local.extents.$name"
                return (num(base+"x") ?: return null) to (num(base+"y") ?: return null)
            }
            fun frame(): LocalFrame? {
                val axes = LocalFrame(corner("nw") ?: return null, corner("ne") ?: return null, corner("sw") ?: return null)
                return axes.takeIf { it.project(it.nw.first, it.nw.second) != null }
            }
            fun pins(path: String, type: PinKind): List<Location> {
                val id = db.nodeId(path) ?: return emptyList()
                val rows = if (type == PinKind.CUSTOM) listOf(RowData(db,id)) else children(db,id)
                return rows.mapNotNull { row ->
                    val discovered = type == PinKind.DISCOVERED && row.flag("discovered")
                    if (!discovered && !row.flag("visible", type == PinKind.OBJECTIVE)) return@mapNotNull null
                    val kind = when {
                        type != PinKind.DISCOVERED -> type
                        !discovered -> PinKind.VISIBLE
                        row.flag("clearedstatus") -> PinKind.CLEARED
                        else -> PinKind.DISCOVERED
                    }
                    val fallback = if (kind == PinKind.CUSTOM) "Custom marker" else "${kind.name} ${row.id}"
                    val name = (row.get("name") as? PipboyValue.StringValue)?.value?.trim().orEmpty().ifEmpty { fallback }
                    Location(row.id, name, row.num("x") ?: return@mapNotNull null,
                        row.num("y") ?: return@mapNotNull null, kind)
                }
            }
            fun layer(local: Boolean): List<Location> {
                val prefix = if (local) "map.local." else "map.world."
                val places = if (local) pins(prefix+"doors", PinKind.DOOR) else pins(prefix+"locations", PinKind.DISCOVERED)
                return (places + pins(prefix+"quests", PinKind.OBJECTIVE) + pins(prefix+"custom", PinKind.CUSTOM)).distinctBy { it.id }
            }
            return MapReadings(db.mapContext.character, db.mapContext.cell, player("world"), player("local"),
                layer(false), layer(true), frame(), db.mapRevision, db.mapContext.phase)
        }
    }
}

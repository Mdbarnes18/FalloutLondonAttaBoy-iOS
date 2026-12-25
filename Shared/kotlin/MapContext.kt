package com.falloutlondon.companion

internal enum class MapPhase(val message: String?) {
    READY(null), LOADING("Loading area…"), DEAD("Waiting for respawn…")
}

/** Compare at each game update. A quick reload can end before the next frame. */
internal data class MapContext(
    val cell: String = "", val worldspace: String = "", val character: String = "",
    val localID: Long? = null, val phase: MapPhase = MapPhase.READY
) {
    companion object {
        fun read(db: PipboyDatabase): MapContext {
            fun text(path: String) = (db.value(path) as? PipboyValue.StringValue)?.value?.trim().orEmpty()
            fun flag(key: String): Boolean {
                val v = db.value("status." + key)
                return if (v is PipboyValue.Bool) v.value else (v.number() ?: 0.0) != 0.0
            }
            val zeroHealth = (db.value("playerinfo.maxhp").number() ?: 0.0) > 0 &&
                (db.value("playerinfo.currhp").number() ?: 1.0) <= 0
            val phase = when {
                flag("isplayerdead") || zeroHealth -> MapPhase.DEAD
                flag("isloading") || flag("isdataunavailable") -> MapPhase.LOADING
                else -> MapPhase.READY
            }
            return MapContext(text("map.currcell"), text("map.currworldspace"),
                text("playerinfo.playername"), db.nodeId("map.local"), phase)
        }
    }
}

internal data class LocalMapRequest(val revision: Long, val retry: Int) {
    companion object {
        fun pending(local: Boolean, live: Boolean, map: MapReadings, hasTile: Boolean, retry: Int) =
            if (local && live && map.phase == MapPhase.READY && !hasTile) LocalMapRequest(map.revision, retry) else null

        val delaysMS = listOf(300L, 1800L, 4000L)
    }
}

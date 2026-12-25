package com.falloutlondon.companion

import org.junit.Assert.*
import org.junit.Test

class MapContextTests {
    private val db = PipboyDatabase()
    private val tile = PipboyLocalMapUpdate(2, 1, 0f to 1f, 2f to 1f, 0f to 0f, byteArrayOf(1, 2))

    init {
        db.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0, listOf("Map" to 1L, "Status" to 2L, "PlayerInfo" to 3L), emptyList()),
            PipboyRecord.Object(1, listOf("CurrCell" to 4L, "CurrWorldspace" to 5L, "Local" to 6L), emptyList()),
            PipboyRecord.Object(2, listOf("IsPlayerDead" to 7L, "IsLoading" to 8L, "IsDataUnavailable" to 9L), emptyList()),
            PipboyRecord.Object(3, listOf("CurrHP" to 10L, "MaxHP" to 11L, "PlayerName" to 12L), emptyList()),
            PipboyRecord.Value(4, PipboyValue.StringValue("Market")),
            PipboyRecord.Value(5, PipboyValue.StringValue("City")),
            PipboyRecord.Value(10, PipboyValue.Float32(55f)),
            PipboyRecord.Value(11, PipboyValue.Float32(60f))
        )))
        db.apply(PipboyUpdate.LocalMap(tile))
    }

    private fun update(id: Long, value: PipboyValue) =
        db.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(id, value))))

    private fun pending(local: Boolean = true, live: Boolean = true) =
        LocalMapRequest.pending(local, live, MapReadings.read(db), db.localMap != null, 0)

    @Test fun changeAreaAndReplaceSameNamedLocalMap() {
        val revision = db.mapRevision
        update(10, PipboyValue.Float32(43f))
        assertEquals(revision, db.mapRevision)
        assertNotNull(db.localMap)
        assertNull(pending())
        update(4, PipboyValue.StringValue("Canal"))
        assertNull(db.localMap)
        assertNotNull(pending())
        assertNull(pending(local = false))
        assertNull(pending(live = false))
        db.apply(PipboyUpdate.LocalMap(tile))
        update(5, PipboyValue.StringValue("Coast"))
        assertNull(db.localMap)
        db.apply(PipboyUpdate.LocalMap(tile))
        db.apply(PipboyUpdate.Data(listOf(PipboyRecord.Object(1, listOf("Local" to 20L), listOf(6L)))))
        assertNull(db.localMap)
        assertNotNull(pending())
    }

    @Test fun deathAndReloadInSameCellBetweenFrames() {
        val original = db.mapRevision
        update(7, PipboyValue.Bool(true))
        assertEquals(MapPhase.DEAD, db.mapContext.phase)
        assertNull(db.localMap)
        assertNull(pending())
        db.apply(PipboyUpdate.LocalMap(tile))
        assertNull(db.localMap)
        update(8, PipboyValue.Bool(true))
        update(7, PipboyValue.Bool(false))
        assertEquals(MapPhase.LOADING, db.mapContext.phase)
        update(9, PipboyValue.UInt8(1))
        update(8, PipboyValue.Bool(false))
        assertNull(pending())
        update(9, PipboyValue.UInt8(0))
        assertEquals(MapPhase.READY, db.mapContext.phase)
        assertEquals("Market", db.mapContext.cell)
        assertTrue(db.mapRevision > original)
        assertEquals(db.mapRevision, pending()?.revision)
        db.apply(PipboyUpdate.LocalMap(tile))
        assertNull(pending())
        update(10, PipboyValue.Float32(0f))
        update(10, PipboyValue.Float32(45f))
        assertNotNull(pending())
    }

    @Test fun changeCharacterWithoutChangingRooms() {
        update(12, PipboyValue.StringValue("Zoë 王"))
        assertEquals("Zoë 王", MapReadings.read(db).name)
        assertNotNull(pending())
        db.apply(PipboyUpdate.LocalMap(tile))
        update(12, PipboyValue.StringValue("Morgan"))
        assertEquals("Morgan", MapReadings.read(db).name)
        assertNull(db.localMap)
    }
}

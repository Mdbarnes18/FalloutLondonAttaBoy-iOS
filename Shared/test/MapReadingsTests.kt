package com.falloutlondon.companion

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class MapReadingsTests {
    @Test fun bothWorldsAndCardMetadata() {
        for ((sample, name) in listOf("LONDON" to "Riley", "COMMONWEALTH" to "Morgan")) {
            val file = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
                .map { File(it, "Assets/Demo/$sample.txt") }.first { it.isFile }
            val payload = kotlin.io.encoding.Base64.decode(file.readText().trim())
            val db = PipboyDatabase()
            db.apply(requireNotNull(PipboyPacketDecoder.decode(3, payload)))
            val game = GameData.read(db)
            val map = game.map
            assertEquals(name, map.name)
            assertEquals("Market Hall", map.cell)
            val world = requireNotNull(map.worldPlayer)
            val local = requireNotNull(map.localPlayer)
            val grid = requireNotNull(map.grid)
            assertEquals(0.5 to 0.5, grid.project(local.x,local.y))
            assertNull(grid.project(world.x,world.y))
            assertEquals(listOf(PinKind.DISCOVERED,PinKind.VISIBLE,PinKind.CLEARED,PinKind.OBJECTIVE,PinKind.CUSTOM),
                map.worldPins.map { it.kind })
            assertEquals(2, map.worldPins.count { it.discovered })
            assertEquals(2, map.worldPins.count { it.x == world.x && it.y == world.y })
            assertEquals(listOf(PinKind.DOOR,PinKind.OBJECTIVE),map.localPins.map { it.kind })
            assertFalse(map.localPins.any { it.discovered })
            assertEquals(8, game.items.size)
            val coat = game.items.single { it.category == InventoryCategory.APPAREL }
            assertTrue(coat.equipped)
            assertEquals(3.5,coat.weight,0.00001)
            assertEquals(22,coat.value)
            assertEquals("A sturdy outfit.",coat.description)
            val tile = PipboyLocalMapUpdate(1,1,0f to 1f,1f to 1f,0f to 0f,byteArrayOf(0))
            assertNull(map.usableTile(tile))
            db.apply(PipboyUpdate.LocalMap(tile))
            db.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(requireNotNull(db.nodeId("map.currcell")),
                PipboyValue.StringValue("Outside")))))
            assertNull(db.localMap)
            db.reset()
            assertEquals(MapReadings(),GameData.read(db).map)
        }
    }

    @Test fun emptyLocationsAndDiscoveryUpdate() {
        val db = PipboyDatabase()
        db.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0, listOf("Map" to 1L), emptyList()),
            PipboyRecord.Object(1, listOf("World" to 2L), emptyList()),
            PipboyRecord.Object(2, listOf("Player" to 3L,"Locations" to 4L), emptyList()),
            PipboyRecord.Object(3, listOf("X" to 5L,"Y" to 6L), emptyList()),
            PipboyRecord.Array(4, emptyList()),
            PipboyRecord.Value(5,PipboyValue.Float32(-105f)), PipboyRecord.Value(6,PipboyValue.Float32(42f))
        )))
        assertEquals(-105.0,requireNotNull(MapReadings.read(db).worldPlayer).x,0.01)
        assertNull(MapReadings.read(db).localPlayer)
        assertTrue(MapReadings.read(db).worldPins.isEmpty())
        db.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(4, listOf("entry" to 7L),emptyList()),
            PipboyRecord.Object(7, listOf("X" to 5L,"Y" to 6L,"Discovered" to 8L),emptyList()),
            PipboyRecord.Value(8,PipboyValue.Bool(false))
        )))
        assertTrue(MapReadings.read(db).worldPins.isEmpty())
        db.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(8,PipboyValue.UInt32(1)))))
        assertEquals(listOf(7L), MapReadings.read(db).worldPins.map { it.id })
    }
}

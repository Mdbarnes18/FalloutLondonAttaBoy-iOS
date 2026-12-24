package com.falloutlondon.companion

import java.io.*
import java.net.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CompanionTests {
    @Test fun replyValidation() {
        assertEquals(Reply.INVALID, discoveryReply("{}".toByteArray()))
        assertEquals(Reply.INVALID, discoveryReply("garbage".toByteArray()))
        assertEquals(Reply.BUSY, discoveryReply("""{"IsBusy":true}""".toByteArray()))
        assertEquals(Reply.AVAILABLE, discoveryReply(("{\"MachineType\":\"PC\",\"IsBusy\":false}" + '\u0000').toByteArray()))
    }

    @Test fun loopbackDiscoverySkipsNoiseAndBusyThenReconnects() = runBlocking {
        val local = InetAddress.getByName("127.0.0.1")
        DatagramSocket(0, local).use { udp ->
            ServerSocket(0, 2, local).use { server ->
                val link = GameLink(udp.localPort, server.localPort, { setOf(local) }, 1200, 30)
                udp.soTimeout = 5000
                server.soTimeout = 5000
                var count = 0
                val states = mutableListOf<LinkStatus>()
                val game = launch(Dispatchers.IO) {
                    repeat(2) {
                        val p = DatagramPacket(ByteArray(96), 96)
                        udp.receive(p)
                        assertTrue(String(p.data, 0, p.length).contains("autodiscover"))
                        for (msg in listOf("?", """{"IsBusy":true}""", """{"MachineType":"PC","IsBusy":false}""")) {
                            val bytes = msg.toByteArray()
                            udp.send(DatagramPacket(bytes, bytes.size, p.socketAddress))
                        }
                        server.accept().use { client ->
                            client.soTimeout = 3000
                            val out = client.getOutputStream()
                            out.write(byteArrayOf(0,0,0,0,0))
                            val echo = ByteArray(5)
                            DataInputStream(client.getInputStream()).readFully(echo)
                            assertArrayEquals(ByteArray(5), echo)
                            for (b in byteArrayOf(2,0,0,0,1,123,125,6,0,0,0,3,0,7,0,0,0,1)) out.write(b.toInt())
                        }
                    }
                }
                try {
                    withTimeout(12000) {
                        link.run(null, null, { states += it }) {
                            if (it is PipboyUpdate.Data && ++count == 2) link.close()
                        }
                    }
                    game.join()
                    assertEquals(2, count)
                    assertEquals(2, states.count { it.host == "127.0.0.1" })
                    assertTrue(states.any { it.error })
                } finally { link.close() }
            }
        }
    }

    @Test fun desktopFallbackAndSilentGameKeepalive() = runBlocking {
        val local = InetAddress.getByName("127.0.0.1")
        DatagramSocket(0, local).use { silent ->
            ServerSocket(0, 1, local).use { game ->
                val link = GameLink(silent.localPort, game.localPort, { setOf(local) }, 120, 50,
                    desktop = true, idleIntervalMs = 150)
                game.soTimeout = 5000
                val server = launch(Dispatchers.IO) {
                    game.accept().use {
                        it.soTimeout = 3000
                        it.getOutputStream().write(byteArrayOf(2, 0, 0, 0, 1, 123, 125))
                        val beat = readFrame(DataInputStream(it.getInputStream()))
                        assertEquals(0, beat.first)
                        assertTrue(beat.second.isEmpty())
                        link.close()
                    }
                }
                var connected = false
                try {
                    withTimeout(7000) {
                        link.run(null, null, { if (it.host == "127.0.0.1") connected = true }, {})
                    }
                    server.join()
                    assertTrue(connected)
                } finally { link.close() }
            }
        }
    }

    @Test fun rotatedLocalMapProjection() {
        val map = PipboyLocalMapUpdate(1, 1, 100f to 100f, 100f to 300f, 50f to 100f, ByteArray(1))
        assertEquals(0.25 to 0.5, localPoint(map, 75.0, 150.0))
        assertNull(localPoint(map, -20.0, 150.0))
        assertNull(localPoint(map.copy(southWest = map.northEast), 100.0, 105.0))
    }

    @Test fun largeLoggedBatchStaysBounded() {
        val db = PipboyDatabase().apply { loggingEnabled = true }
        val children = (2L..12_001L).toList()
        db.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0, listOf("Entries" to 1L), emptyList()),
            PipboyRecord.Array(1, children)
        ) + children.map { PipboyRecord.Value(it, PipboyValue.Int32(it.toInt())) }))
        assertEquals(10_000, db.updateLog.size)
        assertTrue(db.updateLog.last().contains("Entries[11999]"))
        db.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(2, PipboyValue.Int32(5)))))
        assertEquals(10_000, db.updateLog.size)
        assertTrue(db.updateLog.last().contains("Entries[0]"))
    }

    @Test fun oneTreatmentPerEpisode() {
        val controller = MedicalController()
        val low = PlayerState(hp = 10.0, maxHp = 100.0)
        assertFalse(controller.shouldUse(low, true))
        controller.autoStimpakEnabled = true
        assertFalse(controller.shouldUse(low, false))
        assertTrue(controller.shouldUse(low, true))
        assertFalse(controller.shouldUse(low, true))
        assertFalse(controller.shouldUse(low.copy(hp = 90.0), true))
        assertTrue(controller.shouldUse(low, true))
    }

    @Test fun mixedCaseSnapshotAndWorldReset() {
        val d = PipboyDatabase()
        d.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0, listOf("Inventory" to 1L), emptyList()),
            PipboyRecord.Object(1, listOf("Mods" to 2L), emptyList()),
            PipboyRecord.Array(2, listOf(3L)),
            PipboyRecord.Object(3, listOf("Text" to 4L), emptyList()),
            PipboyRecord.Value(4, PipboyValue.StringValue("Receiver" + "X".repeat(9000)))
        )))
        val snapshot = d.snapshotJson()
        val copy = PipboyDatabase()
        assertTrue(copy.restoreSnapshot(snapshot))
        assertEquals(InventoryCategory.MODS, GameData.read(copy).items.single().category)
        val inventory = InventoryStore()
        inventory.refresh(copy)
        copy.reset()
        inventory.refresh(copy)
        assertTrue(inventory.items.isEmpty())
        assertFalse(copy.restoreSnapshot("malformed"))
    }

    @Test(expected = IOException::class)
    fun rejectsOversizeBeforeAllocation() {
        readFrame(DataInputStream(byteArrayOf(1,0,0,1,3).inputStream()))
    }
}

package com.falloutlondon.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolContractTest {
    @Test fun decodesLittleEndianBooleanRecord() {
        val payload = byteArrayOf(0) + u32(0x12345678L) + byteArrayOf(1)
        assertEquals(
            PipboyUpdate.Data(listOf(PipboyRecord.Value(0x12345678L, PipboyValue.Bool(true)))),
            PipboyPacketDecoder.decode(3, payload)
        )
    }
    @Test fun decodesCommandResponseAsUtf8() {
        assertEquals(
            PipboyUpdate.CommandResponse("""{"ok":true}"""),
            PipboyPacketDecoder.decode(6, """{"ok":true}""".toByteArray())
        )
    }
    @Test fun preservesUnknownMessageTypes() {
        val payload = byteArrayOf(4, 5, 6)
        val decoded = PipboyPacketDecoder.decode(99, payload)
        assertTrue(decoded is PipboyUpdate.Unknown)
        assertEquals(99, (decoded as PipboyUpdate.Unknown).type)
        assertTrue(payload.contentEquals(decoded.payload))
    }
    @Test fun rejectsTruncatedLocalMapHeader() {
        assertTrue(PipboyPacketDecoder.decode(4, byteArrayOf(1, 2, 3)) is PipboyUpdate.Unknown)
    }
    @Test fun rejectsTruncatedDataUpdateWithoutApplyingPrefix() {
        val validPrefix = byteArrayOf(0) + u32(7L) + byteArrayOf(1)
        val malformed = validPrefix + byteArrayOf(3, 1)
        val decoded = PipboyPacketDecoder.decode(3, malformed)
        assertTrue(decoded is PipboyUpdate.Unknown)
    }
    @Test fun preservesUndocumentedTypeNineAsUnknown() {
        val decoded = PipboyPacketDecoder.decode(3, byteArrayOf(9) + u32(7L))
        assertTrue(decoded is PipboyUpdate.Unknown)
    }
    @Test fun rejectsLocalMapWithMismatchedPixelCount() {
        val header = u32(1L) + u32(1L) + ByteArray(24)
        val decoded = PipboyPacketDecoder.decode(4, header)
        assertTrue(decoded is PipboyUpdate.Unknown)
    }
    @Test fun appliesIncrementalObjectGraphUpdatesToPaths() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("playerinfo" to 10L), emptyList()),
            PipboyRecord.Object(10L, listOf("currhp" to 11L), emptyList()),
            PipboyRecord.Value(11L, PipboyValue.Float32(87.5f))
        )))
        assertEquals(PipboyValue.Float32(87.5f), database.value("playerinfo.currhp"))
    }
    @Test fun decodesHandshakeAndBusyMessages() {
        assertEquals(PipboyUpdate.Handshake("""{"lang":"en","version":"1.11.0"}"""),
            PipboyPacketDecoder.decode(1, """{"lang":"en","version":"1.11.0"}""".toByteArray()))
        assertEquals(PipboyUpdate.Refused, PipboyPacketDecoder.decode(2, ByteArray(0)))
    }
    @Test fun decodesValidLocalMap() {
        val payload = u32(2L) + u32(2L) + ByteArray(24) + byteArrayOf(1, 2, 3, 4)
        val decoded = PipboyPacketDecoder.decode(4, payload)
        assertTrue(decoded is PipboyUpdate.LocalMap)
        val map = (decoded as PipboyUpdate.LocalMap).map
        assertEquals(2, map.width)
        assertEquals(2, map.height)
        assertTrue(byteArrayOf(1, 2, 3, 4).contentEquals(map.pixels))
    }
    @Test fun rejectsLocalMapWithZeroDimension() {
        assertTrue(PipboyPacketDecoder.decode(4, u32(0L) + u32(5L) + ByteArray(24)) is PipboyUpdate.Unknown)
    }
    @Test fun rejectsUnterminatedString() {
        val payload = byteArrayOf(6) + u32(1L) + "abc".toByteArray()
        assertTrue(PipboyPacketDecoder.decode(3, payload) is PipboyUpdate.Unknown)
    }
    @Test fun decodesObjectDeltaAdditionsAndRemovals() {
        val payload = byteArrayOf(8) + u32(0L) + u16(2) +
            u32(10L) + "playerinfo".toByteArray() + byteArrayOf(0) +
            u32(11L) + "stats".toByteArray() + byteArrayOf(0) +
            u16(1) + u32(99L)
        val decoded = PipboyPacketDecoder.decode(3, payload)
        assertEquals(
            PipboyUpdate.Data(listOf(PipboyRecord.Object(0L, listOf("playerinfo" to 10L, "stats" to 11L), listOf(99L)))),
            decoded
        )
    }
    @Test fun objectRemovalDropsKeyFromGraph() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("playerinfo" to 10L), emptyList()),
            PipboyRecord.Object(10L, listOf("currhp" to 11L), emptyList()),
            PipboyRecord.Value(11L, PipboyValue.Float32(87.5f))
        )))
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Object(10L, emptyList(), listOf(11L)))))
        assertEquals(null, database.value("playerinfo.currhp"))
    }
    @Test fun childMayBeReferencedBeforeItsValueArrives() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Object(0L, listOf("x" to 5L), emptyList()))))
        assertEquals(null, database.value("x"))
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(5L, PipboyValue.UInt32(3L)))))
        assertEquals(PipboyValue.UInt32(3L), database.value("x"))
    }
    @Test fun diagnosticExportIncludesWorldSourceAndCurrentTreeValues() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("playerinfo" to 10L), emptyList()),
            PipboyRecord.Object(10L, listOf("currhp" to 11L), emptyList()),
            PipboyRecord.Value(11L, PipboyValue.Float32(87.5f))
        )))
        val export = database.exportText("COMMONWEALTH", "LIVE SESSION")
        assertTrue(export.contains("Game world: COMMONWEALTH"))
        assertTrue(export.contains("Data source: LIVE SESSION"))
        assertTrue(export.contains("playerinfo.currhp [node=11, type=Float32"))
        assertTrue(export.contains("= 87.5"))
        assertTrue(export.contains("playerinfo [node=10, type=Object"))
        assertTrue(export.contains("Decoded value paths: 1"))
    }
    @Test fun dataUpdateLoggerCapturesNewUpdatedAndDeletedRecords() {
        val database = PipboyDatabase()
        database.loggingEnabled = true
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("playerinfo" to 10L), emptyList()),
            PipboyRecord.Object(10L, listOf("currhp" to 11L), emptyList()),
            PipboyRecord.Value(11L, PipboyValue.Float32(87.5f))
        )))
        assertTrue(database.updateLog.any { it.contains("New Record(11): playerinfo.currhp => float( 87.5 )") })
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(11L, PipboyValue.Float32(90f)))))
        assertTrue(database.updateLog.any { it.contains("Updated Record(11): playerinfo.currhp => float( 90.0 )") })
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Object(10L, emptyList(), listOf(11L)))))
        assertTrue(database.updateLog.any { it.contains("Deleted Record(11): playerinfo.currhp") })
    }

    @Test fun dataUpdateLoggerIsOptInAndCanBeCleared() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(1L, PipboyValue.Bool(true)))))
        assertTrue(database.updateLog.isEmpty())
        database.loggingEnabled = true
        database.apply(PipboyUpdate.Data(listOf(PipboyRecord.Value(1L, PipboyValue.Bool(false)))))
        assertTrue(database.updateLog.isNotEmpty())
        database.clearUpdateLog()
        assertTrue(database.updateLog.isEmpty())
    }

    @Test fun flattenedValuesStopsAtCyclicObjectReferences() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("branch" to 10L, "alias" to 10L), emptyList()),
            PipboyRecord.Object(10L, listOf("back" to 0L, "value" to 11L), emptyList()),
            PipboyRecord.Value(11L, PipboyValue.StringValue("safe"))
        )))
        val values = database.flattenedValues()
        assertEquals(PipboyValue.StringValue("safe"), values["branch.value"])
        assertEquals(PipboyValue.StringValue("safe"), values["alias.value"])
        assertEquals(2, values.size)
    }

    @Test fun autoStimpakIsDisabledByDefault() {
        assertFalse(MedicalController().autoStimpakEnabled)
    }


    @Test fun resolvesLiveGameObjectKeysWithoutCaseSensitivity() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("PlayerInfo" to 10L), emptyList()),
            PipboyRecord.Object(10L, listOf("CurrHP" to 11L, "MaxHP" to 12L), emptyList()),
            PipboyRecord.Value(11L, PipboyValue.Float32(104.56059f)),
            PipboyRecord.Value(12L, PipboyValue.Float32(109.0f))
        )))
        val player = PlayerState.from(database, PlayerState())
        assertEquals(104.56059, player.hp, 0.0001)
        assertEquals(109.0, player.maxHp, 0.0001)
        assertEquals(PipboyValue.Float32(104.56059f), database.objectValue(10L, "currhp"))
    }

    @Test fun falloutLondonInventoryFilterFlagsMatchLiveExport() {
        val database = PipboyDatabase()
        database.apply(PipboyUpdate.Data(listOf(
            PipboyRecord.Object(0L, listOf("Inventory" to 1L), emptyList()),
            PipboyRecord.Object(1L, listOf("35" to 2L), emptyList()),
            PipboyRecord.Array(2L, listOf(3L, 7L, 11L)),
            PipboyRecord.Object(3L, listOf("Text" to 4L, "filterFlag" to 5L), emptyList()),
            PipboyRecord.Value(4L, PipboyValue.StringValue("Bobby Pin")),
            PipboyRecord.Value(5L, PipboyValue.UInt32(512L)),
            PipboyRecord.Object(7L, listOf("Text" to 8L, "filterFlag" to 9L), emptyList()),
            PipboyRecord.Value(8L, PipboyValue.StringValue("Soap")),
            PipboyRecord.Value(9L, PipboyValue.UInt32(1024L)),
            PipboyRecord.Object(11L, listOf("Text" to 12L, "filterFlag" to 13L), emptyList()),
            PipboyRecord.Value(12L, PipboyValue.StringValue("Note")),
            PipboyRecord.Value(13L, PipboyValue.UInt32(640L))
        )))
        val inventory = InventoryStore()
        inventory.refresh(database)
        assertEquals(InventoryCategory.MISC, inventory.items.single { it.name == "Bobby Pin" }.category)
        assertEquals(InventoryCategory.JUNK, inventory.items.single { it.name == "Soap" }.category)
        assertEquals(InventoryCategory.MISC, inventory.items.single { it.name == "Note" }.category)
    }

    private fun u16(value: Int) = byteArrayOf(value.toByte(), (value shr 8).toByte())
    private fun u32(value: Long) = byteArrayOf(value.toByte(), (value shr 8).toByte(), (value shr 16).toByte(), (value shr 24).toByte())
}

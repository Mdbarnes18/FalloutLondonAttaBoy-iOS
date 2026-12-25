package com.falloutlondon.companion

import androidx.compose.runtime.mutableStateListOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.json.JSONArray
import org.json.JSONObject

sealed interface PipboyUpdate {
    data class Data(val records: List<PipboyRecord>) : PipboyUpdate
    data class LocalMap(val map: PipboyLocalMapUpdate) : PipboyUpdate
    data class CommandResponse(val json: String) : PipboyUpdate
    data class Handshake(val json: String) : PipboyUpdate
    data object Refused : PipboyUpdate
    data class Unknown(val type: Int, val payload: ByteArray) : PipboyUpdate
}

data class PipboyLocalMapUpdate(
    val width: Int,
    val height: Int,
    val northWest: Pair<Float, Float>,
    val northEast: Pair<Float, Float>,
    val southWest: Pair<Float, Float>,
    val pixels: ByteArray
)

sealed interface PipboyRecord {
    data class Value(val nodeId: Long, val value: PipboyValue) : PipboyRecord
    data class Array(val nodeId: Long, val children: List<Long>) : PipboyRecord
    data class Object(val nodeId: Long, val added: List<Pair<String, Long>>, val removed: List<Long>) : PipboyRecord
}

sealed interface PipboyValue {
    data object Null : PipboyValue
    data class Bool(val value: Boolean) : PipboyValue
    data class Int8(val value: Byte) : PipboyValue
    data class UInt8(val value: Int) : PipboyValue
    data class Int32(val value: Int) : PipboyValue
    data class UInt32(val value: Long) : PipboyValue
    data class Float32(val value: Float) : PipboyValue
    data class StringValue(val value: String) : PipboyValue
}

object PipboyPacketDecoder {
    fun decode(type: Int, payload: ByteArray): PipboyUpdate? = when (type) {
        1 -> PipboyUpdate.Handshake(payload.toString(Charsets.UTF_8))
        2 -> PipboyUpdate.Refused
        3 -> decodeDataUpdate(payload)?.let(PipboyUpdate::Data)
            ?: PipboyUpdate.Unknown(type, payload)
        4 -> decodeLocalMap(payload)?.let(PipboyUpdate::LocalMap)
            ?: PipboyUpdate.Unknown(type, payload)
        6 -> PipboyUpdate.CommandResponse(payload.toString(Charsets.UTF_8))
        else -> PipboyUpdate.Unknown(type, payload)
    }

    // Decode atomically: a malformed tail must never apply a valid-looking prefix.
    private fun decodeDataUpdate(bytes: ByteArray): List<PipboyRecord>? {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val records = mutableListOf<PipboyRecord>()
        fun u8() = input.readUnsignedByte()
        fun u16() = u8() or (u8() shl 8)
        fun u32() = u8().toLong() or (u8().toLong() shl 8) or (u8().toLong() shl 16) or (u8().toLong() shl 24)
        fun i32() = u32().toInt()
        fun f32() = Float.fromBits(i32()).also { require(it.isFinite()) }
        fun cstring(): String {
            val out = ByteArrayOutputStream()
            while (true) {
                val byte = u8()
                if (byte == 0) break
                out.write(byte)
            }
            return out.toByteArray().toString(Charsets.UTF_8)
        }

        return try {
            while (input.available() > 0) {
                when (val type = u8()) {
                    0 -> records += PipboyRecord.Value(u32(), PipboyValue.Bool(u8() != 0))
                    1 -> records += PipboyRecord.Value(u32(), PipboyValue.Int8(u8().toByte()))
                    2 -> records += PipboyRecord.Value(u32(), PipboyValue.UInt8(u8()))
                    3 -> records += PipboyRecord.Value(u32(), PipboyValue.Int32(i32()))
                    4 -> records += PipboyRecord.Value(u32(), PipboyValue.UInt32(u32()))
                    5 -> records += PipboyRecord.Value(u32(), PipboyValue.Float32(f32()))
                    6 -> records += PipboyRecord.Value(u32(), PipboyValue.StringValue(cstring()))
                    7 -> {
                        val id = u32()
                        records += PipboyRecord.Array(id, List(u16()) { u32() })
                    }
                    8 -> {
                        val id = u32()
                        val added = List(u16()) { u32() to cstring() }.map { it.second to it.first }
                        val removed = List(u16()) { u32() }
                        records += PipboyRecord.Object(id, added, removed)
                    }
                    // Type 9 is not in the documented 0–8 baseline. Preserve it as unknown.
                    else -> return null
                }
            }
            records
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeLocalMap(bytes: ByteArray): PipboyLocalMapUpdate? = runCatching {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(b.remaining() >= 32) { "Truncated local map header" }
        val width = b.int
        val height = b.int
        require(width in 1..4096 && height in 1..4096) { "Invalid local map dimensions" }
        val nw = b.float to b.float
        val ne = b.float to b.float
        val sw = b.float to b.float
        require(listOf(nw, ne, sw).all { it.first.isFinite() && it.second.isFinite() })
        val expectedPixels = width.toLong() * height.toLong()
        require(expectedPixels <= 16_777_216L && b.remaining().toLong() == expectedPixels) {
            "Local map pixel payload does not match dimensions"
        }
        val pixels = ByteArray(expectedPixels.toInt()).also(b::get)
        PipboyLocalMapUpdate(width, height, nw, ne, sw, pixels)
    }.getOrNull()
}

class PipboyDatabase {
    data class Node(
        val id: Long,
        var value: PipboyValue? = null,
        val objectChildren: MutableMap<String, Long> = mutableMapOf(),
        var arrayChildren: List<Long> = emptyList()
    )

    val nodes = mutableMapOf(0L to Node(0L))
    var localMap: PipboyLocalMapUpdate? = null
        private set

    internal var mapContext = MapContext()
        private set
    @Volatile internal var mapRevision = 0L
        private set

    private fun checkMapContext() {
        val next = MapContext.read(this)
        if (next == mapContext) return
        mapContext = next
        mapRevision++
        localMap = null
    }

    var loggingEnabled: Boolean = false
    val updateLog = mutableStateListOf<String>()

    private val logTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US)
    private val paths = mutableMapOf<Long, String>()
    private var pendingLog: MutableList<String>? = null

    private fun appendLog(message: String) {
        if (!loggingEnabled) return
        val pending = pendingLog
        if (pending != null) pending.add(message) else flushLog(listOf(message))
    }

    private fun flushLog(messages: List<String>) {
        if (messages.isEmpty()) return
        val stamp = logTime.format(java.util.Date())
        val lines = messages.takeLast(10_000).map { "$stamp: $it" }
        val excess = updateLog.size + lines.size - 10_000
        if (excess > 0) updateLog.subList(0, excess).clear()
        updateLog.addAll(lines)
    }

    fun logConnectionEvent(message: String) = appendLog(message)
    fun clearUpdateLog() { updateLog.clear() }

    private fun pathForNode(target: Long): String? = paths[target]

    // One traversal per diagnostics batch, including cyclic graphs.
    private fun indexPaths(id: Long, path: String, depth: Int) {
        if (depth > 64 || id in paths) return
        paths[id] = path
        val current = nodes[id] ?: return
        for ((key, child) in current.objectChildren) {
            indexPaths(child, if (id == 0L) key else "$path.$key", depth + 1)
        }
        current.arrayChildren.forEachIndexed { index, child -> indexPaths(child, "$path[$index]", depth + 1) }
    }

    private fun valueType(value: PipboyValue): String = when (value) {
        is PipboyValue.Null -> "null"
        is PipboyValue.Bool -> "bool"
        is PipboyValue.Int8 -> "int8"
        is PipboyValue.UInt8 -> "uint8"
        is PipboyValue.Int32 -> "int32"
        is PipboyValue.UInt32 -> "uint32"
        is PipboyValue.Float32 -> "float"
        is PipboyValue.StringValue -> "string"
    }

    private fun valueText(value: PipboyValue): String = when (value) {
        is PipboyValue.Null -> "null"
        is PipboyValue.Bool -> value.value.toString()
        is PipboyValue.Int8 -> value.value.toString()
        is PipboyValue.UInt8 -> value.value.toString()
        is PipboyValue.Int32 -> value.value.toString()
        is PipboyValue.UInt32 -> value.value.toString()
        is PipboyValue.Float32 -> value.value.toString()
        is PipboyValue.StringValue -> value.value.replace("\n", "\\n").replace("\r", "\\r")
    }

    fun reset() {
        appendLog("Reset game database.")
        nodes.clear()
        nodes[0L] = Node(0L)
        mapContext = MapContext()
        mapRevision++
        localMap = null
    }

    fun apply(update: PipboyUpdate) {
        when (update) {
            is PipboyUpdate.Data -> if (!loggingEnabled) update.records.forEach(::apply) else {
                val batch = mutableListOf<String>()
                pendingLog = batch
                try {
                    indexPaths(0L, "ROOT", 0)
                    update.records.forEach(::apply)
                    flushLog(batch)
                } finally {
                    pendingLog = null
                    paths.clear()
                }
            }
            is PipboyUpdate.LocalMap -> {
                if (mapContext.phase != MapPhase.READY) return
                localMap = update.map
                appendLog("Updated Local Map: ${update.map.width}x${update.map.height}")
            }
            is PipboyUpdate.CommandResponse -> appendLog("Command response received: ${update.json.take(240)}")
            is PipboyUpdate.Handshake -> appendLog("Connection handshake received.")
            is PipboyUpdate.Refused -> appendLog("Connection refused by game.")
            is PipboyUpdate.Unknown -> appendLog("Unknown packet type ${update.type} (${update.payload.size} bytes)")
        }
        if (update is PipboyUpdate.Data) checkMapContext()
    }

    private fun node(id: Long) = nodes.getOrPut(id) { Node(id) }

    private fun apply(record: PipboyRecord) {
        when (record) {
            is PipboyRecord.Value -> {
                val previous = nodes[record.nodeId]
                val action = if (previous == null) "New" else "Updated"
                val path = if (loggingEnabled) pathForNode(record.nodeId) ?: "node${record.nodeId}" else ""
                node(record.nodeId).apply { objectChildren.clear(); arrayChildren = emptyList(); value = record.value }
                if (loggingEnabled) appendLog("$action Record(${record.nodeId}): $path => ${valueType(record.value)}( ${valueText(record.value)} )")
            }
            is PipboyRecord.Array -> {
                val action = if (nodes[record.nodeId] == null) "New" else "Updated"
                val path = if (loggingEnabled) pathForNode(record.nodeId) ?: "node${record.nodeId}" else ""
                node(record.nodeId).apply { objectChildren.clear(); arrayChildren = record.children; value = null }
                if (loggingEnabled) record.children.forEachIndexed { index, child ->
                    if (child != 0L) paths[child] = "$path[$index]"
                }
                if (loggingEnabled) appendLog("$action Record(${record.nodeId}): $path => array( ${record.children.size} children )")
            }
            is PipboyRecord.Object -> {
                val n = node(record.nodeId)
                n.arrayChildren = emptyList()
                val path = if (loggingEnabled) pathForNode(record.nodeId) ?: "node${record.nodeId}" else ""
                record.removed.forEach { id ->
                    val removedPath = if (loggingEnabled) pathForNode(id) ?: "node$id" else ""
                    appendLog("Deleted Record($id): $removedPath => removed")
                    n.objectChildren.entries.removeAll { it.value == id }
                }
                record.added.forEach { (key, id) ->
                    val action = if (nodes[id] == null) "New" else "Updated"
                    n.objectChildren[key] = id
                    if (loggingEnabled && id != 0L) paths[id] = if (record.nodeId == 0L) key else "$path.$key"
                    if (loggingEnabled) appendLog("$action Record($id): $path.$key => object child")
                }
                appendLog("Updated Record(${record.nodeId}): $path => object( +${record.added.size}/-${record.removed.size} )")
                n.value = null
            }
        }
    }

    fun snapshotJson(): String {
        val root = JSONObject()
        val nodeArray = JSONArray()
        nodes.values.forEach { n ->
            val o = JSONObject().put("id", n.id)
            when (val v = n.value) {
                null -> Unit
                is PipboyValue.Null -> o.put("kind", "null")
                is PipboyValue.Bool -> o.put("kind", "bool").put("value", v.value)
                is PipboyValue.Int8 -> o.put("kind", "int8").put("value", v.value.toInt())
                is PipboyValue.UInt8 -> o.put("kind", "uint8").put("value", v.value)
                is PipboyValue.Int32 -> o.put("kind", "int32").put("value", v.value)
                is PipboyValue.UInt32 -> o.put("kind", "uint32").put("value", v.value)
                is PipboyValue.Float32 -> o.put("kind", "float32").put("value", v.value.toDouble())
                is PipboyValue.StringValue -> o.put("kind", "string").put("value", v.value)
            }
            val children = JSONObject()
            n.objectChildren.forEach { (k,id) -> children.put(k,id) }
            o.put("objectChildren", children)
            o.put("arrayChildren", JSONArray(n.arrayChildren))
            nodeArray.put(o)
        }
        root.put("nodes", nodeArray)
        localMap?.let { m ->
            root.put("localMap", JSONObject()
                .put("width", m.width).put("height", m.height)
                .put("nwX", m.northWest.first).put("nwY", m.northWest.second)
                .put("neX", m.northEast.first).put("neY", m.northEast.second)
                .put("swX", m.southWest.first).put("swY", m.southWest.second)
                .put("pixels", kotlin.io.encoding.Base64.encode(m.pixels)))
        }
        return root.toString()
    }

    fun restoreSnapshot(json: String): Boolean = runCatching {
        val root = JSONObject(json)
        reset()
        val array = root.getJSONArray("nodes")
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val n = node(o.getLong("id"))
            if (o.has("kind")) {
                n.value = when (o.getString("kind")) {
                    "bool" -> PipboyValue.Bool(o.optBoolean("value"))
                    "int8" -> PipboyValue.Int8(o.optInt("value").toByte())
                    "uint8" -> PipboyValue.UInt8(o.optInt("value"))
                    "int32" -> PipboyValue.Int32(o.optInt("value"))
                    "uint32" -> PipboyValue.UInt32(o.optLong("value"))
                    "float32" -> PipboyValue.Float32(o.optDouble("value").toFloat())
                    "string" -> PipboyValue.StringValue(o.optString("value"))
                    else -> PipboyValue.Null
                }
            }
            val children = o.optJSONObject("objectChildren")
            if (children != null) children.keys().forEach { k -> n.objectChildren[k] = children.getLong(k) }
            val ids = o.optJSONArray("arrayChildren")
            if (ids != null) n.arrayChildren = List(ids.length()) { ids.getLong(it) }
        }
        checkMapContext()
        root.optJSONObject("localMap")?.let { m ->
            localMap = PipboyLocalMapUpdate(
                m.getInt("width"), m.getInt("height"),
                m.getDouble("nwX").toFloat() to m.getDouble("nwY").toFloat(),
                m.getDouble("neX").toFloat() to m.getDouble("neY").toFloat(),
                m.getDouble("swX").toFloat() to m.getDouble("swY").toFloat(),
                kotlin.io.encoding.Base64.decode(m.getString("pixels"))
            )
        }
        localMap?.let { require(it.width in 1..4096 && it.height in 1..4096 && it.width * it.height == it.pixels.size) }
        require(objectChildren().isNotEmpty())
        true
    }.onFailure { reset() }.getOrDefault(false)

    fun value(path: String): PipboyValue? = nodeId(path)?.let { nodes[it]?.value }

    fun objectChildren(path: String = ""): Map<String, Long> {
        val id = if (path.isEmpty()) 0L else nodeId(path) ?: return emptyMap()
        return nodes[id]?.objectChildren?.toMap() ?: emptyMap()
    }

    private fun childId(id: Long, key: String): Long? =
        nodes[id]?.objectChildren?.entries
            ?.firstOrNull { (childKey, _) -> childKey.equals(key, ignoreCase = true) }
            ?.value

    fun objectValue(id: Long, key: String): PipboyValue? =
        childId(id, key)?.let { nodes[it]?.value }

    fun objectNodeId(id: Long, key: String): Long? = childId(id, key)
    fun objectChildrenAtNode(id: Long): Map<String, Long> = nodes[id]?.objectChildren?.toMap() ?: emptyMap()

    fun valueAtNode(id: Long): PipboyValue? = nodes[id]?.value
    fun arrayChildren(id: Long): List<Long> = nodes[id]?.arrayChildren.orEmpty()

    fun firstObjectPath(arrayPath: String, key: String, expected: PipboyValue): String? {
        val arrayId = nodeId(arrayPath) ?: return null
        arrayChildren(arrayId).forEachIndexed { index, childId ->
            val valueId = objectNodeId(childId, key) ?: return@forEachIndexed
            if (valueAtNode(valueId) == expected) return "$arrayPath[$index]"
        }
        return null
    }

    fun flattenedValues(prefix: String = ""): Map<String, PipboyValue> {
        val result = mutableMapOf<String, PipboyValue>()
        val activePath = mutableSetOf<Long>()
        fun walk(id: Long, path: String) {
            if (activePath.size >= 96 || !activePath.add(id)) return
            try {
                val node = nodes[id] ?: return
                node.value?.let { if (path.isNotEmpty()) result[path] = it }
                node.objectChildren.forEach { (key, child) -> walk(child, if (path.isEmpty()) key else "$path.$key") }
                node.arrayChildren.forEachIndexed { index, child -> walk(child, "$path[$index]") }
            } finally {
                activePath.remove(id)
            }
        }
        walk(0L, prefix)
        return result
    }

    fun nodeId(path: String): Long? {
        if (path.isBlank()) return 0L
        var current = 0L
        for (token in path.split(".")) {
            var key = token
            while (key.contains("[")) {
                val open = key.indexOf('[')
                val base = key.substring(0, open)
                if (base.isNotEmpty()) current = childId(current, base) ?: return null
                val close = key.indexOf(']', open)
                if (close < 0) return null
                val index = key.substring(open + 1, close).toIntOrNull() ?: return null
                current = nodes[current]?.arrayChildren?.getOrNull(index) ?: return null
                key = key.substring(close + 1)
            }
            if (key.isNotEmpty()) current = childId(current, key) ?: return null
        }
        return current
    }
}

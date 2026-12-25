package com.falloutlondon.companion

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal interface Device {
    val desktop: Boolean get() = false
    val tv: Boolean get() = false
    val hapticSupport: Boolean get() = false
    val directory: File
    fun get(key: String): String?
    fun put(key: String, value: String?)
    fun sample(world: String): String
    fun map(file: String): Texture
    fun local(map: PipboyLocalMapUpdate): ImageBitmap
    fun feedback(audio: Boolean, haptics: Boolean)
    fun export(name: String, text: String, copy: Boolean, result: (String) -> Unit)
    @Composable fun Logo(modifier: androidx.compose.ui.Modifier)
}

internal data class Texture(val image: ImageBitmap, val width: Int, val height: Int)
internal data class Station(val id: Long, val name: String, val frequency: String, val active: Boolean, val inRange: Boolean)
internal data class QuestRow(val id: Long, val title: String, val detail: String, val state: String,
                             val goals: List<String>, val args: List<Long>?)
internal data class Command(val type: Int, val args: List<Any>)
internal fun PipboyValue?.number(): Double? = when (this) {
    is PipboyValue.Float32 -> value.toDouble().takeIf { it.isFinite() }
    is PipboyValue.Int32 -> value.toDouble()
    is PipboyValue.UInt32 -> value.toDouble()
    is PipboyValue.Int8 -> value.toDouble()
    is PipboyValue.UInt8 -> value.toDouble()
    else -> null
}

internal class RowData(val db: PipboyDatabase, val id: Long) {
    fun get(key: String) = db.objectValue(id, key)
    fun text(key: String) = get(key)?.displayText()
    fun num(key: String) = get(key).number()
    fun flag(key: String, default: Boolean = false) = when (val v = get(key)) {
        is PipboyValue.Bool -> v.value
        else -> v.number()?.let { it != 0.0 } ?: default
    }
    fun rows(key: String) = children(db, db.objectNodeId(id, key))
}

internal fun children(db: PipboyDatabase, id: Long?): List<RowData> {
    if (id == null) return emptyList()
    return (db.arrayChildren(id) + db.objectChildrenAtNode(id).values).distinct().map { RowData(db, it) }
}

internal data class GameData(
    val player: PlayerState = PlayerState(), val items: List<InventoryItem> = emptyList(),
    val stations: List<Station> = emptyList(), val quests: List<QuestRow> = emptyList(),
    val map: MapReadings = MapReadings(),
    val local: PipboyLocalMapUpdate? = null, val perks: List<String> = emptyList(),
    val version: Long? = null, val stim: Command? = null, val rad: Command? = null,
    val nodes: Int = 0, val roots: List<String> = emptyList(), val caps: Int? = null
) {
    companion object {
        fun read(db: PipboyDatabase): GameData {
            fun rows(key: String) = children(db, db.nodeId(key))
            fun num(key: String) = db.value(key).number()
            val inventory = InventoryStore().apply { refresh(db) }
            val version = num("inventory.version")?.toLong()
            fun medicine(name: String): Command? {
                val source = RowData(db, db.nodeId("inventory") ?: return null)
                if (!source.flag(name + "objectidisvalid") || version == null) return null
                val item = RowData(db, source.num(name + "objectid")?.toLong() ?: return null)
                val handle = item.num("handleid")?.toLong() ?: return null
                val stack = item.rows("stackid").firstOrNull()?.let { db.valueAtNode(it.id).number()?.toLong() } ?: return null
                return Command(0, listOf(handle, stack, version))
            }
            val effects = rows("stats.activeeffects").flatMap { it.rows("effects") }
                .filter { it.flag("isactive", true) }.mapNotNull { row ->
                    val name = row.text("name") ?: return@mapNotNull null
                    val n = row.num("value") ?: return@mapNotNull name
                    "$name ${if (n > 0) "+" else ""}${n.fmt()}${if (row.flag("showaspercent")) "%" else ""}"
                }
            val perks = rows("perks").filter { it.flag("listvisible", true) }.mapNotNull { row ->
                val name = row.text("name") ?: return@mapNotNull null
                val rank = row.num("rank")?.toInt() ?: 0
                val detail = row.rows("perks").getOrNull(rank - 1)?.text("description")
                "$name · $rank/${row.text("maxrank") ?: "—"}" + (detail?.let { "\n$it" } ?: "")
            }
            val quests = rows("quests").filter { it.flag("enabled", true) || it.flag("completed") || it.flag("failed") }.map { q ->
                val goals = q.rows("objectives")
                val status = when {
                    q.flag("failed") || goals.any { it.flag("failed") } -> "FAILED"
                    q.flag("completed") || (goals.isNotEmpty() && goals.all { it.flag("completed") }) -> "COMPLETE"
                    q.flag("active") -> "ACTIVE"
                    else -> "AVAILABLE"
                }
                val ids = listOf("formid","instance","type").mapNotNull { q.num(it)?.toLong() }.takeIf { it.size == 3 }
                QuestRow(q.id, q.text("text") ?: q.text("name") ?: "Quest ${q.id}", q.text("desc").orEmpty(),
                    status, goals.map {
                        (when { it.flag("completed") -> "[+] "; it.flag("failed") -> "[×] "; else -> "[ ] " }) + it.text("text").orEmpty()
                    }, ids)
            }
            val stations = rows("radio").map { r ->
                Station(r.id, r.text("text") ?: r.text("name") ?: "Station ${r.id}",
                    r.num("frequency")?.fmt() ?: r.text("frequency") ?: "—", r.flag("active"), r.flag("inrange"))
            }
            return GameData(PlayerState.from(db, PlayerState()).copy(activeEffects = effects), inventory.items.toList(),
                stations, quests, MapReadings.read(db), db.localMap, perks,
                version, medicine("stimpak"), medicine("radaway"), db.nodes.size, db.objectChildren().keys.sorted(),
                num("playerinfo.caps")?.toInt())
        }
    }
}

internal fun Double.fmt() = String.format(java.util.Locale.US, "%.1f", this).removeSuffix(".0")

internal class Session(val device: Device, private val scope: CoroutineScope, startOffline: Boolean = false) {
    var world by mutableStateOf(if (device.get("selectedGame") == "COMMONWEALTH") "COMMONWEALTH" else "LONDON")
        private set
    var demo by mutableStateOf(startOffline || device.get("demoMode_$world").toBoolean())
        private set
    var source by mutableStateOf("STANDBY")
    var link by mutableStateOf(LinkStatus("DISCONNECTED"))
    var game by mutableStateOf(GameData())
    var message by mutableStateOf("")
    var server by mutableStateOf("")
    var automatic by mutableStateOf(device.get("autoStimpak").toBoolean())
    var threshold by mutableStateOf(device.get("autoStimpakThreshold")?.toDoubleOrNull() ?: .35)
    var scanlines by mutableStateOf(device.get("scanlines") != "false")
    var sound by mutableStateOf(device.get("sound") != "false")
    var haptics by mutableStateOf(device.get("haptics") != "false")
    var logging by mutableStateOf(false)
    var revision by mutableIntStateOf(0)
    var tab by mutableStateOf(MainTab.STAT)
    var settings by mutableStateOf(false)
    var active by mutableStateOf(true)
    var retry by mutableIntStateOf(0)
    var manual by mutableStateOf<String?>(null)
    var preferred by mutableStateOf(device.get("host_$world").orEmpty())
    private var network: GameLink? = null
    private val lock = Mutex()
    var db by mutableStateOf(PipboyDatabase())
        private set
    @Volatile private var requestedMapRevision: Long? = null
    @Volatile private var epoch = 0
    @Volatile private var cacheGeneration = 0
    val live get() = !demo && link.host != null && source == "LIVE DATA" && active
    val canRead get() = game.roots.isNotEmpty()
    private fun cache(name: String) = File(device.directory, "world-$name.json")

    fun restart(host: String? = null, enabled: Boolean = true) {
        stop()
        active = enabled
        manual = host
        message = ""
        server = ""
        game = GameData()
        db = PipboyDatabase()
        source = if (demo) "DEMO" else "STANDBY"
        link = LinkStatus(if (demo) "OFFLINE" else "DISCONNECTED")
        retry++
    }

    fun changeWorld(name: String) {
        if (world == name) return
        world = name
        device.put("selectedGame", name)
        preferred = device.get("host_$name").orEmpty()
        demo = device.get("demoMode_$name").toBoolean()
        restart()
    }

    fun changeDemo(value: Boolean) {
        demo = value
        device.put("demoMode_$world", value.toString())
        restart()
    }

    fun stop() {
        epoch++
        requestedMapRevision = null
        network?.close()
        network = null
    }

    fun start() {
        val id = ++epoch
        val name = world
        val file = cache(name)
        val data = db
        val medical = MedicalController()
        if (demo) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    val offline = PipboyDatabase()
                    val cached = runCatching {
                        val json = if (file.isFile) file.readText() else device.get("cache_$name") ?: ""
                        offline.restoreSnapshot(json)
                    }.getOrDefault(false)
                    if (!cached) {
                        val payload = kotlin.io.encoding.Base64.decode(device.sample(name).trim())
                        offline.apply(PipboyPacketDecoder.decode(3, payload) ?: error("Invalid demo"))
                    }
                    Triple(offline, GameData.read(offline), cached)
                }
                if (id != epoch) return@launch
                db = result.first
                game = result.second
                source = if (result.third) "CACHED" else "DEMO"
                link = LinkStatus("OFFLINE · READ ONLY")
                revision++
            }
            return
        }
        if (!active) return
        val client = GameLink(desktop = device.desktop)
        network = client
        var lastSave = 0L
        val target = manual
        val saved = preferred
        val ui = scope.coroutineContext.minusKey(Job)
        scope.launch {
            client.run(target, saved, status = { state ->
                withContext(ui) {
                    if (epoch != id) return@withContext
                    link = state
                    requestedMapRevision = null
                    source = "STANDBY"
                    val reset = state.host != null || game.nodes > 0
                    lock.withLock {
                        if (reset) data.reset()
                        data.logConnectionEvent(state.label)
                    }
                    if (reset) {
                        game = GameData()
                        revision++
                        server = ""
                    }
                }
            }, update = { update ->
                if (epoch != id) return@run
                if (update is PipboyUpdate.CommandResponse || update is PipboyUpdate.Handshake) {
                    withContext(ui) {
                        if (epoch != id) return@withContext
                        if (update is PipboyUpdate.CommandResponse) message = commandReply(update.json)
                        if (update is PipboyUpdate.Handshake) {
                            val metadata = runCatching { JSONObject(update.json.trimEnd('\u0000')) }.getOrNull()
                            server = listOfNotNull(metadata?.optString("version"), metadata?.optString("lang")).joinToString(" ")
                        }
                    }
                } else if (update is PipboyUpdate.Data || update is PipboyUpdate.LocalMap) {
                    val view = lock.withLock {
                        // Type 4 doesn't identify its request. Ignore a late reply until
                        // we've asked for the current area on this connection.
                        if (update is PipboyUpdate.LocalMap && requestedMapRevision != data.mapRevision) return@run
                        val previous = data.mapRevision
                        data.loggingEnabled = logging
                        data.apply(update)
                        if (previous != data.mapRevision) lastSave = 0L
                        GameData.read(data)
                    }
                    if (view.roots.isEmpty()) return@run
                    withContext(ui) {
                        if (epoch != id) return@withContext
                        link.host?.let { if (it != preferred) { preferred = it; device.put("host_$name", it) } }
                        game = view
                        source = "LIVE DATA"
                        revision++
                        if (view.map.phase != MapPhase.READY) return@withContext
                        medical.autoStimpakEnabled = automatic
                        medical.threshold = threshold
                        if (medical.shouldUse(view.player, view.stim != null)) view.stim?.let(::send)
                    }
                    if (view.map.phase != MapPhase.READY) return@run
                    val now = System.nanoTime()
                    if (id == epoch && (lastSave == 0L || now - lastSave >= 10_000_000_000L)) {
                        lastSave = now
                        val generation = cacheGeneration
                        val success = runCatching {
                            lock.withLock {
                                file.parentFile?.mkdirs()
                                val temp = File.createTempFile("snapshot", ".tmp", file.parentFile)
                                try {
                                    temp.writeText(data.snapshotJson())
                                    if (epoch == id && generation == cacheGeneration) check(temp.renameTo(file))
                                } finally { temp.delete() }
                            }
                        }.isSuccess
                        if (!success) withContext(ui) { if (id == epoch) message = "Could not save offline data" }
                    }
                } else if (update is PipboyUpdate.Unknown) withContext(ui) {
                    if (id == epoch) message = "Ignored unsupported packet ${update.type}"
                }
            })
        }
    }

    fun clearCache() {
        cacheGeneration++
        val name = world
        scope.launch {
            val ok = withContext(Dispatchers.IO) { lock.withLock {
                device.put("cache_$name", null)
                val f = cache(name)
                !f.exists() || f.delete()
            } }
            if (world == name) {
                if (demo) restart()
                message = if (ok) "Removed saved snapshot" else "Could not remove snapshot"
            }
        }
    }

    fun requestLocalMap(revision: Long, manualRequest: Boolean = false) {
        if (!live || settings || tab != MainTab.MAP || game.map.phase != MapPhase.READY ||
            db.mapRevision != revision || game.map.revision != revision) return
        requestedMapRevision = revision
        val id = epoch
        network?.send(scope, 13, emptyList()) {
            if (manualRequest && id == epoch && db.mapRevision == revision) message = it
        }
    }

    fun send(command: Command) {
        if (!live) return
        val id = epoch
        network?.send(scope, command.type, command.args) { if (id == epoch) message = it }
    }

    fun feedback() = device.feedback(sound, haptics)

    fun clearLog() {
        val data = db
        scope.launch { lock.withLock { data.clearUpdateLog() } }
    }

    suspend fun browse(): List<Pair<String, String>> = withContext(Dispatchers.Default) {
        lock.withLock { db.flattenedValues().map { it.key to it.value.displayText() }.sortedBy { it.first } }
    }

    fun export(copy: Boolean, log: Boolean) {
        val id = epoch
        val name = world
        val origin = source
        val data = db
        scope.launch {
            val text = withContext(Dispatchers.Default) {
                lock.withLock { if (log) data.updateLog.joinToString("\n") else data.exportText(name, origin) }
            }
            if (id != epoch) return@launch
            device.export("Fallout-Companion-$name-${if (log) "Log" else "Data"}.txt", text, copy) { message = it }
        }
    }
}

internal fun commandReply(raw: String): String {
    val json = runCatching { JSONObject(raw.trimEnd('\u0000')) }.getOrNull() ?: return "Game replied"
    return when {
        json.has("error") -> "Game error · " + json.optString("error")
        json.has("message") -> json.optString("message")
        json.opt("success") == false || json.opt("allowed") == false -> "Game declined the request"
        json.opt("success") == true -> "Confirmed by game"
        else -> "Game replied · check current state"
    }
}

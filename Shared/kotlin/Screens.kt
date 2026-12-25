package com.falloutlondon.companion

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
private fun Meter(title: String, value: Double, max: Double, critical: Boolean = false) {
    val fraction = if (max > 0) (value/max).coerceIn(0.0,1.0).toFloat() else 0f
    Row(Modifier.fillMaxWidth()) {
        Print(title, Pale, 12, true, Modifier.weight(1f))
        Print(if (max > 0) "${value.fmt()} / ${max.fmt()}" else "—", Pale, 12, true)
    }
    Box(Modifier.fillMaxWidth().height(7.dp).background(Night)) {
        Spacer(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(if (critical) Danger else Amber))
    }
}

@Composable
internal fun Status(s: Session) {
    val g = s.game
    val p = g.player
    Page("STAT", if (g.map.name.isBlank()) "PLAYER STATUS" else "PLAYER STATUS  /  " + g.map.name) {
        if (!s.canRead) {
            PairLayout({ Connection(s) }, {
                Block("STANDBY") {
                    Print("Open a save to see your character. Maps are available offline.")
                    Strip {
                        Action("DEMO / SAVED DATA") { s.changeDemo(true) }
                        Action("OPEN MAP") { s.tab = MainTab.MAP }
                    }
                }
            })
        } else PairLayout({
            Block("VITAL SIGNS") {
                Meter("HEALTH", p.hp, p.maxHp, p.hp < p.maxHp * .3)
                Meter("ACTION POINTS", p.ap, p.maxAp)
                Meter("RADIATION", p.radiation, 100.0, p.radiation >= 40)
                Meter("CARRY WEIGHT", p.carryWeight, p.maxWeight, p.carryWeight > p.maxWeight)
                Meter("XP · LEVEL ${p.level}", (p.xpProgress * 100).toInt().toDouble(), 100.0)
                Print("PERK POINTS ${p.perkPoints}   /   CAPS ${g.caps ?: "—"}", Amber, 13, true)
            }
            Block("S.P.E.C.I.A.L.") {
                Row(Modifier.fillMaxWidth()) {
                    listOf("STR","PER","END","CHA","INT","AGI","LCK").forEachIndexed { index, name ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Print(name, Muted, 11)
                            Print(p.special[index].toString(), Pale, 20, true)
                        }
                    }
                }
            }
            Block("ACTIVE EFFECTS") {
                p.activeEffects.ifEmpty { listOf("No effects reported") }.forEach { Print(it) }
            }
        }, {
            Block("LIMB CONDITION") {
                if (p.limbConditions.isEmpty()) Print("No limb data received", Muted)
                p.limbConditions.forEach { (label, v) -> Meter(label, (v * 100).toDouble(), 100.0, v < .4) }
            }
            Medical(s)
            Block("PERKS · ${g.perks.size}") { g.perks.ifEmpty { listOf("No perks reported") }.forEach { Print(it) } }
        })
    }
}

@Composable
private fun Rows(title: String, header: @Composable ColumnScope.() -> Unit, items: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Print(title, Amber, 24, true)
                header()
            }
        }
        items()
    }
}

@Composable
internal fun Items(s: Session) {
    val g = s.game
    var category by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<String?>(null) }
    var slot by remember { mutableIntStateOf(0) }
    val filtered = remember(g.items, category, query) {
        g.items.filter { row -> row.name.contains(query.trim(), true) && when (category) {
            "ALL" -> true
            "EQUIPPED" -> row.equipped
            "FAVORITES" -> row.favoriteSlot != null
            "LEGENDARY" -> row.legendary
            "DOCTOR'S BAG" -> row.category == InventoryCategory.AID
            else -> row.category.label == category
        } }
    }
    Rows("ITEMS", {
        Print("WEIGHT ${g.player.carryWeight.fmt()}/${g.player.maxWeight.fmt()}  ·  ${filtered.size} ITEMS", Muted)
        val equipment = g.items.filter { it.equipped }
        if (equipment.isNotEmpty()) Print("EQUIPPED  " + equipment.joinToString { it.name })
        Field("SEARCH ITEMS", query) { query = it }
        Strip {
            (listOf("ALL") + InventoryCategory.entries.map { it.label } + listOf("EQUIPPED","FAVORITES","LEGENDARY","DOCTOR'S BAG")).forEach {
                Action(it, selected = it == category) { category = it; selected = null }
            }
        }
        if (category == "DOCTOR'S BAG") Medical(s)
        if (filtered.isEmpty()) Print(if (s.canRead) "No matching items" else "Waiting for inventory data")
    }) {
        items(filtered, key = { it.id }) { item ->
            Column(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                val badges = listOfNotNull(if (item.equipped) "EQ" else null, item.favoriteSlot?.let { "★${it + 1}" },
                    if (item.legendary) "LEGENDARY" else null).joinToString(" ")
                Action("${item.name} ×${item.count}  $badges", selected = selected == item.id) {
                    selected = if (selected == item.id) null else item.id
                }
                Print("${item.category.label} · WT ${item.weight.fmt()} · VALUE ${item.value}", Muted, 12)
                if (selected == item.id) {
                    item.description?.let { Print(it) }
                    val details = listOfNotNull(item.damage?.let { "DMG ${it.fmt()}" }, item.armor?.let { "ARM ${it.fmt()}" },
                        item.radiationResistance?.let { "RAD ${it.fmt()}" }, item.energyResistance?.let { "ENERGY ${it.fmt()}" })
                    if (details.isNotEmpty()) Print(details.joinToString(" · "))
                    val handle = item.handleId
                    val stack = item.stackIds.firstOrNull()
                    val version = g.version
                    if (s.live && handle != null && stack != null && version != null) {
                        Strip {
                            Confirm("USE / EQUIP", "Use ${item.name} in the game?", true) { s.send(Command(0, listOf(handle, stack, version))) }
                            Confirm("DROP 1", "Drop one ${item.name}?", item.count > 0) { s.send(Command(1, listOf(handle, 1, version, item.stackIds))) }
                        }
                        Strip {
                            Action("−", slot > 0) { slot-- }
                            Print("SLOT ${slot + 1}")
                            Action("+", slot < 11) { slot++ }
                            Confirm("FAVORITE", "Assign ${item.name} to slot ${slot + 1}?", true) {
                                s.send(Command(2, listOf(handle, item.stackIds, slot, version)))
                            }
                        }
                    } else Print("Read only · live item IDs required", Muted)
                }
            }
        }
    }
}

@Composable
internal fun Radio(s: Session) {
    val stations = s.game.stations
    val station = stations.firstOrNull { it.active }
    Page("RADIO", "IN-GAME RADIO CONTROL") {
        PairLayout({
            Block("TUNER") {
                Print(station?.frequency ?: "—", Pale, 40, true)
                Print(station?.name?.uppercase() ?: "NO ACTIVE STATION", Amber, 16, true)
                Print("Audio and volume are controlled by the game.", Muted)
            }
        }, {
            Block("STATIONS · ${stations.size}") {
                if (stations.isEmpty()) Print(if (!s.canRead) "Waiting for a game connection" else "No stations received")
                stations.forEach { r ->
                    Action("${r.frequency}   ${r.name}   " + when { r.active -> "ON"; r.inRange -> "TUNE"; else -> "OUT OF RANGE" },
                        s.live && (r.active || r.inRange), r.active) { s.send(Command(12, listOf(r.id))) }
                }
            }
        })
    }
}

@Composable
internal fun Quests(s: Session) {
    var filter by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    val quests = s.game.quests.filter { (filter == "ALL" || it.state == filter) && it.title.contains(query, true) }
    Rows("QUESTS", {
        Field("SEARCH QUESTS", query) { query = it }
        Strip { listOf("ALL", "ACTIVE", "AVAILABLE", "COMPLETE", "FAILED").forEach { Action(it, selected = it == filter) { filter = it } } }
        if (quests.isEmpty()) Print(if (s.canRead) "No matching quests" else "Waiting for quests")
    }) {
        items(quests, key = { it.id }) { q ->
            Block("${q.state}  /  ${q.title}") {
                if (q.detail.isNotBlank()) Print(q.detail)
                q.goals.forEach { Print(it, Muted) }
                Strip {
                    Action(if (q.state == "ACTIVE") "UNTRACK" else "TRACK",
                        s.live && q.args != null && q.state in listOf("ACTIVE","AVAILABLE")) {
                        q.args?.let { s.send(Command(5, it)) }
                    }
                    Action("OPEN MAP") { s.tab = MainTab.MAP }
                }
            }
        }
    }
}

@Composable
internal fun DataBrowser(s: Session) {
    var query by remember { mutableStateOf("") }
    var segment by remember { mutableStateOf("") }
    var log by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) }
    LaunchedEffect(s.db, log) {
        var previous = -1
        while (!log) {
            val revision = s.revision
            if (revision != previous) { entries = s.browse(); previous = revision }
            delay(900)
        }
    }
    val logs = if (log) s.db.updateLog.toList() else emptyList()
    val results = remember(entries, query, segment, log, logs) {
        if (log) logs.asReversed().filter { it.contains(query, true) }.map { "" to it }
        else entries.filter { (segment.isEmpty() || it.first.substringBefore('.').substringBefore('[') == segment) &&
            (it.first.contains(query, true) || it.second.contains(query, true)) }
    }
    Rows("DATA", {
        Print("${s.game.nodes} NODES  /  ${results.size} MATCHES", Muted)
        Strip {
            Action("DATABASE", selected = !log) { log = false }
            Action("UPDATE LOG", selected = log) { log = true }
            Action("COPY ALL", if (log) logs.isNotEmpty() else s.canRead) { s.export(true, log) }
            Action("SAVE TXT", if (log) logs.isNotEmpty() else s.canRead) { s.export(false, log) }
        }
        Print("Full exports may include private save, character and quest data. Review before sharing.", Muted, 12)
        if (log) {
            Toggle("RECORD UPDATES", s.logging) { s.logging = it }
            Action("CLEAR LOG") { s.clearLog() }
        } else Strip {
            Action("ALL", selected = segment.isBlank()) { segment = "" }
            s.game.roots.forEach { root -> Action(root.uppercase(), selected = segment == root) { segment = root } }
        }
        Field("SEARCH PATH OR VALUE", query) { query = it }
        if (results.isEmpty()) Print(if (log) "No matching updates" else "No matching values")
    }) {
        items(results) { (path, value) ->
            Column(Modifier.fillMaxWidth().background(Panel).padding(10.dp)) {
                if (path.isNotEmpty()) Print(path, Amber, 12, true)
                Print(value)
            }
        }
    }
}

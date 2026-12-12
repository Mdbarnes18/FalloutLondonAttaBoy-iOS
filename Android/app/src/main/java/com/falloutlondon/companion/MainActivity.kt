package com.falloutlondon.companion

import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Phosphor = Color(0xFFFFB03D)
private val ScreenBlack = Color(0xFF020A04)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContext = applicationContext
        setContent { FalloutLondonApp() }
    }
}

@Composable
fun FalloutLondonApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connection = remember { PipboyConnection() }
    val db = remember { PipboyDatabase() }
    val inventory = remember { InventoryStore() }
    val medical = remember { MedicalController() }

    var player by remember { mutableStateOf(PlayerState()) }
    var selectedTab by remember { mutableStateOf(MainTab.STAT) }
    var selectedCategory by remember { mutableStateOf(InventoryCategory.WEAPONS) }
    var boot by remember { mutableStateOf("OFF") }
    var connectionState by remember { mutableStateOf("DISCONNECTED") }
    var selectedGame by remember { mutableStateOf(loadSelectedGame()) }
    var demoMode by remember { mutableStateOf(loadDemoMode(selectedGame)) }
    var autoStimpak by remember { mutableStateOf(loadAutoStimpak()) }
    var stimpakThreshold by remember { mutableStateOf(loadAutoStimpakThreshold()) }
    var showingSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (demoMode) {
            loadCachedDatabase(db, selectedGame)
            player = PlayerState.from(db, player)
            inventory.refresh(db)
        }
        connection.onState = { state ->
            scope.launch {
                connectionState = state
                when {
                    state == "CONNECTED" -> db.logConnectionEvent("New connection established.")
                    state.startsWith("FAILED") -> db.logConnectionEvent("Connection Error: " + state.removePrefix("FAILED: "))
                    state == "DISCONNECTED" -> db.logConnectionEvent("Connection Lost.")
                }
                if (state == "CONNECTED" && !demoMode) {
                    // A new TCP session starts a fresh live database stream.
                    // Drop stale values from the previous session before applying
                    // the first live update.
                    db.reset()
                    player = PlayerState()
                    inventory.refresh(db)
                }
            }
        }
        connection.onUpdate = { update ->
            scope.launch {
                db.apply(update)
                saveCachedDatabase(db, selectedGame)
                player = PlayerState.from(db, player)
                inventory.category = selectedCategory
                inventory.refresh(db)
                medical.consume(player, db, connection)
            }
        }

        delay(450)
        boot = "ATTA-BOY\nPOSITIONING..."
        delay(700)
        boot = "DISPLAY INITIALIZING..."
        delay(650)
        boot = "ATTA-BOY SYSTEM\nINITIALIZING"
        delay(900)
        boot = "SYSTEM CHECK ........ OK\nMEMORY ............. OK\nLINK ............... OK"
        delay(750)
        boot = "SYSTEM READY\n\nWITH THANKS TO TEAM FOLON"
        delay(1400)
        boot = "READY"

        scope.launch {
            runCatching { if (!demoMode) connection.discoverAndConnect() }
                .onFailure { connectionState = "FAILED: " + (it.message ?: "DISCOVERY ERROR") }
        }
    }

    if (boot != "READY") {
        BootScreen(boot)
        return
    }

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black)
            .padding(10.dp)
    ) {
        AttaBoyShell {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text((if (selectedGame == "COMMONWEALTH") "COMMONWEALTH" else "FOLON") + " // ATTA-BOY", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    PackAssetIcon(if (selectedGame == "COMMONWEALTH") "world_commonwealth" else "world_london", Modifier.size(18.dp), "Selected game world")
                    Text(if (showingSettings) "MAIN" else "SETTINGS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                        modifier = Modifier.clickable { playPackSound(context, "button_confirm"); showingSettings = !showingSettings }.padding(5.dp))
                }
                ConnectionStatusBanner(connectionState, demoMode)
                CrtFrame {
                    if (showingSettings) {
                        SettingsPanel(
                            demoMode = demoMode, autoStimpak = autoStimpak, threshold = stimpakThreshold, connectionState = connectionState, selectedGame = selectedGame,
                            onSelectedGame = { game ->
                                if (selectedGame != game) {
                                    selectedGame = game; saveSelectedGame(game)
                                    demoMode = loadDemoMode(game)
                                    scope.launch {
                                        connection.disconnect()
                                        db.reset()
                                        player = PlayerState()
                                        if (demoMode) loadCachedDatabase(db, selectedGame)
                                        player = PlayerState.from(db, player)
                                        inventory.refresh(db)
                                        if (!demoMode) runCatching { connection.discoverAndConnect() }
                                    }
                                }
                            },
                            onDemoMode = { enabled ->
                                demoMode = enabled; saveDemoMode(enabled, selectedGame)
                                if (enabled) { scope.launch { connection.disconnect() }; db.reset(); loadCachedDatabase(db, selectedGame); player = PlayerState.from(db, player); inventory.refresh(db) }
                                else scope.launch { runCatching { connection.discoverAndConnect() } }
                            },
                            onAutoStimpak = { enabled -> autoStimpak = enabled; medical.autoStimpakEnabled = enabled; saveAutoStimpak(enabled) },
                            onThreshold = { value -> stimpakThreshold = value; medical.threshold = value; saveAutoStimpakThreshold(value) },
                            onReconnect = { scope.launch { connection.disconnect(); if (!demoMode) runCatching { connection.discoverAndConnect() } } },
                            onConnectHost = { host -> if (!demoMode) scope.launch { connection.disconnect(); runCatching { connection.connect(host) } } },
                            onClearCache = { clearCachedDatabase(selectedGame); db.reset(); player = PlayerState(); inventory.refresh(db) }
                        )
                    } else when (selectedTab) {
                        MainTab.STAT -> StatusScreen(player, medical, db, connection, scope, autoStimpak, stimpakThreshold,
                            onAutoStimpakChanged = { enabled ->
                                autoStimpak = enabled
                                saveAutoStimpak(enabled)
                            },
                            onThresholdChanged = { value ->
                                stimpakThreshold = value
                                saveAutoStimpakThreshold(value)
                            }
                        )
                        MainTab.INV -> InventoryScreen(
                            store = inventory,
                            category = selectedCategory,
                            onCategory = {
                                selectedCategory = it
                                inventory.category = it
                                inventory.refresh(db)
                            }
                        )
                        MainTab.DATA -> DataScreen(db, connection, scope, demoMode, selectedGame) { enabled ->
                            demoMode = enabled
                            saveDemoMode(enabled, selectedGame)
                            if (enabled) {
                                scope.launch { connection.disconnect() }
                                db.reset()
                                loadCachedDatabase(db, selectedGame)
                                player = PlayerState.from(db, player)
                                inventory.refresh(db)
                            } else {
                                scope.launch { runCatching { connection.discoverAndConnect() } }
                            }
                        }
                        MainTab.MAP -> MapScreen(db, connection, scope, selectedGame)
                        MainTab.RADIO -> RadioPanel(db, connection, scope)
                        MainTab.QUESTS -> QuestScreen(db, connection, scope, demoMode)
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MainTab.entries.forEach { tab ->
                        val iconName = when (tab) {
                            MainTab.STAT -> "nav_stat"
                            MainTab.INV -> "nav_inventory"
                            MainTab.DATA -> "nav_data"
                            MainTab.MAP -> "nav_map"
                            MainTab.RADIO -> "nav_radio"
                            MainTab.QUESTS -> "nav_data"
                        }
                        Column(
                            Modifier.weight(1f).clickable { playPackSound(context, "menu_navigate"); showingSettings = false; selectedTab = tab },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PackAssetIcon(iconName, Modifier.size(18.dp), tab.label)
                            Text(tab.label, color = if (selectedTab == tab) Phosphor else Color.Gray,
                                fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                        }
                    }
                }

                Text(
                    text = if (demoMode) "DEMO CACHE" else connectionState,
                    color = Phosphor.copy(alpha = .5f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    modifier = Modifier.align(Alignment.End).padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
fun SettingsPanel(
    demoMode: Boolean, autoStimpak: Boolean, threshold: Double, connectionState: String, selectedGame: String,
    onSelectedGame: (String) -> Unit, onDemoMode: (Boolean) -> Unit, onAutoStimpak: (Boolean) -> Unit, onThreshold: (Double) -> Unit,
    onReconnect: () -> Unit, onConnectHost: (String) -> Unit, onClearCache: () -> Unit
) {
    var manualHost by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("SETTINGS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
        Text("GAME WORLD", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("LONDON", "COMMONWEALTH").forEach { game ->
                Text(game, color = if (selectedGame == game) Color.Black else Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                    modifier = Modifier.background(if (selectedGame == game) Phosphor else Color.Transparent).border(1.dp, Phosphor.copy(alpha = .4f)).clickable { onSelectedGame(game) }.padding(7.dp))
            }
        }
        Text("Switching worlds resets the live session and cached database before reconnecting.", color = Phosphor.copy(alpha = .55f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Text("CONNECTION", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text(connectionState, color = Phosphor.copy(alpha = .75f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        Text("RECONNECT", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp,
            modifier = Modifier.border(1.dp, Phosphor.copy(alpha = .35f)).clickable { onReconnect() }.padding(6.dp))
        TextField(value = manualHost, onValueChange = { manualHost = it }, label = { Text("GAME PC IP ADDRESS") }, singleLine = true)
        Text("CONNECT TO PC", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp,
            modifier = Modifier.border(1.dp, Phosphor.copy(alpha = .35f)).clickable { if (manualHost.isNotBlank()) onConnectHost(manualHost.trim()) }.padding(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("DEMO / CACHED DATA", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            Spacer(Modifier.weight(1f)); Switch(checked = demoMode, onCheckedChange = onDemoMode)
        }
        Text("DISPLAY & FEEDBACK", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text("CRT SCANLINES / AUDIO / HAPTICS", color = Phosphor.copy(alpha = .7f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        Text("Interface sound effects are enabled. Haptic feedback is not currently implemented on this platform.", color = Phosphor.copy(alpha = .55f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Text("MEDICAL", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AUTO-STIMPAK", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            Spacer(Modifier.weight(1f)); Switch(checked = autoStimpak, onCheckedChange = onAutoStimpak)
        }
        Text("AUTO-STIMPAK THRESHOLD " + (threshold * 100).toInt() + "%", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        Slider(value = threshold.toFloat(), onValueChange = { onThreshold(it.toDouble()) }, valueRange = 0.10f..0.90f, steps = 15)
        Text("DATA MANAGEMENT", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text("CLEAR CACHED DATABASE", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp,
            modifier = Modifier.border(1.dp, Phosphor.copy(alpha = .35f)).clickable { onClearCache() }.padding(6.dp))
        Text("Cache clearing removes the local snapshot only; it does not alter game data.", color = Phosphor.copy(alpha = .55f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Text("DATABASE BROWSER / EXPORT AVAILABLE FROM DATA", color = Phosphor.copy(alpha = .65f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
    }
}

@Composable
fun ConnectionStatusBanner(state: String, demoMode: Boolean) {
    val label = when {
        demoMode -> "DEMO CACHE"
        state == "CONNECTED" -> "LINK ONLINE"
        state.startsWith("FAILED") -> "LINK ERROR"
        state == "RECONNECTING" -> "RECONNECTING"
        state == "CONNECTING" -> "CONNECTING"
        state == "DISCOVERING" -> "DISCOVERING"
        else -> "LINK OFFLINE"
    }
    Text(
        label,
        color = if (state.startsWith("FAILED")) Color(0xFFFFB000) else Phosphor.copy(alpha = .75f),
        fontFamily = FontFamily.Monospace,
        fontSize = 8.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun BootScreen(text: String) {
    Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Phosphor,
            fontFamily = FontFamily.Monospace,
            fontSize = 18.sp
        )
    }
}

@Composable
fun AttaBoyShell(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .padding(6.dp)
            .background(Color.Black, RoundedCornerShape(24.dp))
            .border(2.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(24.dp))
            .padding(22.dp)
    ) {
        content()
    }
}

@Composable
fun CrtFrame(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(1.45f)
            .background(ScreenBlack, RoundedCornerShape(18.dp))
            .border(1.dp, Phosphor.copy(alpha = .28f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        content()
        Column(Modifier.fillMaxSize()) {
            repeat(120) {
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.fillMaxWidth()
                        .height(1.dp)
                        .background(Phosphor.copy(alpha = .025f))
                )
            }
        }
    }
}

@Composable
fun StatusScreen(
    player: PlayerState,
    medical: MedicalController,
    db: PipboyDatabase,
    connection: PipboyConnection,
    scope: kotlinx.coroutines.CoroutineScope,
    autoStimpak: Boolean,
    threshold: Double,
    onAutoStimpakChanged: (Boolean) -> Unit,
    onThresholdChanged: (Double) -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("STAT", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
        Gauge("HP", player.hp, player.maxHp)
        Gauge("AP", player.ap, player.maxAp)
        Text("RAD  " + format1(player.radiation) + "   " + if (player.radiation >= 80) "CRITICAL" else if (player.radiation >= 40) "ELEVATED" else "NOMINAL", color = Phosphor, fontFamily = FontFamily.Monospace)
        Text("ACTIVE EFFECTS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        if (player.activeEffects.isEmpty()) Text("NO ACTIVE EFFECTS RECEIVED", color = Phosphor.copy(alpha = .55f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Text("WT   " + format1(player.carryWeight) + " / " + format1(player.maxWeight), color = Phosphor, fontFamily = FontFamily.Monospace)
        Text("XP   " + format1(player.xpProgress * 100.0) + "%", color = Phosphor, fontFamily = FontFamily.Monospace)
        Text("LEVEL " + player.level + "   PERKS " + player.perkPoints, color = Phosphor, fontFamily = FontFamily.Monospace)
        Text(if (player.perkPoints > 0) "PERK SELECTION AVAILABLE" else "NO LEVEL-UP AVAILABLE", color = Phosphor.copy(alpha = .7f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Text("CHARACTER REACTION  " + if (player.maxHp > 0 && player.hp / player.maxHp <= .2) "CRITICAL" else if (player.maxHp > 0 && player.hp / player.maxHp <= .5) "WARNING" else "NORMAL", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Text("SPECIAL   " + player.special.joinToString(" "), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        Text("MEDICAL", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clickable { playPackSound(context, "button_confirm"); scope.launch { medical.useStimpak(db, connection) } }.border(1.dp, Phosphor.copy(alpha=.35f)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PackAssetIcon("med_stimpak", Modifier.size(20.dp), "Stimpak")
                Text("STIMPAK", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
            Row(Modifier.clickable { playPackSound(context, "button_confirm"); scope.launch { medical.useRadAway(db, connection) } }.border(1.dp, Phosphor.copy(alpha=.35f)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PackAssetIcon("med_radaway", Modifier.size(20.dp), "RadAway")
                Text("RADAWAY", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            PackAssetIcon("med_autodoc", Modifier.size(24.dp), "AutoDoc visual reference")
            Text("AUTODOC", color = Phosphor.copy(alpha=.65f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            PackAssetIcon("med_doctors_bag", Modifier.size(24.dp), "Doctor's Bag visual reference")
            Text("DOCTOR'S BAG", color = Phosphor.copy(alpha=.65f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
        Text("VISUAL REFERENCES ONLY · THESE SYSTEMS ARE NOT YET ACTIVE", color = Phosphor.copy(alpha=.45f), fontFamily = FontFamily.Monospace, fontSize = 6.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AUTO-STIMPAK", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            Spacer(Modifier.weight(1f))
            Switch(checked = autoStimpak, onCheckedChange = {
                medical.autoStimpakEnabled = it
                onAutoStimpakChanged(it)
            })
        }
        Text("THRESHOLD " + (threshold * 100).toInt() + "%", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Slider(value = threshold.toFloat(), onValueChange = {
            val value = it.toDouble()
            medical.threshold = value
            onThresholdChanged(value)
        }, valueRange = 0.10f..0.90f, steps = 15)
        LimbConditionPanel(player.limbConditions)
        if (player.activeEffects.isNotEmpty()) {
            Text("EFFECTS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            player.activeEffects.forEach { effect ->
                Text("• " + effect, color = Phosphor.copy(alpha=.8f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
        }
    }
}

@Composable
fun LimbConditionPanel(conditions: Map<String, Double>) {
    val regions = listOf(
        "HEAD" to listOf("HEAD"),
        "TORSO" to listOf("TORSO"),
        "LEFT ARM" to listOf("LEFT ARM", "L ARM"),
        "RIGHT ARM" to listOf("RIGHT ARM", "R ARM"),
        "LEFT LEG" to listOf("LEFT LEG", "L LEG"),
        "RIGHT LEG" to listOf("RIGHT LEG", "R LEG")
    )
    fun value(keys: List<String>) = keys.firstNotNullOfOrNull { conditions[it] }
    fun status(v: Double) = when {
        v <= 0.0 -> "CRIPPLED"
        v < .25 -> "CRITICAL"
        v < .50 -> "DAMAGED"
        v < 1.0 -> "WOUNDED"
        else -> "HEALTHY"
    }
    fun tint(v: Double) = if (v < .25) Color(0xFFFF6655) else if (v < .50) Color(0xFFFFB000) else Phosphor

    Column(Modifier.fillMaxWidth().border(1.dp, Phosphor.copy(alpha = .35f)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("BODY // LIMB CONDITION", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Text("LIVE BODY-PART CONDITION · VALUES FROM GAME DATABASE", color = Phosphor.copy(alpha = .55f), fontFamily = FontFamily.Monospace, fontSize = 7.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("LEFT ARM", "LEFT LEG").forEach { label ->
                LimbConditionCell(label, value(regions.first { it.first == label }.second), ::status, ::tint, Modifier.weight(1f))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LimbConditionCell("HEAD", value(listOf("HEAD")), ::status, ::tint, Modifier.fillMaxWidth())
                LimbConditionCell("TORSO", value(listOf("TORSO")), ::status, ::tint, Modifier.fillMaxWidth())
            }
            listOf("RIGHT ARM", "RIGHT LEG").forEach { label ->
                LimbConditionCell(label, value(regions.first { it.first == label }.second), ::status, ::tint, Modifier.weight(1f))
            }
        }
        regions.forEach { (label, keys) ->
            val current = value(keys)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Phosphor.copy(alpha = .65f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                Spacer(Modifier.weight(1f))
                Text(current?.let { "${(it * 100).toInt()}%  //  ${status(it)}" } ?: "NO DATA",
                    color = current?.let(::tint) ?: Phosphor.copy(alpha = .4f),
                    fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun LimbConditionCell(
    label: String,
    value: Double?,
    status: (Double) -> String,
    tint: (Double) -> Color,
    modifier: Modifier = Modifier
) {
    val assetPart = when (label) {
        "HEAD" -> "head"
        "TORSO" -> "torso"
        "LEFT ARM" -> "arm_left"
        "RIGHT ARM" -> "arm_right"
        "LEFT LEG" -> "leg_left"
        else -> "leg_right"
    }
    Column(modifier.border(1.dp, Phosphor.copy(alpha = .25f)).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label.replace("LEFT ", "L ").replace("RIGHT ", "R "), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 6.sp)
        if (value != null) PackAssetIcon("body_${assetPart}_${status(value).lowercase()}", Modifier.size(32.dp), "${label} ${status(value).lowercase()}")
        Text(value?.let { "${(it * 100).toInt()}%" } ?: "--", color = value?.let(tint) ?: Phosphor.copy(alpha = .4f), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Box(Modifier.fillMaxWidth().height(4.dp).background(Phosphor.copy(alpha = .12f))) {
            if (value != null) Box(Modifier.fillMaxWidth(value.coerceIn(0.0, 1.0).toFloat()).fillMaxHeight().background(tint(value)))
        }
        Text(value?.let(status) ?: "NO DATA", color = value?.let(tint) ?: Phosphor.copy(alpha = .4f), fontFamily = FontFamily.Monospace, fontSize = 6.sp)
    }
}

@Composable
fun Gauge(label: String, value: Double, max: Double) {
    Column {
        Text(label, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        Text(
            format0(value) + " / " + format0(max),
            color = Phosphor,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
}

@Composable
fun InventoryScreen(store: InventoryStore, category: InventoryCategory, onCategory: (InventoryCategory) -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var sort by rememberSaveable { mutableStateOf("NAME") }

    val baseItems = store.items(category)
    val visibleItems = remember(baseItems, search, filter, sort) {
        var result = baseItems
        if (search.isNotBlank()) result = result.filter { it.name.contains(search, ignoreCase = true) }
        result = when (filter) {
            "EQUIPPED" -> result.filter { it.equipped }
            "FAVORITE" -> result.filter { it.favoriteSlot != null }
            "LEGENDARY" -> result.filter { it.legendary }
            else -> result
        }
        when (sort) {
            "COUNT" -> result.sortedWith(compareByDescending<InventoryItem> { it.count }.thenBy { it.name.lowercase() })
            "VALUE" -> result.sortedWith(compareByDescending<InventoryItem> { it.value }.thenBy { it.name.lowercase() })
            "WEIGHT" -> result.sortedWith(compareBy<InventoryItem> { it.weight }.thenBy { it.name.lowercase() })
            else -> result.sortedBy { it.name.lowercase() }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("INV", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            Text("${visibleItems.size} / ${baseItems.size} ITEMS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            InventoryCategory.entries.forEach { itemCategory ->
                Text(itemCategory.label, modifier = Modifier.padding(end = 8.dp).clickable {
                    selectedId = null
                    onCategory(itemCategory)
                }, color = if (category == itemCategory) Color.Black else Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
        }
        TextField(value = search, onValueChange = { search = it }, singleLine = true,
            placeholder = { Text("SEARCH ITEMS", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
            modifier = Modifier.fillMaxWidth().height(48.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "EQUIPPED", "FAVORITE", "LEGENDARY").forEach { option ->
                Text("FILTER: $option", color = if (filter == option) Color.Black else Phosphor,
                    fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                    modifier = Modifier.background(if (filter == option) Phosphor else Color.Transparent)
                        .border(1.dp, Phosphor.copy(alpha = .3f)).clickable { filter = option }.padding(5.dp))
            }
            listOf("NAME", "COUNT", "VALUE", "WEIGHT").forEach { option ->
                Text("SORT: $option", color = if (sort == option) Color.Black else Phosphor,
                    fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                    modifier = Modifier.background(if (sort == option) Phosphor else Color.Transparent)
                        .border(1.dp, Phosphor.copy(alpha = .3f)).clickable { sort = option }.padding(5.dp))
            }
        }
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                visibleItems.forEach { item ->
                    Text(item.name + (if (item.equipped) " E" else "") + (if (item.favoriteSlot != null) " ★" else "") +
                        (if (item.legendary) " L" else "") + (if (item.count > 1) " x" + item.count else ""),
                        color = if (selectedId == item.id) Color.Black else Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth().background(if (selectedId == item.id) Phosphor else Color.Transparent)
                            .clickable { selectedId = item.id }.padding(vertical = 5.dp, horizontal = 4.dp))
                }
                if (visibleItems.isEmpty()) Text(if (search.isBlank()) "NO MATCHING ITEMS" else "NO SEARCH RESULTS",
                    color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
            val item = store.items.firstOrNull { it.id == selectedId }
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 8.dp).border(1.dp, Phosphor.copy(alpha = .35f)).padding(7.dp)) {
                if (item == null) Text("SELECT ITEM", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                else {
                    Text(item.name, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
                    Text("ACTIONS: USE/EQUIP • DROP • FAVORITE", color = Phosphor.copy(alpha = .5f), fontFamily = FontFamily.Monospace, fontSize = 7.sp)
                    Text("RPC ACTIONS LOCKED UNTIL VERIFIED", color = Phosphor.copy(alpha = .45f), fontFamily = FontFamily.Monospace, fontSize = 7.sp)
                    if (item.legendary) Text("★ LEGENDARY", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    if (item.equipped) Text("EQUIPPED", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("COUNT  " + item.count, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("WEIGHT " + format1(item.weight), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("VALUE  " + item.value, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    item.damage?.let { Text("DMG    " + format0(it), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                    item.armor?.let { Text("ARMOR  " + format0(it), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                    item.radiationResistance?.let { Text("RAD RES " + format0(it), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                    item.energyResistance?.let { Text("ENG RES " + format0(it), color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                    item.description?.takeIf { it.isNotBlank() }?.let { Text(it, color = Phosphor.copy(alpha = .8f), fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 5) }
                }
            }
        }
    }
}

@Composable
fun DataScreen(db: PipboyDatabase, connection: PipboyConnection, scope: kotlinx.coroutines.CoroutineScope, demoMode: Boolean, selectedGame: String, onDemoMode: (Boolean) -> Unit) {
    val context = LocalContext.current
    var path by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var loggerEnabled by remember { mutableStateOf(db.loggingEnabled) }
    val export = db.exportText(selectedGame, if (demoMode) "DEMO / CACHED" else "LIVE SESSION")
    val loggerExport = db.updateLog.joinToString("\n")

    val logSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) context.contentResolver.openOutputStream(uri)?.use {
            it.write(loggerExport.toByteArray(Charsets.UTF_8))
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(export.toByteArray(Charsets.UTF_8))
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(2.dp)) {
        DataSummarySection(db, "NOTES", "notes")
        DataSummarySection(db, "STATISTICS", "stats")
        DataSummarySection(db, "WORKSHOP", "workshop")
        DataSummarySection(db, "MISC", "misc")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("DATA UPDATE LOGGER", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(if (loggerEnabled) "LOGGING ON" else "LOGGING OFF", color = Phosphor,
                fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                modifier = Modifier.clickable {
                    loggerEnabled = !loggerEnabled
                    db.loggingEnabled = loggerEnabled
                }.padding(5.dp))
            Text("CLEAR", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                modifier = Modifier.clickable { db.clearUpdateLog() }.padding(5.dp))
            Text("SAVE LOG", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                modifier = Modifier.clickable { logSaveLauncher.launch("Atta-Boy-$selectedGame-Update-Log.txt") }.padding(5.dp))
        }
        Text("${db.updateLog.size} EVENTS · MAX 10,000", color = Phosphor.copy(alpha = .6f),
            fontFamily = FontFamily.Monospace, fontSize = 7.sp)
        Column(Modifier.fillMaxWidth().height(112.dp).verticalScroll(rememberScrollState())) {
            if (db.updateLog.isEmpty()) {
                Text("ENABLE LOGGING TO CAPTURE LIVE RECORD UPDATES", color = Phosphor.copy(alpha = .45f),
                    fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            } else {
                db.updateLog.takeLast(250).asReversed().forEach { entry ->
                    Text(entry, color = Phosphor.copy(alpha = .8f), fontFamily = FontFamily.Monospace, fontSize = 7.sp)
                }
            }
        }
        Text(if (demoMode) "STALE-CACHE / DEMO DATA: LIVE ACTIONS DISABLED" else "LIVE DATA: ACTION FEEDBACK FOLLOWS VERIFIED RESPONSES", color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (demoMode) "DATA BROWSER / DEMO" else "DATA BROWSER", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 17.sp)
            Spacer(Modifier.weight(1f))
            Text(if (demoMode) "DEMO" else "LIVE", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                modifier = Modifier.clickable { onDemoMode(!demoMode) }.padding(5.dp))
            Text(if (demoMode) "DEMO CACHE" else "LIVE", color = Phosphor.copy(alpha = .7f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            Text(
                if (copied) "COPIED" else "COPY ALL",
                color = Phosphor,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                modifier = Modifier.clickable {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Fallout London data", export))
                    copied = true
                }.padding(5.dp)
            )
            Text(
                "SAVE TXT",
                color = Phosphor,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                modifier = Modifier.clickable { saveLauncher.launch("Atta-Boy-$selectedGame-Diagnostics.txt") }.padding(5.dp)
            )
        }

        TextField(
            value = search,
            onValueChange = { search = it },
            singleLine = true,
            placeholder = { Text("SEARCH PATH / VALUE", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        )

        if (search.isNotBlank()) {
            val q = search.lowercase()
            val matches = db.flattenedValues().filter { (key, value) ->
                key.lowercase().contains(q) || value.displayText().lowercase().contains(q)
            }.toSortedMap()
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text(matches.size.toString() + " MATCHES", color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                matches.forEach { (key, value) ->
                    Text(
                        key + " = " + value.displayText(),
                        color = Phosphor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                if (path.isNotEmpty()) {
                    Text(
                        "‹ ROOT",
                        color = Phosphor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        modifier = Modifier.clickable { path = "" }.padding(vertical = 5.dp)
                    )
                }
                val children = db.objectChildren(path).toSortedMap()
                val arrayChildren = db.nodeId(path)?.let { db.arrayChildren(it) } ?: emptyList()
                if (children.isEmpty() && arrayChildren.isEmpty()) {
                    Text(
                        path + " = " + (db.value(path) ?: ""),
                        color = Phosphor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                } else {
                    children.forEach { (key, _) ->
                        val childPath = if (path.isEmpty()) key else path + "." + key
                        DataBrowserRow(db, key.uppercase(), childPath, 0) { path = it }
                    }
                    arrayChildren.forEachIndexed { index, _ ->
                        val childPath = path + "[" + index + "]"
                        DataBrowserRow(db, "[" + index + "]", childPath, 0) { path = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun DataBrowserRow(
    db: PipboyDatabase,
    title: String,
    path: String,
    depth: Int,
    open: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable { open(path) }.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("  ".repeat(depth) + "› " + title, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        Spacer(Modifier.weight(1f))
        val value = db.value(path)
        if (value != null) {
            Text(value.toString(), color = Phosphor.copy(alpha = .65f), fontFamily = FontFamily.Monospace, fontSize = 8.sp, maxLines = 1)
        } else {
            val count = db.objectChildren(path).size + (db.nodeId(path)?.let { db.arrayChildren(it).size } ?: 0)
            Text(count.toString(), color = Phosphor.copy(alpha = .5f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
    }
}

@Composable
fun MapScreen(db: PipboyDatabase, connection: PipboyConnection, scope: CoroutineScope, selectedGame: String) {
    var zoom by rememberSaveable { mutableStateOf(1f) }
    val locationNode = db.nodeId("map.world.locations")
    val locations = locationNode?.let { db.arrayChildren(it) }.orEmpty().mapIndexedNotNull { index, _ ->
        val path = "map.world.locations[$index]"
        val x = db.value("$path.x").asDouble()
        val y = db.value("$path.y").asDouble()
        if (x == null || y == null) null else Triple(db.value("$path.name").asString() ?: "LOCATION ${index + 1}", x, y)
    }
    val playerX = db.value("map.world.player.x").asDouble()
    val playerY = db.value("map.world.player.y").asDouble()
    val allX = locations.map { it.second } + listOfNotNull(playerX)
    val allY = locations.map { it.third } + listOfNotNull(playerY)
    val minX = allX.minOrNull() ?: -1000.0
    val maxX = allX.maxOrNull() ?: 1000.0
    val minY = allY.minOrNull() ?: -1000.0
    val maxY = allY.maxOrNull() ?: 1000.0
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (selectedGame == "COMMONWEALTH") "COMMONWEALTH MAP" else "LONDON MAP", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            Text(if (db.localMap != null) "SNAPSHOT READY" else "LIVE PLOT", color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
        Box(Modifier.fillMaxWidth().weight(1f).border(1.dp, Phosphor.copy(alpha = .3f)).padding(6.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val grid = 8
                for (i in 0..grid) {
                    val px = size.width * i / grid
                    val py = size.height * i / grid
                    drawLine(Phosphor.copy(alpha = .12f), Offset(px, 0f), Offset(px, size.height), 1f)
                    drawLine(Phosphor.copy(alpha = .12f), Offset(0f, py), Offset(size.width, py), 1f)
                }
                val spanX = (maxX - minX).coerceAtLeast(1.0)
                val spanY = (maxY - minY).coerceAtLeast(1.0)
                locations.forEach { point ->
                    val x = (((point.second - minX) / spanX) * size.width * zoom).toFloat().coerceIn(0f, size.width)
                    val y = (size.height - (((point.third - minY) / spanY) * size.height * zoom).toFloat()).coerceIn(0f, size.height)
                    drawCircle(Phosphor.copy(alpha = .8f), radius = 3.5f, center = Offset(x, y))
                }
                if (playerX != null && playerY != null) {
                    val x = (((playerX - minX) / spanX) * size.width * zoom).toFloat().coerceIn(0f, size.width)
                    val y = (size.height - (((playerY - minY) / spanY) * size.height * zoom).toFloat()).coerceIn(0f, size.height)
                    drawCircle(Phosphor, radius = 7f, center = Offset(x, y))
                    drawCircle(Color.White, radius = 2.5f, center = Offset(x, y))
                }
            }
        }
        Text("PLAYER X ${playerX?.let { format0(it) } ?: "--"}  Y ${playerY?.let { format0(it) } ?: "--"}  ·  ${locations.size} LOCATIONS",
            color = Phosphor.copy(alpha = .7f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ZOOM -", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp, modifier = Modifier.clickable { zoom = (zoom - .25f).coerceAtLeast(.75f) }.padding(5.dp))
            Text("ZOOM +", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp, modifier = Modifier.clickable { zoom = (zoom + .25f).coerceAtMost(4f) }.padding(5.dp))
            Spacer(Modifier.weight(1f))
            Text("REQUEST MAP", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp, modifier = Modifier.clickable { scope.launch { connection.sendRPC(13, emptyList()) } }.padding(5.dp))
        }
        Column(Modifier.fillMaxWidth().weight(.55f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("WORLD LOCATION REGISTER", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            if (locations.isEmpty()) Text("NO LOCATION RECORDS RECEIVED FROM GAME", color = Phosphor.copy(alpha = .55f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            locations.take(100).forEach { point ->
                Text(point.first.uppercase() + "  ·  X " + format0(point.second) + "  Y " + format0(point.third),
                    color = Phosphor.copy(alpha = .8f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
            }
        }
        if (db.localMap != null) Text("LOCAL MAP SNAPSHOT DATA RECEIVED · PIXEL RENDERING REQUIRES PLATFORM MAP DECODER",
            color = Phosphor.copy(alpha = .5f), fontFamily = FontFamily.Monospace, fontSize = 7.sp)
    }
}


@Composable
fun RadioPanel(db: PipboyDatabase, connection: PipboyConnection, scope: kotlinx.coroutines.CoroutineScope) {
    val stations = db.objectChildren("radio").toSortedMap()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("RADIO", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 22.sp)
        Text("LIVE STATION DATA", color = Phosphor.copy(alpha = .7f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        if (stations.isEmpty()) {
            Text("NO RADIO DATA RECEIVED", color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        } else {
            stations.forEach { (key, nodeId) ->
                fun str(name: String): String? = (db.objectValue(nodeId, name) as? PipboyValue.StringValue)?.value
                fun bool(name: String): Boolean? = (db.objectValue(nodeId, name) as? PipboyValue.Bool)?.value
                val name = str("name") ?: key
                val frequency = str("frequency")
                val text = str("text")
                val active = bool("active") ?: false
                val inRange = bool("inrange") ?: true
                if (inRange || active) {
                    Column(Modifier.fillMaxWidth().border(1.dp, Phosphor.copy(alpha = if (active) .55f else .2f)).padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Spacer(Modifier.weight(1f))
                            if (active) Text("ON AIR", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                        }
                        frequency?.let { Text(it, color = Phosphor.copy(alpha = .7f), fontFamily = FontFamily.Monospace, fontSize = 9.sp) }
                        text?.let { Text(it, color = Phosphor.copy(alpha = .8f), fontFamily = FontFamily.Monospace, fontSize = 9.sp) }
                    }
                }
            }
        }
    }
}

@Composable
fun DataSummarySection(db: PipboyDatabase, title: String, path: String) {
    val children = db.objectChildren(path)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.dp, Phosphor.copy(alpha = .25f)).padding(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(children.size.toString() + " NODES", color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
        if (children.isEmpty()) Text("NO DATA RECEIVED", color = Phosphor.copy(alpha = .5f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        else children.keys.sorted().take(6).forEach { Text("• " + it.uppercase(), color = Phosphor.copy(alpha = .8f), fontFamily = FontFamily.Monospace, fontSize = 8.sp) }
    }
}

@Composable
fun QuestScreen(db: PipboyDatabase, connection: PipboyConnection, scope: kotlinx.coroutines.CoroutineScope, demoMode: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp)) {
        Text("QUESTS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 22.sp)
        Text(if (demoMode) "DEMO / CACHED QUEST DATA · LIVE ACTIONS DISABLED" else "ACTIVE AND AVAILABLE QUESTS",
            color = Phosphor.copy(alpha = .65f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        Spacer(Modifier.height(8.dp))
        QuestPanel(db, connection, scope, demoMode)
    }
}

@Composable
fun QuestPanel(db: PipboyDatabase, connection: PipboyConnection, scope: kotlinx.coroutines.CoroutineScope, demoMode: Boolean) {
    val questNode = db.nodeId("quests")
    val questIds = questNode?.let { db.arrayChildren(it) }.orEmpty()
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("QUESTS", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("${questIds.size} ACTIVE/AVAILABLE", color = Phosphor.copy(alpha = .6f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
        }
        questIds.forEachIndexed { index, _ ->
            val path = "quests[$index]"
            val name = db.value("$path.text").asString() ?: return@forEachIndexed
            val form = db.value("$path.formid").asUInt() ?: return@forEachIndexed
            val instance = db.value("$path.instance").asUInt() ?: return@forEachIndexed
            val type = db.value("$path.type").asUInt() ?: return@forEachIndexed
            val active = db.value("$path.active").asBool() ?: false
            val enabled = db.value("$path.enabled").asBool() ?: true
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.dp, Phosphor.copy(alpha = if (active) .5f else .2f)).padding(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (active) "ACTIVE" else "SET", color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 8.sp,
                        modifier = if (demoMode) Modifier.padding(end = 7.dp) else Modifier.clickable { scope.launch { connection.sendRPC(5, listOf(form, instance, type)) } }.padding(end = 7.dp))
                    Text(name, color = Phosphor, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    if (!enabled) Text("DISABLED", color = Phosphor.copy(alpha = .5f), fontFamily = FontFamily.Monospace, fontSize = 7.sp)
                }
                val objNode = db.nodeId("$path.objectives")
                val objIds = objNode?.let { db.arrayChildren(it) }.orEmpty()
                objIds.forEachIndexed { oi, _ ->
                    val op = "$path.objectives[$oi]"
                    val text = db.value("$op.text").asString() ?: return@forEachIndexed
                    val done = db.value("$op.completed").asBool() ?: false
                    val failed = db.value("$op.failed").asBool() ?: false
                    Text((if (done) "✓ " else if (failed) "✗ " else "· ") + text, color = Phosphor.copy(alpha = if (done) .5f else .82f), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                }
            }
        }
    }
}

private fun PipboyValue?.asDouble(): Double? = when (this) {
    is PipboyValue.Float32 -> value.toDouble()
    is PipboyValue.Int32 -> value.toDouble()
    is PipboyValue.UInt32 -> value.toDouble()
    is PipboyValue.UInt8 -> value.toDouble()
    is PipboyValue.Int8 -> value.toDouble()
    else -> null
}

private fun PipboyValue?.asString() = (this as? PipboyValue.StringValue)?.value
private fun PipboyValue?.asBool() = (this as? PipboyValue.Bool)?.value
private fun PipboyValue?.asUInt(): Long? = when (this) {
    is PipboyValue.UInt32 -> value
    is PipboyValue.Int32 -> value.toLong().takeIf { it >= 0 }
    is PipboyValue.UInt8 -> value.toLong()
    is PipboyValue.Int8 -> value.toLong().takeIf { it >= 0 }
    else -> null
}

private fun PipboyValue?.asNumberText(): String = when (this) {
    is PipboyValue.Float32 -> format2(value)
    is PipboyValue.Int32 -> value.toString()
    is PipboyValue.UInt32 -> value.toString()
    else -> "--"
}

private fun format0(value: Double) = String.format("%.0f", value)
private fun format1(value: Double) = String.format("%.1f", value)
private fun format2(value: Float) = String.format("%.2f", value)

private lateinit var appContext: android.content.Context
private fun loadSelectedGame(): String = appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).getString("selectedGame", "LONDON") ?: "LONDON"
private fun saveSelectedGame(value: String) { appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).edit().putString("selectedGame", value).apply() }
private fun loadDemoMode(game: String): Boolean = appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).getBoolean("demoMode_$game", false)
private fun loadAutoStimpak(): Boolean = appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).getBoolean("autoStimpak", false)
private fun saveAutoStimpak(value: Boolean) { appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).edit().putBoolean("autoStimpak", value).apply() }
private fun loadAutoStimpakThreshold(): Double = appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).getFloat("autoStimpakThreshold", 0.35f).toDouble()
private fun saveAutoStimpakThreshold(value: Double) { appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).edit().putFloat("autoStimpakThreshold", value.toFloat()).apply() }
private fun saveDemoMode(value: Boolean, game: String) {
    appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).edit().putBoolean("demoMode_$game", value).apply()
}
private fun clearCachedDatabase(game: String) {
    if (::appContext.isInitialized) appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE).edit().remove("cache_$game").apply()
}
private fun loadCachedDatabase(db: PipboyDatabase, game: String) {
    if (::appContext.isInitialized) appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE)
        .getString("cache_$game", null)?.let { db.restoreSnapshot(it) }
}
private fun saveCachedDatabase(db: PipboyDatabase, game: String) {
    if (::appContext.isInitialized) appContext.getSharedPreferences("attaboy", android.content.Context.MODE_PRIVATE)
        .edit().putString("cache_$game", db.snapshotJson()).apply()
}

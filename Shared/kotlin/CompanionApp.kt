package com.falloutlondon.companion

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

internal val Amber = Color(0xFFFFB03D)
internal val Pale = Color(0xFFFFDB91)
internal val Night = Color(0xFF090B06)
internal val Panel = Color(0xFF13180C)
internal val Muted = Color(0xFFC1A46F)
internal val Danger = Color(0xFFFF805C)
private val Wide = staticCompositionLocalOf { false }
private val TV = staticCompositionLocalOf { false }
private val shape = RoundedCornerShape(7.dp)

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val strokes = remember(tab) { tabStrokes(tab) }
    Canvas(Modifier.size(if (TV.current) 30.dp else 23.dp)) {
        val scale = size.minDimension / 24f
        val ink = if (selected) Pale else Amber
        for (line in strokes) {
            for (i in 2 until line.size step 2) {
                drawLine(ink, Offset(line[i-2] * scale, line[i-1] * scale), Offset(line[i] * scale, line[i+1] * scale),
                    scale * 1.85f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
}

@Composable
internal fun Print(text: String, color: Color = Pale, size: Int = 13, bold: Boolean = false,
                   modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE) {
    val scale = if (TV.current) 1.22f else 1f
    Text(text, modifier, color, fontFamily = FontFamily.Monospace, fontSize = (size * scale).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, lineHeight = ((size + 4) * scale).sp,
        maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Modifier.control(enabled: Boolean, selected: Boolean, action: () -> Unit): Modifier {
    var focus by remember { mutableStateOf(false) }
    return this.background(if (focus) Amber.copy(.20f) else if (selected) Amber.copy(.12f) else Color.Transparent, shape)
        .border(if (focus) 2.dp else 1.dp, when {
            focus -> Pale
            selected -> Amber
            else -> Amber.copy(if (enabled) .28f else .08f)
        }, shape).onFocusChanged { focus = it.isFocused }.clickable(enabled = enabled, onClick = action)
}

@Composable
internal fun Action(label: String, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.control(enabled, selected, onClick).heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center) {
        Print(label, if (enabled) Amber else Muted.copy(.5f), 12, true)
    }
}

@Composable
internal fun Strip(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusGroup(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
internal fun Block(title: String, content: @Composable ColumnScope.() -> Unit) {
    var open by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().background(Panel, shape).border(1.dp, Amber.copy(.26f), shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().control(true, false) { open = !open }.heightIn(min = 40.dp).padding(9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Print(title, Amber, 13, true, Modifier.weight(1f))
            Print(if (open) "−" else "+", Amber, 15, true)
        }
        if (open) content()
    }
}

@Composable
internal fun PairLayout(left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    val gap = Arrangement.spacedBy(12.dp)
    if (Wide.current) Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) {
        Column(Modifier.weight(1f), verticalArrangement = gap, content = left)
        Column(Modifier.weight(1f), verticalArrangement = gap, content = right)
    } else Column(Modifier.fillMaxWidth(), verticalArrangement = gap) { left(); right() }
}

@Composable
internal fun Page(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Print(title, Amber, 24, true)
        Print(subtitle, Muted, 12)
        HorizontalDivider(color = Amber.copy(.4f))
        content()
    }
}

@Composable
internal fun Field(label: String, text: String, change: (String) -> Unit) {
    OutlinedTextField(text, change, Modifier.fillMaxWidth(), singleLine = true,
        label = { Print(label, Muted, 12) }, textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace))
}

@Composable
internal fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().control(true, value) { change(!value) }.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Print(label, Pale, 12, true, Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = null)
    }
}

@Composable
internal fun CompanionApp(s: Session, permitted: Boolean, permission: () -> Unit) {
    val device = s.device
    var boot by remember { mutableStateOf(true) }
    val inputMode = LocalInputModeManager.current
    val tabs = remember { MainTab.entries.map { FocusRequester() } }
    DisposableEffect(s.retry, permitted) {
        if (s.demo || permitted) s.start() else s.link = LinkStatus("Allow local network access to find your game", error = true)
        onDispose { s.stop() }
    }
    LaunchedEffect(Unit) { delay(2150); boot = false }
    val colors = darkColorScheme(primary = Amber, background = Night, surface = Panel, onPrimary = Night,
        onSurface = Pale, onSurfaceVariant = Muted, secondary = Amber, error = Danger, outline = Muted)
    MaterialTheme(colorScheme = colors) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Night).safeDrawingPadding()
            .padding(if (device.tv) 24.dp else 5.dp), contentAlignment = Alignment.Center) {
            val wide = maxWidth >= 740.dp
            val compact = maxHeight < 440.dp
            CompositionLocalProvider(Wide provides wide, TV provides device.tv) {
                if (boot) {
                    Column(Modifier.clickable { boot = false }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        device.Logo(Modifier.size(if (compact) 56.dp else 94.dp))
                        Print("FALLOUT COMPANION", Amber, 24, true)
                        LinearProgressIndicator(Modifier.width(230.dp), color = Amber, trackColor = Panel)
                        Print("With thanks to Bethesda and Team FOLON", Pale, 12)
                    }
                } else {
                    LaunchedEffect(s.tab, s.settings) {
                        if (device.tv && !s.settings) {
                            inputMode.requestInputMode(InputMode.Keyboard)
                            withFrameNanos { }
                            tabs[s.tab.ordinal].requestFocus()
                        }
                    }
                    Column(Modifier.widthIn(max = 1240.dp).fillMaxSize().drawWithContent {
                        drawContent()
                        if (s.scanlines) {
                            var y = 0f
                            while (y < size.height) {
                                drawLine(Amber.copy(.026f), Offset(0f,y), Offset(size.width,y))
                                y += 4.dp.toPx()
                            }
                        }
                    }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            device.Logo(Modifier.size(30.dp))
                            Print("FALLOUT COMPANION", Amber, if (wide) 19 else 14, true, Modifier.weight(1f), 1)
                            if (wide) Print(s.world, Muted, 12, true)
                            Action(if (s.settings) "DONE" else "SETTINGS", selected = s.settings) {
                                s.feedback()
                                s.settings = !s.settings
                            }
                        }
                        Row(Modifier.fillMaxWidth().background(Panel).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val color = if (s.link.error) Danger else if (s.live) Amber else Muted
                            Print("●  " + s.link.label, color, 11, true, Modifier.weight(1f), 2)
                            Print((if (wide) "" else s.world + "  /  ") + s.source, Amber, 10, true)
                        }
                        if (!permitted && !s.demo) Action("ALLOW LOCAL NETWORK", onClick = permission)
                        if (s.message.isNotBlank()) Print(s.message, Pale, 12, modifier = Modifier.fillMaxWidth()
                            .clickable { s.message = "" }.padding(6.dp), lines = 2)
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            key(s.settings, s.world, s.tab, s.demo) {
                                if (s.settings) Settings(s)
                                else when (s.tab) {
                                    MainTab.STAT -> Status(s)
                                    MainTab.INV -> Items(s)
                                    MainTab.RADIO -> Radio(s)
                                    MainTab.QUESTS -> Quests(s)
                                    MainTab.MAP -> WorldMap(s)
                                    MainTab.DATA -> DataBrowser(s)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().focusGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            MainTab.entries.forEachIndexed { index, tab ->
                                val selected = tab == s.tab && !s.settings
                                val mod = Modifier.focusRequester(tabs[index]).focusProperties {
                                    if (index > 0) left = tabs[index - 1]
                                    if (index < tabs.lastIndex) right = tabs[index + 1]
                                }
                                Column(mod.weight(1f).control(true, selected) {
                                    s.feedback()
                                    s.tab = tab
                                    s.settings = false
                                }.heightIn(min = if (compact) 44.dp else 62.dp).padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    if (!compact) TabIcon(tab, selected)
                                    Print(tab.label, if (selected) Pale else Muted, if (wide) 13 else 10, true, lines = 1)
                                    Spacer(Modifier.width(24.dp).height(2.dp).background(if (selected) Amber else Color.Transparent))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Connection(s: Session) {
    var address by remember(s.world, s.preferred) { mutableStateOf(s.preferred) }
    Block("GAME LINK") {
        Print(if (s.demo) "Offline data is read only. Turn off demo to connect." else s.link.label, if (s.link.error) Danger else Pale)
        if (s.server.isNotEmpty()) Print("GAME · " + s.server, Muted)
        Strip {
            Action("AUTO DISCOVER", !s.demo) { s.restart() }
            Action("DISCONNECT", !s.demo && s.active) { s.restart(enabled = false) }
        }
        Field("GAME PC IP OR HOSTNAME", address) { address = it }
        Strip {
            Action("CONNECT", !s.demo && address.isNotBlank()) { s.restart(address.trim()) }
            if (s.preferred.isNotBlank()) Action("FORGET PC") {
                s.device.put("host_${s.world}", null)
                s.preferred = ""
                address = ""
                s.restart(enabled = false)
            }
        }
        Print("Use the same LAN and enable the companion service in the game. On this PC try 127.0.0.1.", Muted, 12)
    }
}

@Composable
internal fun Medical(s: Session) {
    Block("AUTODOC") {
        Strip {
            Action("STIMPAK", s.live && s.game.stim != null) { s.game.stim?.let(s::send) }
            Action("RADAWAY", s.live && s.game.rad != null) { s.game.rad?.let(s::send) }
        }
        Toggle("AUTO-STIMPAK", s.automatic) { s.automatic = it; s.device.put("autoStimpak", it.toString()) }
        Print("Trigger at ${(s.threshold * 100 + .5).toInt()}% HP · Once until health recovers", Muted, 12)
        Slider(s.threshold.toFloat(), { s.threshold = it.toDouble() }, valueRange = 0.1f..0.9f, steps = 15,
            onValueChangeFinished = { s.device.put("autoStimpakThreshold", s.threshold.toString()) })
    }
}

@Composable
private fun Settings(s: Session) {
    Page("SETTINGS", "GAME WORLD & DEVICE") {
        PairLayout({
            Block("GAME WORLD") {
                Strip { listOf("LONDON","COMMONWEALTH").forEach { w -> Action(w, selected = w == s.world) { s.changeWorld(w) } } }
                Toggle("DEMO / SAVED DATA", s.demo, s::changeDemo)
                Print("Each world remembers its own PC, map style and offline snapshot.", Muted, 12)
            }
            Connection(s)
        }, {
            Block("DISPLAY & FEEDBACK") {
                Toggle("CRT SCANLINES", s.scanlines) { s.scanlines = it; s.device.put("scanlines", it.toString()) }
                Toggle("INTERFACE AUDIO", s.sound) { s.sound = it; s.device.put("sound", it.toString()); s.feedback() }
                if (s.device.hapticSupport) Toggle("HAPTICS", s.haptics) { s.haptics = it; s.device.put("haptics", it.toString()); s.feedback() }
            }
            Medical(s)
            Block("OFFLINE DATA") {
                Confirm("CLEAR SNAPSHOT", "Remove the saved ${s.world} snapshot from this device?", true) { s.clearCache() }
                Print("Game commands require a live connection and valid game IDs. Check results in the game.", Muted, 12)
            }
        })
    }
}

@Composable
internal fun Confirm(label: String, prompt: String, enabled: Boolean, action: () -> Unit) {
    var asking by remember(prompt, enabled) { mutableStateOf(false) }
    Action(label, enabled) { asking = true }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, title = { Print(label, Amber, 18, true) },
        text = { Print(prompt) }, confirmButton = { Action("CONFIRM", enabled) { asking = false; action() } },
        dismissButton = { Action("CANCEL") { asking = false } })
}

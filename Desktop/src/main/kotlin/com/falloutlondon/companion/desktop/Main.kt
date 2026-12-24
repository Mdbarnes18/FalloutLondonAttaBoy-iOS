package com.falloutlondon.companion.desktop

import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import com.falloutlondon.companion.*
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.File
import java.util.prefs.Preferences
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import kotlinx.coroutines.*
import org.jetbrains.skia.Data
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM

@Composable
fun FalloutLondonApp(startOffline: Boolean) {
    val scope = rememberCoroutineScope()
    val session = remember { Session(DesktopDevice(scope), scope, startOffline) }
    CompanionApp(session, true) {}
}

private class DesktopDevice(private val scope: CoroutineScope) : Device {
    private val prefs = Preferences.userRoot().node("fallout-london-companion")
    override val directory = File(System.getenv("XDG_DATA_HOME") ?: System.getenv("LOCALAPPDATA")
        ?: System.getProperty("user.home") + "/.local/share", "fallout-companion")
    override fun get(key: String): String? = prefs.get(key, null)
    override fun put(key: String, value: String?) {
        if (value == null) prefs.remove(key) else prefs.put(key, value)
    }
    private fun resource(name: String) = requireNotNull(javaClass.getResourceAsStream("/$name")) { name }.use { it.readBytes() }
    override fun sample(world: String) = resource("$world.txt").decodeToString()
    override fun map(file: String): Texture {
        val image = org.jetbrains.skia.Image.makeFromEncoded(resource("maps/$file"))
        return Texture(image.toComposeImageBitmap(), image.width, image.height)
    }
    override fun local(map: PipboyLocalMapUpdate): ImageBitmap {
        val image = BufferedImage(map.width, map.height, BufferedImage.TYPE_INT_RGB)
        val row = IntArray(map.width)
        repeat(map.height) { y ->
            for (x in row.indices) row[x] = localColor(map.pixels[y * map.width + x])
            image.setRGB(0, y, map.width, 1, row, 0, map.width)
        }
        return image.toComposeImageBitmap()
    }
    override fun feedback(audio: Boolean, haptics: Boolean) {
        if (audio) scope.launch(Dispatchers.IO) { DesktopAudio.play("menu_navigate") }
    }
    override fun export(name: String, text: String, copy: Boolean, result: (String) -> Unit) {
        if (copy) {
            val ok = runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) }.isSuccess
            return result(if (ok) "Copied to clipboard" else "Clipboard unavailable")
        }
        val chooser = JFileChooser().apply { selectedFile = File(name) }
        if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) return
        val file = chooser.selectedFile
        if (file.exists() && JOptionPane.showConfirmDialog(null,"Overwrite ${file.name}?", "Fallout Companion",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { file.writeText(text) }.isSuccess }
            result(if (ok) "Saved ${file.name}" else "Could not save file")
        }
    }
    @Composable override fun Icon(name: String, modifier: Modifier) {
        val image = remember(name) {
            if (name == "logo") org.jetbrains.skia.Image.makeFromEncoded(resource("FalloutCompanion.png")).toComposeImageBitmap()
            else {
                val svg = SVGDOM(Data.makeFromBytes(resource("assets/atta-boy/shared/$name.svg")))
                svg.setContainerSize(64f, 64f)
                val surface = Surface.makeRasterN32Premul(64, 64)
                svg.render(surface.canvas)
                surface.makeImageSnapshot().toComposeImageBitmap()
            }
        }
        Image(image, null, modifier, colorFilter = if (name == "logo") null else ColorFilter.tint(Color(0xFFFFB03D)))
    }
}

package com.falloutlondon.companion.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.window.application

/**
 * Desktop JVM entry point shared by the Linux and Windows distributions.
 */
fun main(args: Array<String>) = application {
    Window(
        onCloseRequest = ::exitApplication,
        state = rememberWindowState(width = 1060.dp, height = 765.dp),
        title = "Fallout Companion"
    ) {
        androidx.compose.runtime.LaunchedEffect(window) {
            window.minimumSize = java.awt.Dimension(360, 350)
            val icon = Thread.currentThread().contextClassLoader.getResource("FalloutCompanion.png")
            if (icon != null) window.iconImage = javax.imageio.ImageIO.read(icon)
        }
        FalloutCompanionApp("--demo" in args)
    }
}

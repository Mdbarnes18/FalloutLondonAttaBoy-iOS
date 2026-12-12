package com.falloutlondon.companion.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

/**
 * Desktop JVM entry point shared by the Linux and Windows distributions.
 */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Fallout London Companion"
    ) {
        FalloutLondonApp()
    }
}

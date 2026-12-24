package com.falloutlondon.companion

import android.content.Context
import android.media.MediaPlayer

/** Release each decoder on both normal completion and playback error. */
fun playNavigationSound(context: Context) {
    MediaPlayer.create(context, R.raw.menu_navigate)?.also { player ->
        player.setOnCompletionListener { it.release() }
        player.setOnErrorListener { mediaPlayer, _, _ -> mediaPlayer.release(); true }
        player.start()
    }
}

package com.falloutlondon.companion

import android.content.Context
import android.media.MediaPlayer

/** Plays a bundled pack sound and releases the decoder as soon as playback finishes. */
fun playPackSound(context: Context, name: String) {
    val resourceId = context.resources.getIdentifier("pack_" + name, "raw", context.packageName)
    if (resourceId == 0) return
    MediaPlayer.create(context, resourceId)?.also { player ->
        player.setOnCompletionListener { it.release() }
        player.setOnErrorListener { mediaPlayer, _, _ -> mediaPlayer.release(); true }
        player.start()
    }
}

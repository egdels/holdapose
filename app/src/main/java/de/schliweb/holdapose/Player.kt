// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import de.schliweb.holdapose.core.Cue
import de.schliweb.holdapose.core.sound

/** Plays the cues at the media volume, over music that may be running. */
class Player {
    private val tracks: Map<Cue, AudioTrack> = try {
        Cue.entries.associateWith { cue ->
            val pcm = sound(cue, RATE)
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build().apply { write(pcm, 0, pcm.size) }
        }
    } catch (e: RuntimeException) {
        Log.e("HoldAPose", "no sound", e)
        emptyMap()
    }

    fun play(cue: Cue) {
        val track = tracks[cue] ?: return
        try {
            track.stop()
            track.reloadStaticData()
            track.play()
        } catch (e: IllegalStateException) {
            Log.e("HoldAPose", "no sound", e)
        }
    }

    fun release() = tracks.values.forEach { it.release() }

    private companion object {
        const val RATE = 44_100
    }
}

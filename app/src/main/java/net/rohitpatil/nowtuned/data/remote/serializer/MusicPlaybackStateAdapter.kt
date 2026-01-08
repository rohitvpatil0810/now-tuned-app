package net.rohitpatil.nowtuned.data.remote.serializer

import com.google.gson.TypeAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import net.rohitpatil.nowtuned.data.model.MusicPlaybackState

class MusicPlaybackStateAdapter : TypeAdapter<MusicPlaybackState>() {

    override fun write(out: JsonWriter, value: MusicPlaybackState?) {
        if (value == null) {
            out.nullValue()
        } else {
            // Convert PLAYING -> "playing", PAUSED -> "paused", etc.
            out.value(value.name.lowercase())
        }
    }

    override fun read(`in`: JsonReader): MusicPlaybackState {
        val value = `in`.nextString()
        // Convert "playing" -> PLAYING, "paused" -> PAUSED, etc.
        return MusicPlaybackState.valueOf(value.uppercase())
    }
}


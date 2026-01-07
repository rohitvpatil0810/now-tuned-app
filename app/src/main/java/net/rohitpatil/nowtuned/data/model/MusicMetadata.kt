package net.rohitpatil.nowtuned.data.model

data class MusicMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val artwork: List<MediaImage> = emptyList()
)

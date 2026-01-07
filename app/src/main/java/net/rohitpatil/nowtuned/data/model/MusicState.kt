package net.rohitpatil.nowtuned.data.model

data class MusicState(
    val client: ClientInfo,
    val metadata: MusicMetadata,
    val playbackState: MusicPlaybackState,
)
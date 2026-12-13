package net.rohitpatil.nowtuned.service

import android.media.session.PlaybackState
import net.rohitpatil.nowtuned.data.model.MusicPlaybackState
import net.rohitpatil.nowtuned.data.model.MusicState

/**
 * Pure winner-selection logic, mirroring the Chrome extension background
 * worker's partitioned queue: a playing session wins over a paused one,
 * which wins over a stopped one. Kept Android-framework-free (apart from
 * inlined PlaybackState constants) so it is unit-testable.
 */
object MusicStateLogic {

    fun selectWinner(states: Collection<MusicState>): MusicState? =
        states.firstOrNull { it.playbackState == MusicPlaybackState.PLAYING }
            ?: states.firstOrNull { it.playbackState == MusicPlaybackState.PAUSED }
            ?: states.firstOrNull()

    fun mapPlaybackState(state: Int): MusicPlaybackState = when (state) {
        PlaybackState.STATE_PLAYING,
        PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING -> MusicPlaybackState.PLAYING

        PlaybackState.STATE_PAUSED -> MusicPlaybackState.PAUSED

        else -> MusicPlaybackState.STOPPED // NONE, STOPPED, ERROR, CONNECTING, ...
    }
}

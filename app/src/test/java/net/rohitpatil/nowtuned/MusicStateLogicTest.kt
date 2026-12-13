package net.rohitpatil.nowtuned

import net.rohitpatil.nowtuned.data.local.SyncSettingsStore
import net.rohitpatil.nowtuned.data.model.ClientInfo
import net.rohitpatil.nowtuned.data.model.MusicMetadata
import net.rohitpatil.nowtuned.data.model.MusicPlaybackState
import net.rohitpatil.nowtuned.data.model.MusicState
import net.rohitpatil.nowtuned.data.model.SyncStatus
import net.rohitpatil.nowtuned.service.MusicStateLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicStateLogicTest {

    private fun state(title: String, playback: MusicPlaybackState) = MusicState(
        client = ClientInfo(clientId = "test-client", deviceId = "test-device"),
        metadata = MusicMetadata(title = title, artist = "artist", album = "album"),
        playbackState = playback
    )

    @Test
    fun selectWinner_prefersPlaying_overPausedAndStopped() {
        val paused = state("paused", MusicPlaybackState.PAUSED)
        val playing = state("playing", MusicPlaybackState.PLAYING)
        val stopped = state("stopped", MusicPlaybackState.STOPPED)
        assertEquals(playing, MusicStateLogic.selectWinner(listOf(paused, stopped, playing)))
    }

    @Test
    fun selectWinner_prefersPaused_overStopped() {
        val stopped = state("stopped", MusicPlaybackState.STOPPED)
        val paused = state("paused", MusicPlaybackState.PAUSED)
        assertEquals(paused, MusicStateLogic.selectWinner(listOf(stopped, paused)))
    }

    @Test
    fun selectWinner_returnsFirst_whenNonePlayingOrPaused() {
        val stopped = state("stopped", MusicPlaybackState.STOPPED)
        assertEquals(stopped, MusicStateLogic.selectWinner(listOf(stopped)))
    }

    @Test
    fun selectWinner_returnsNull_whenEmpty() {
        assertNull(MusicStateLogic.selectWinner(emptyList()))
    }

    // android.media.session.PlaybackState constants (inlined at compile time):
    // NONE=0, STOPPED=1, PAUSED=2, PLAYING=3, BUFFERING=6, ERROR=7,
    // FAST_FORWARDING=4, REWINDING=5, CONNECTING=8
    @Test
    fun mapPlaybackState_mapsAndroidStates() {
        assertEquals(MusicPlaybackState.PLAYING, MusicStateLogic.mapPlaybackState(3))
        assertEquals(MusicPlaybackState.PLAYING, MusicStateLogic.mapPlaybackState(6))
        assertEquals(MusicPlaybackState.PLAYING, MusicStateLogic.mapPlaybackState(4))
        assertEquals(MusicPlaybackState.PLAYING, MusicStateLogic.mapPlaybackState(5))
        assertEquals(MusicPlaybackState.PAUSED, MusicStateLogic.mapPlaybackState(2))
        assertEquals(MusicPlaybackState.STOPPED, MusicStateLogic.mapPlaybackState(1))
        assertEquals(MusicPlaybackState.STOPPED, MusicStateLogic.mapPlaybackState(0))
        assertEquals(MusicPlaybackState.STOPPED, MusicStateLogic.mapPlaybackState(7))
        assertEquals(MusicPlaybackState.STOPPED, MusicStateLogic.mapPlaybackState(8))
    }

    @Test
    fun syncStatusLabel_syncProblemsTakePrecedence() {
        assertEquals("🔒 Private session", syncStatusLabel(SyncStatus.PRIVATE, true))
        assertEquals("🔒 Private session", syncStatusLabel(SyncStatus.PRIVATE, false))
        assertEquals("🔄 Syncing…", syncStatusLabel(SyncStatus.SYNCING, true))
        assertEquals("🔄 Syncing…", syncStatusLabel(SyncStatus.SYNCING, false))
        assertEquals("⚠️ Sync failed", syncStatusLabel(SyncStatus.FAILED, true))
        assertEquals("🔒 Set sync token", syncStatusLabel(SyncStatus.NOT_CONFIGURED, true))
    }

    @Test
    fun syncStatusLabel_syncedAndIdleDependOnPlayback() {
        assertEquals("Synced", syncStatusLabel(SyncStatus.SYNCED, true))
        assertEquals("💤 Offline", syncStatusLabel(SyncStatus.SYNCED, false))
        assertEquals("🎶 Vibes on!", syncStatusLabel(SyncStatus.IDLE, true))
        assertEquals("💤 Offline", syncStatusLabel(SyncStatus.IDLE, false))
    }

    @Test
    fun normalizeServerUrl_trimsAndRejectsEmpty() {
        assertEquals(
            "http://localhost:8080",
            SyncSettingsStore.normalizeServerUrl("  http://localhost:8080/  ")
        )
        assertEquals(null, SyncSettingsStore.normalizeServerUrl(null))
        assertEquals(null, SyncSettingsStore.normalizeServerUrl("   "))
        assertEquals(null, SyncSettingsStore.normalizeServerUrl("null"))
        assertEquals(
            "http://localhost:8080/",
            SyncSettingsStore.withTrailingSlash("http://localhost:8080")
        )
    }
}

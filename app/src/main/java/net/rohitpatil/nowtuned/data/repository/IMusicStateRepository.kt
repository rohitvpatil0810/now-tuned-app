package net.rohitpatil.nowtuned.data.repository

import kotlinx.coroutines.flow.Flow
import net.rohitpatil.nowtuned.data.model.MusicState

interface IMusicStateRepository {
    /**
     * Get current music state as a flow
     */
    val currentMusicState: Flow<MusicState?>

    /**
     * Update the current music state
     */
    fun updateMusicState(musicState: MusicState)

    /**
     * Sync the current music state to the sync server
     */
    suspend fun syncToServer()

    /**
     * Clear the current music state
     */
    fun clearMusicState()
}
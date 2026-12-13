package net.rohitpatil.nowtuned.data.repository

import kotlinx.coroutines.flow.Flow
import net.rohitpatil.nowtuned.data.model.MusicState
import net.rohitpatil.nowtuned.data.model.SyncStatus

interface IMusicStateRepository {
    /**
     * Get current music state as a flow
     */
    val currentMusicState: Flow<MusicState?>

    /**
     * Outcome of the last sync attempt, for display in the UI
     */
    val syncStatus: Flow<SyncStatus>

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

    /**
     * Enable the private listening session: stops all syncing and deletes
     * the current state from the sync server.
     */
    suspend fun enablePrivateSession()

    /**
     * Disable the private listening session and resume syncing the
     * current state to the sync server.
     */
    fun disablePrivateSession()
}
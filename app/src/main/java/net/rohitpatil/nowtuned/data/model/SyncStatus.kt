package net.rohitpatil.nowtuned.data.model

/**
 * Outcome of the last attempt to sync the current state to the sync server,
 * mirroring the Chrome extension background worker's sync status.
 */
enum class SyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    FAILED,
    NOT_CONFIGURED,
    PRIVATE
}

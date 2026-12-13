package net.rohitpatil.nowtuned.service

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import net.rohitpatil.nowtuned.data.local.SyncSettingsStore
import net.rohitpatil.nowtuned.data.model.ClientInfo
import net.rohitpatil.nowtuned.data.model.MediaImage
import net.rohitpatil.nowtuned.data.model.MusicMetadata
import net.rohitpatil.nowtuned.data.model.MusicState
import net.rohitpatil.nowtuned.data.repository.IMusicStateRepository
import javax.inject.Inject

/**
 * Android equivalent of the Chrome extension's content script + background
 * worker: watches YouTube Music's media session, keeps the current winner
 * (same priority as the extension's partitioned tab queue), and POSTs it to
 * the sync server on change; when no session remains it deletes the state
 * from the server (like the extension deleting a closed tab's state).
 */
@AndroidEntryPoint
class MusicTrackingService : NotificationListenerService() {

    @Inject
    lateinit var repository: IMusicStateRepository

    @Inject
    lateinit var settingsStore: SyncSettingsStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var mediaSessionManager: MediaSessionManager? = null
    private val componentName: ComponentName
        get() = ComponentName(this, MusicTrackingService::class.java)

    private val activeControllers = mutableSetOf<MediaController>()

    /** Latest state per media package (the extension partitions per tab). */
    private val sessionsByPackage = mutableMapOf<String, MusicState>()

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            onSessionChanged(controllers ?: emptyList())
        }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            super.onMetadataChanged(metadata)
            refreshAllSessions()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            super.onPlaybackStateChanged(state)
            refreshAllSessions()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "MusicTrackingService created")
        setupMediaSessionManager()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification listener connected")
        fetchActiveSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn?.packageName == YOUTUBE_MUSIC_PACKAGE) {
            // The media notification disappearing usually means the session
            // is gone; re-check so a stale state gets deleted from the server.
            fetchActiveSessions()
        }
    }

    override fun onDestroy() {
        activeControllers.forEach { it.unregisterCallback(mediaCallback) }
        activeControllers.clear()
        mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        scope.cancel()
        super.onDestroy()
        Log.d(TAG, "MusicTrackingService destroyed")
    }

    private fun setupMediaSessionManager() {
        mediaSessionManager =
            getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        try {
            mediaSessionManager?.addOnActiveSessionsChangedListener(
                activeSessionsListener,
                componentName
            )
            fetchActiveSessions()
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied to access media sessions", e)
        }
    }

    private fun fetchActiveSessions() {
        try {
            val controllers =
                mediaSessionManager?.getActiveSessions(componentName) ?: emptyList()
            Log.d(TAG, "Active media sessions fetched: ${controllers.size} controllers found")
            onSessionChanged(controllers)
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied to access media sessions", e)
        }
    }

    private fun onSessionChanged(controllers: List<MediaController>) {
        Log.d(TAG, "Active media sessions changed: ${controllers.size} controllers found")

        activeControllers.forEach { it.unregisterCallback(mediaCallback) }
        activeControllers.clear()

        // Like the extension, which only tracks music.youtube.com tabs.
        val musicControllers =
            controllers.filter { it.packageName == YOUTUBE_MUSIC_PACKAGE }

        // Drop sessions whose controller is gone.
        val currentPackages = musicControllers.map { it.packageName }.toSet()
        sessionsByPackage.keys.retainAll(currentPackages)

        musicControllers.forEach { controller ->
            Log.d(TAG, "Registering callback for controller: ${controller.packageName}")
            controller.registerCallback(mediaCallback)
            activeControllers.add(controller)
            refreshController(controller)
        }
        syncWinner()
    }

    private fun refreshAllSessions() {
        activeControllers.forEach { refreshController(it) }
        syncWinner()
    }

    private fun refreshController(controller: MediaController) {
        val state = controller.toMusicState()
        if (state != null) {
            sessionsByPackage[controller.packageName] = state
        } else {
            sessionsByPackage.remove(controller.packageName)
        }
    }

    private fun syncWinner() {
        val winner = MusicStateLogic.selectWinner(sessionsByPackage.values)
        if (winner == null) {
            repository.clearMusicState()
        } else {
            repository.updateMusicState(winner)
            scope.launch { repository.syncToServer() }
        }
    }

    private fun MediaController.toMusicState(): MusicState? {
        val metadata = metadata ?: return null
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) return null

        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""

        // Only remote artwork URLs can be shared with the server; local
        // bitmaps/content URIs are device-private, so they are omitted.
        val artUri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
        val artwork = if (artUri?.startsWith("http") == true) {
            listOf(MediaImage(src = artUri))
        } else {
            emptyList()
        }

        return MusicState(
            client = ClientInfo(
                clientId = settingsStore.clientId,
                deviceId = settingsStore.deviceId
            ),
            metadata = MusicMetadata(
                title = title,
                artist = artist,
                album = album,
                artwork = artwork
            ),
            playbackState = MusicStateLogic.mapPlaybackState(
                playbackState?.state ?: PlaybackState.STATE_NONE
            )
        )
    }

    companion object {
        private const val TAG = "MusicTrackingService"
        const val YOUTUBE_MUSIC_PACKAGE = "com.google.android.apps.youtube.music"
    }
}

package net.rohitpatil.nowtuned.service

import android.content.ComponentName
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Base64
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
import java.io.ByteArrayOutputStream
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

    // Encoded artwork is cached per track so play/pause posts don't
    // re-encode the same bitmap.
    private var cachedArtworkKey: String? = null
    private var cachedArtwork: MediaImage? = null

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

        val artwork = extractArtwork(metadata, title, artist, album)
            ?.let { listOf(it) }
            ?: emptyList()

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

    /**
     * YouTube Music exposes artwork as a local [Bitmap] (its art URIs are
     * usually absent or device-local), which the server/widget cannot fetch.
     * Prefer a remote http(s) URI when present; otherwise downscale the
     * bitmap and share it as a JPEG data URI in [MediaImage.src] — the
     * server stores the string opaquely and widgets render `data:` images.
     */
    private fun extractArtwork(
        metadata: MediaMetadata,
        title: String,
        artist: String,
        album: String
    ): MediaImage? {
        val artUri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
        if (artUri?.startsWith("http") == true) {
            return MediaImage(src = artUri)
        }

        val cacheKey = "$title|$artist|$album"
        if (cacheKey == cachedArtworkKey) return cachedArtwork

        val bitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val image = bitmap?.toDataUriImage()
        cachedArtworkKey = cacheKey
        cachedArtwork = image
        if (image == null) {
            Log.d(TAG, "No shareable artwork for \"$title\" (no http URI or bitmap)")
        }
        return image
    }

    private fun Bitmap.toDataUriImage(): MediaImage? {
        return try {
            val longest = maxOf(width, height)
            val scaled = if (longest > MAX_ARTWORK_PX) {
                val scale = MAX_ARTWORK_PX.toFloat() / longest
                Bitmap.createScaledBitmap(
                    this,
                    (width * scale).toInt().coerceAtLeast(1),
                    (height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                this
            }
            val out = ByteArrayOutputStream()
            if (!scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                return null
            }
            val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            Log.d(
                TAG,
                "Sharing artwork as data URI: ${scaled.width}x${scaled.height}, " +
                    "${base64.length} base64 chars"
            )
            MediaImage(
                src = "data:image/jpeg;base64,$base64",
                sizes = "${scaled.width}x${scaled.height}",
                type = "image/jpeg"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encode artwork bitmap", e)
            null
        }
    }

    companion object {
        private const val TAG = "MusicTrackingService"
        private const val MAX_ARTWORK_PX = 512
        private const val JPEG_QUALITY = 80
        const val YOUTUBE_MUSIC_PACKAGE = "com.google.android.apps.youtube.music"
    }
}

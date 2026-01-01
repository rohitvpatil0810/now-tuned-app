package net.rohitpatil.nowtuned.service

import android.R
import android.content.ComponentName
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.util.Log

class MusicTrackingService : NotificationListenerService() {
    private var mediaSessionManager: MediaSessionManager? = null
    private val activeControllers = mutableSetOf<MediaController>()
    companion object {
        private const val TAG = "MusicTrackingService"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "MusicTrackingService created")
        setupMediaSessionManager()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "MusicTrackingService started")
        return START_STICKY
    }

    private fun setupMediaSessionManager() {
        mediaSessionManager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        val componentName = ComponentName(this, MusicTrackingService::class.java)
        try {
            // Register listener for future session changes
            mediaSessionManager?.addOnActiveSessionsChangedListener(
                { controllers -> onSessionChanged(controllers ?: emptyList()) },
                componentName
            )

            // Initial fetch of active sessions
            val controllers = mediaSessionManager?.getActiveSessions(componentName) ?: emptyList()
            Log.d(TAG, "Initial active media sessions fetched: ${controllers.size} controllers found")
            onSessionChanged(controllers)
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied to access media sessions", e)
        }
    }

    private fun onSessionChanged(controllers: List<MediaController>) {
        Log.d(TAG, "Active media sessions changed: ${controllers.size} controllers found")

        // Unregister previous callbacks
        activeControllers.forEach { it.unregisterCallback(mediaCallback) }
        activeControllers.clear()

        // Register new callbacks
        controllers.forEach { controller ->
            Log.d(TAG, "Registering callback for controller: ${controller.packageName}")
            controller.registerCallback(mediaCallback)
            activeControllers.add(controller)
        }
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            super.onMetadataChanged(metadata)
            Log.d(TAG, "Metadata changed: ${metadata}")
            logMetadata(metadata)
        }

        override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) {
            super.onPlaybackStateChanged(state)
            Log.d(TAG, "Playback state changed: ${state.toString()}")
        }
    }

    private fun logMetadata(metadata: MediaMetadata?) {
        if (metadata == null) {
            Log.d(TAG, "No metadata available")
            return
        }
        try {
            val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown Title"
            val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "Unknown Artist"
            val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "Unknown Album"
            // Get album art URL
            val artworkUri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)

            // Alternative: Get as bitmap if URI is not available
            val artworkBitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)

            Log.d(TAG, "Now Playing - Title: $title, Artist: $artist, Album: $album")
            Log.d(TAG, "Artwork URI: ${artworkUri ?: "No URI available"}")
            Log.d(TAG, "Artwork Bitmap: ${if (artworkBitmap != null) "Available (${artworkBitmap.width}x${artworkBitmap.height})" else "Not available"}")
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving metadata", e)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification listener connected")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "MusicTrackingService destroyed")
    }
}
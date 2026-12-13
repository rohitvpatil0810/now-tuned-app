package net.rohitpatil.nowtuned.data.repository

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.rohitpatil.nowtuned.data.local.SyncSettingsStore
import net.rohitpatil.nowtuned.data.model.MusicState
import net.rohitpatil.nowtuned.data.model.SyncStatus
import net.rohitpatil.nowtuned.data.remote.api.MusicSyncApi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mirrors the Chrome extension background worker: keeps the current winner
 * state, posts it to the sync server only when it changed (with the bearer
 * token from settings), and deletes it from the server when playback goes
 * away. Failed posts are not marked as sent, so the next update retries.
 */
@Singleton
class MusicStateRepository @Inject constructor(
    private val settingsStore: SyncSettingsStore,
    private val gson: Gson,
    private val okHttpClient: OkHttpClient
) : IMusicStateRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentMusicState = MutableStateFlow<MusicState?>(null)

    override val currentMusicState: Flow<MusicState?> = _currentMusicState.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus.IDLE)

    override val syncStatus: Flow<SyncStatus> = _syncStatus.asStateFlow()

    @Volatile
    private var lastSentState: MusicState? = null

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: MusicSyncApi? = null

    override fun updateMusicState(musicState: MusicState) {
        _currentMusicState.value = musicState
    }

    // Metadata and playback callbacks can fire together; serialize syncs so
    // the same state isn't POSTed twice concurrently.
    private val syncMutex = Mutex()

    override suspend fun syncToServer() = syncMutex.withLock { syncToServerLocked() }

    private suspend fun syncToServerLocked() {
        val state = _currentMusicState.value
        if (state == null) {
            deleteFromServer()
            return
        }
        if (settingsStore.privateSession) {
            _syncStatus.value = SyncStatus.PRIVATE
            return
        }
        if (state == lastSentState) return

        val token = settingsStore.token ?: run {
            _syncStatus.value = SyncStatus.NOT_CONFIGURED
            Log.e(TAG, "No sync token configured. Set one in the app settings.")
            return
        }
        _syncStatus.value = SyncStatus.SYNCING
        try {
            val response = apiFor(settingsStore.serverUrl)
                .updateMediaSession(state, "Bearer $token")
            if (response.isSuccessful) {
                lastSentState = state
                _syncStatus.value = SyncStatus.SYNCED
                Log.d(TAG, "Synced music state to ${settingsStore.serverUrl}")
            } else {
                _syncStatus.value = SyncStatus.FAILED
                Log.e(
                    TAG,
                    "Sync failed: HTTP ${response.code()} " +
                        "at ${settingsStore.serverUrl} (check URL/token)"
                )
            }
        } catch (e: Exception) {
            _syncStatus.value = SyncStatus.FAILED
            Log.e(TAG, "Sync failed at ${settingsStore.serverUrl}", e)
        }
    }

    override fun clearMusicState() {
        _currentMusicState.value = null
        scope.launch { syncMutex.withLock { deleteFromServer() } }
    }

    /**
     * Turning private mode on: persist it first (so no sync can slip in),
     * then delete the current synced state from the server.
     */
    override suspend fun enablePrivateSession(): Unit = syncMutex.withLock {
        settingsStore.setPrivateSession(true)
        _syncStatus.value = SyncStatus.PRIVATE
        deleteFromServer()
    }

    /**
     * Turning private mode off: clear the sent-state dedupe base so the
     * current state is posted to the server again right away.
     */
    override fun disablePrivateSession() {
        settingsStore.setPrivateSession(false)
        lastSentState = null
        _syncStatus.value = SyncStatus.IDLE
        scope.launch { syncToServer() }
    }

    private suspend fun deleteFromServer() {
        if (lastSentState == null) return
        val token = settingsStore.token ?: run {
            _syncStatus.value = if (settingsStore.privateSession) {
                SyncStatus.PRIVATE
            } else {
                SyncStatus.NOT_CONFIGURED
            }
            Log.e(TAG, "No sync token configured; cannot delete state from server")
            return
        }
        try {
            val response = apiFor(settingsStore.serverUrl)
                .deleteMediaSession(settingsStore.clientId, "Bearer $token")
            if (response.isSuccessful) {
                lastSentState = null
                _syncStatus.value = if (settingsStore.privateSession) {
                    SyncStatus.PRIVATE
                } else {
                    SyncStatus.IDLE
                }
                Log.d(TAG, "Deleted music state from ${settingsStore.serverUrl}")
            } else {
                if (!settingsStore.privateSession) {
                    _syncStatus.value = SyncStatus.FAILED
                }
                Log.e(TAG, "Delete failed: HTTP ${response.code()}")
            }
        } catch (e: Exception) {
            if (!settingsStore.privateSession) {
                _syncStatus.value = SyncStatus.FAILED
            }
            Log.e(TAG, "Delete failed at ${settingsStore.serverUrl}", e)
        }
    }

    private fun apiFor(baseUrl: String): MusicSyncApi {
        if (cachedApi != null && cachedBaseUrl == baseUrl) return cachedApi!!
        synchronized(this) {
            if (cachedApi != null && cachedBaseUrl == baseUrl) return cachedApi!!
            val api = Retrofit.Builder()
                .baseUrl(SyncSettingsStore.withTrailingSlash(baseUrl))
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(MusicSyncApi::class.java)
            cachedBaseUrl = baseUrl
            cachedApi = api
            return api
        }
    }

    companion object {
        private const val TAG = "MusicStateRepository"
    }
}

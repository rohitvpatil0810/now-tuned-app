package net.rohitpatil.nowtuned.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.rohitpatil.nowtuned.data.model.MusicState
import net.rohitpatil.nowtuned.data.remote.api.MusicSyncApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicStateRepository @Inject constructor(
    private val api: MusicSyncApi
) : IMusicStateRepository {

    private val _currentMusicState = MutableStateFlow<MusicState?>(null)

    override val currentMusicState: Flow<MusicState?> = _currentMusicState.asStateFlow()

    override fun updateMusicState(musicState: MusicState) {
        _currentMusicState.value = musicState
    }

    override suspend fun syncToServer() {
        TODO("Not yet implemented")
    }

    override fun clearMusicState() {
        TODO("Not yet implemented")
    }

}
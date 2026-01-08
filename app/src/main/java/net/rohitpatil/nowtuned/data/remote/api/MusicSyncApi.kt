package net.rohitpatil.nowtuned.data.remote.api

import net.rohitpatil.nowtuned.data.model.MusicState
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface MusicSyncApi {
    companion object {
        private const val UPDATE_MEDIA_SESSION = "/music-state"
        private const val DELETE_MEDIA_SESSION = "/music-state/delete"
    }

    @POST(UPDATE_MEDIA_SESSION)
    suspend fun updateMediaSession(
      @Body musicState: MusicState,
      @Header("X-API-Key") apiKey: String? = null
    ): Response<Unit>

    @DELETE(DELETE_MEDIA_SESSION)
    suspend fun deleteMediaSession(
        @Query("client_id") clientId: String,
        @Header("X-API-Key") apiKey: String? = null
    ): Response<Unit>
}
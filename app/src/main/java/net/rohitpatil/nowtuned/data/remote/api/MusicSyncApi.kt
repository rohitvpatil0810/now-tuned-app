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

    // The sync server only accepts writes carrying
    // "Authorization: Bearer <token>"; pass the full header value.
    @POST(UPDATE_MEDIA_SESSION)
    suspend fun updateMediaSession(
        @Body musicState: MusicState,
        @Header("Authorization") authorization: String
    ): Response<Unit>

    @DELETE(DELETE_MEDIA_SESSION)
    suspend fun deleteMediaSession(
        @Query("clientId") clientId: String,
        @Header("Authorization") authorization: String
    ): Response<Unit>
}

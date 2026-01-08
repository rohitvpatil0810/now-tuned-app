package net.rohitpatil.nowtuned.data.model

import com.google.gson.annotations.SerializedName

data class ClientInfo(
    val clientId: String,
    val clientType: String = DEFAULT_CLIENT_TYPE,
    @SerializedName("deviceID")
    val deviceId: String
) {
    companion object {
        const val DEFAULT_CLIENT_TYPE = "android"
    }
}

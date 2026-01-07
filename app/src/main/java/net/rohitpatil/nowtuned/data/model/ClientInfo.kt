package net.rohitpatil.nowtuned.data.model

data class ClientInfo(
    val clientId: String,
    val clientType: String = DEFAULT_CLIENT_TYPE,
    val deviceId: String
) {
    companion object {
        const val DEFAULT_CLIENT_TYPE = "android"
    }
}

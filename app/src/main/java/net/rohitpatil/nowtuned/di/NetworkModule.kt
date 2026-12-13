package net.rohitpatil.nowtuned.di

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import net.rohitpatil.nowtuned.BuildConfig
import net.rohitpatil.nowtuned.data.model.MusicPlaybackState
import net.rohitpatil.nowtuned.data.remote.serializer.MusicPlaybackStateAdapter
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

// No Retrofit provider here: the server URL is a runtime setting, so
// MusicStateRepository builds (and caches) a Retrofit instance per base URL.
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideHttpLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            // BASIC only: BODY/HEADERS would dump the bearer token and
            // base64 artwork payloads into logcat.
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideMusicPlaybackStateAdapter(): MusicPlaybackStateAdapter {
        return MusicPlaybackStateAdapter()
    }

    @Provides
    @Singleton
    fun provideGson(
        musicPlaybackStateAdapter: MusicPlaybackStateAdapter
    ): Gson {
        return GsonBuilder()
            .registerTypeAdapter(
                MusicPlaybackState::class.java,
                musicPlaybackStateAdapter
            )
            .create()
    }
}

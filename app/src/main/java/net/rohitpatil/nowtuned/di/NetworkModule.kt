package net.rohitpatil.nowtuned.di

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import net.rohitpatil.nowtuned.data.remote.api.MusicSyncApi
import net.rohitpatil.nowtuned.data.remote.serializer.MusicPlaybackStateAdapter
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton
import net.rohitpatil.nowtuned.BuildConfig
import net.rohitpatil.nowtuned.data.model.MusicPlaybackState
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideHttpLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        loggingInterceptor: HttpLoggingInterceptor
    ): okhttp3.OkHttpClient {
        return okhttp3.OkHttpClient.Builder()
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

    @Provides
    @Singleton
    fun provideRetrofit(
        gson: Gson,
        okHttpClient: OkHttpClient
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.nowtuned.net/") // Example base URL
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideMusicSyncApi(retrofit: Retrofit): MusicSyncApi {
        return retrofit.create(MusicSyncApi::class.java)
    }
}
package net.rohitpatil.nowtuned.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import net.rohitpatil.nowtuned.data.repository.IMusicStateRepository
import net.rohitpatil.nowtuned.data.repository.MusicStateRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMusicStateRepository(
        musicStateRepository: MusicStateRepository
    ): IMusicStateRepository
}

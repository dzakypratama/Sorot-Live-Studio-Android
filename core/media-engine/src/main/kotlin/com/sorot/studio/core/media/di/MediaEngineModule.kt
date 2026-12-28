package com.sorot.studio.core.media.di

import com.sorot.studio.core.media.LiveStreamEngine
import com.sorot.studio.core.media.RootEncoderStreamEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaEngineModule {

    @Binds
    @Singleton
    abstract fun bindLiveStreamEngine(impl: RootEncoderStreamEngine): LiveStreamEngine
}

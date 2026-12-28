package com.sorot.studio.di

import com.sorot.studio.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppConfigModule {

    @Provides
    @Singleton
    @Named("tiktok_client_key")
    fun provideTikTokClientKey(): String = BuildConfig.TIKTOK_CLIENT_KEY

    @Provides
    @Singleton
    @Named("tiktok_redirect_uri")
    fun provideTikTokRedirectUri(): String = BuildConfig.TIKTOK_REDIRECT_URI

    @Provides
    @Singleton
    @Named("sorot_api_base_url")
    fun provideSorotApiBaseUrl(): String = BuildConfig.SOROT_API_BASE_URL

    @Provides
    @Singleton
    @Named("is_debug_build")
    fun provideIsDebugBuild(): Boolean = BuildConfig.DEBUG
}

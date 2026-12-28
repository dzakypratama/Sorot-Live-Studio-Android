package com.sorot.studio.core.network.di

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.sorot.studio.core.common.DefaultDispatcherProvider
import com.sorot.studio.core.common.DispatcherProvider
import com.sorot.studio.core.common.SystemTimeProvider
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.ModerationRepository
import com.sorot.studio.core.network.api.SorotApiService
import com.sorot.studio.core.network.auth.AuthHeaderInterceptor
import com.sorot.studio.core.network.auth.SorotAuthAuthenticator
import com.sorot.studio.core.network.auth.TikTokAuthRepositoryImpl
import com.sorot.studio.core.network.moderation.ModerationRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideNetworkJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authHeaderInterceptor: AuthHeaderInterceptor,
        authenticator: SorotAuthAuthenticator,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(authHeaderInterceptor)
        .authenticator(authenticator)
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
        @Named("sorot_api_base_url") baseUrl: String,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl.ensureTrailingSlash())
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideSorotApiService(retrofit: Retrofit): SorotApiService =
        retrofit.create(SorotApiService::class.java)

    private fun String.ensureTrailingSlash(): String = if (endsWith("/")) this else "$this/"
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkBindingsModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: TikTokAuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindModerationRepository(impl: ModerationRepositoryImpl): ModerationRepository

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(impl: DefaultDispatcherProvider): DispatcherProvider

    @Binds
    @Singleton
    abstract fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider
}

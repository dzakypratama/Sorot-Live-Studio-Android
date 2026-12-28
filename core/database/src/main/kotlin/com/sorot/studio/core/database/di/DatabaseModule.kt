package com.sorot.studio.core.database.di

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.sorot.studio.core.database.SorotDatabase
import com.sorot.studio.core.database.dao.BlockedKeywordDao
import com.sorot.studio.core.database.dao.BroadcastHistoryDao
import com.sorot.studio.core.database.dao.OverlayPresetDao
import com.sorot.studio.core.database.dao.TelemetrySnapshotDao
import com.sorot.studio.core.database.repository.DataStorePreferencesRepository
import com.sorot.studio.core.database.repository.RoomBroadcastHistoryRepository
import com.sorot.studio.core.database.repository.RoomOverlayPresetRepository
import com.sorot.studio.core.database.repository.VaultCredentialRepository
import com.sorot.studio.core.database.vault.CryptoBox
import com.sorot.studio.core.database.vault.TinkAndroidCryptoBox
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.CredentialRepository
import com.sorot.studio.core.domain.repository.OverlayPresetRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.sorotDataStore: DataStore<Preferences> by preferencesDataStore(name = "sorot_preferences")

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSorotDatabase(@ApplicationContext context: Context): SorotDatabase =
        Room.databaseBuilder(context, SorotDatabase::class.java, "sorot_studio.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideBroadcastHistoryDao(db: SorotDatabase): BroadcastHistoryDao = db.broadcastHistoryDao()

    @Provides
    fun provideTelemetrySnapshotDao(db: SorotDatabase): TelemetrySnapshotDao = db.telemetrySnapshotDao()

    @Provides
    fun provideBlockedKeywordDao(db: SorotDatabase): BlockedKeywordDao = db.blockedKeywordDao()

    @Provides
    fun provideOverlayPresetDao(db: SorotDatabase): OverlayPresetDao = db.overlayPresetDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.sorotDataStore

    @Provides
    @Singleton
    fun provideVaultPreferences(@ApplicationContext context: Context): SharedPreferences =
        context.getSharedPreferences("sorot_encrypted_vault_store", Context.MODE_PRIVATE)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {

    @Binds
    @Singleton
    abstract fun bindCryptoBox(impl: TinkAndroidCryptoBox): CryptoBox

    @Binds
    @Singleton
    abstract fun bindCredentialRepository(impl: VaultCredentialRepository): CredentialRepository

    @Binds
    @Singleton
    abstract fun bindBroadcastHistoryRepository(impl: RoomBroadcastHistoryRepository): BroadcastHistoryRepository

    @Binds
    @Singleton
    abstract fun bindOverlayPresetRepository(impl: RoomOverlayPresetRepository): OverlayPresetRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: DataStorePreferencesRepository): PreferencesRepository
}

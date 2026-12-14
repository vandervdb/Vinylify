package org.vander.android.vinylify.di

import android.content.Context
import co.touchlab.kermit.Logger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.vander.android.vinylify.data.playlist.FilePlaylistIndexStore
import org.vander.android.vinylify.data.playlist.PlaylistIndexStore
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PlaylistIndexModule {
    @Provides
    @Singleton
    fun providePlaylistIndexStore(
        @ApplicationContext context: Context,
        logger: Logger,
    ): PlaylistIndexStore = FilePlaylistIndexStore(File(context.noBackupFilesDir, "playlist_index.json"), logger)
}

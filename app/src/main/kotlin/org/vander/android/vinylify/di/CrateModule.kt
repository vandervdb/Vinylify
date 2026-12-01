package org.vander.android.vinylify.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.vander.android.vinylify.data.crate.CrateDatabase
import org.vander.android.vinylify.data.crate.CrateStore
import org.vander.android.vinylify.data.crate.RoomCrateStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CrateModule {
    @Binds
    abstract fun bindCrateStore(store: RoomCrateStore): CrateStore

    companion object {
        @Provides
        @Singleton
        fun provideCrateDatabase(
            @ApplicationContext context: Context,
        ): CrateDatabase =
            Room
                .databaseBuilder(context, CrateDatabase::class.java, "crate.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}

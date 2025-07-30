package com.example.watchbook.di

import android.content.Context
import androidx.room.Room
import com.example.watchbook.data.local.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "watchbook_database"
        )
        .fallbackToDestructiveMigration() // Allow schema changes during development
        .build()
    }

    @Provides
    fun provideMovieDao(database: AppDatabase) = database.movieDao()

    @Provides
    fun provideRemoteKeysDao(database: AppDatabase) = database.remoteKeysDao()
    
    @Provides
    fun provideWatchedMovieDao(database: AppDatabase) = database.watchedMovieDao()
}
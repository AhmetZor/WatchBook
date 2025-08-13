package com.example.watchbook.di

import android.content.Context
import androidx.room.Room
import com.example.watchbook.data.local.AppDatabase
import com.example.watchbook.data.local.dao.MovieStatusDao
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
        ).build()
    }

    @Provides
    @Singleton
    fun provideMovieStatusDao(database: AppDatabase) = database.movieStatusDao()
}
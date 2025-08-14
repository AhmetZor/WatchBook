package com.example.watchbook.di

import com.example.watchbook.data.repository.MovieRepositoryImpl
import com.example.watchbook.data.repository.GenresRepositoryImpl
import com.example.watchbook.data.repository.SearchRepositoryImpl
import com.example.watchbook.domain.repository.MovieRepository
import com.example.watchbook.domain.repository.GenresRepository
import com.example.watchbook.domain.repository.SearchRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMovieRepository(
        impl: MovieRepositoryImpl
    ): MovieRepository

    @Binds
    @Singleton
    abstract fun bindSearchRepository(
        impl: SearchRepositoryImpl
    ): SearchRepository

    @Binds
    @Singleton
    abstract fun bindGenresRepository(
        impl: GenresRepositoryImpl
    ): GenresRepository
}

package com.example.watchbook.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.watchbook.data.local.entity.MovieStatusEntity
import com.example.watchbook.data.local.entity.WatchState
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieStatusDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedMovie(watchedMovie: MovieStatusEntity)
    
    @Query("DELETE FROM movie_status WHERE movieId = :movieId")
    suspend fun removeWatchedMovie(movieId: Int)
    
    @Query("SELECT EXISTS(SELECT 1 FROM movie_status WHERE movieId = :movieId)")
    suspend fun isMovieWatched(movieId: Int): Boolean
    
    @Query("SELECT watchState FROM movie_status WHERE movieId = :movieId")
    suspend fun getMovieWatchState(movieId: Int): WatchState?
    
    @Query("SELECT movieId FROM movie_status WHERE watchState = :watchState")
    fun getMovieIdsByWatchState(watchState: WatchState): Flow<List<Int>>
    
    @Query("SELECT movieId FROM movie_status")
    fun getWatchedMovieIds(): Flow<List<Int>>
    
    @Query("SELECT COUNT(*) FROM movie_status WHERE watchState = :watchState")
    fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int>
    
    @Query("SELECT COUNT(*) FROM movie_status")
    fun getWatchedMoviesCount(): Flow<Int>
    
    @Query("SELECT * FROM movie_status ORDER BY watchedAt DESC")
    fun getAllWatchedMovies(): Flow<List<MovieStatusEntity>>
    
    @Query("DELETE FROM movie_status")
    suspend fun clearAllWatchedMovies()
    
    // Note: getMoviesByWatchState and getWatchedMoviesWithDetails methods removed
    // because they required JOIN with the deleted movies table
    // These methods will need to be implemented differently in the repository
    // by fetching movie details from the API and combining with watch states
}
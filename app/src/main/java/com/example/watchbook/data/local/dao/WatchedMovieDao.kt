package com.example.watchbook.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.watchbook.data.local.entity.MovieEntity
import com.example.watchbook.data.local.entity.WatchedMovieEntity
import com.example.watchbook.data.local.entity.WatchState
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchedMovieDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedMovie(watchedMovie: WatchedMovieEntity)
    
    @Query("DELETE FROM watched_movies WHERE movieId = :movieId")
    suspend fun removeWatchedMovie(movieId: Int)
    
    @Query("SELECT EXISTS(SELECT 1 FROM watched_movies WHERE movieId = :movieId)")
    suspend fun isMovieWatched(movieId: Int): Boolean
    
    @Query("SELECT watchState FROM watched_movies WHERE movieId = :movieId")
    suspend fun getMovieWatchState(movieId: Int): WatchState?
    
    @Query("SELECT movieId FROM watched_movies WHERE watchState = :watchState")
    fun getMovieIdsByWatchState(watchState: WatchState): Flow<List<Int>>
    
    @Query("SELECT movieId FROM watched_movies")
    fun getWatchedMovieIds(): Flow<List<Int>>
    
    @Query("SELECT COUNT(*) FROM watched_movies WHERE watchState = :watchState")
    fun getMoviesCountByWatchState(watchState: WatchState): Flow<Int>
    
    @Query("SELECT COUNT(*) FROM watched_movies")
    fun getWatchedMoviesCount(): Flow<Int>
    
    @Query("SELECT * FROM watched_movies ORDER BY watchedAt DESC")
    fun getAllWatchedMovies(): Flow<List<WatchedMovieEntity>>
    
    @Query("DELETE FROM watched_movies")
    suspend fun clearAllWatchedMovies()
    
    @Query("""
        SELECT m.* FROM movies m 
        INNER JOIN watched_movies w ON m.id = w.movieId 
        WHERE w.watchState = :watchState
        ORDER BY w.watchedAt DESC
    """)
    fun getMoviesByWatchState(watchState: WatchState): Flow<List<MovieEntity>>
    
    @Query("""
        SELECT m.* FROM movies m 
        INNER JOIN watched_movies w ON m.id = w.movieId 
        ORDER BY w.watchedAt DESC
    """)
    fun getWatchedMoviesWithDetails(): Flow<List<MovieEntity>>
}
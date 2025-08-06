package com.example.watchbook.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.watchbook.data.local.entity.MovieEntity

@Dao
interface MovieDao {

    @Query("SELECT * FROM movies WHERE category = :category ORDER BY pageOrder ASC")
    fun pagingSource(category: String): PagingSource<Int, MovieEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(movies: List<MovieEntity>)

    @Query("DELETE FROM movies WHERE category = :category")
    suspend fun clearCategory(category: String)
    
    @Query("SELECT * FROM movies WHERE id = :movieId LIMIT 1")
    suspend fun getMovieById(movieId: Int): MovieEntity?
    
    @Query("SELECT * FROM movies WHERE category = :category ORDER BY pageOrder ASC LIMIT :limit")
    suspend fun getMoviesByCategory(category: String, limit: Int): List<MovieEntity>
}
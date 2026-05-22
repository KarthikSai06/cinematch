package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieDao {
    @Query("SELECT * FROM watchlist_movies ORDER BY timestamp DESC")
    fun getAllWatchlist(): Flow<List<MovieEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovie(movie: MovieEntity)

    @Query("DELETE FROM watchlist_movies WHERE title = :title")
    suspend fun deleteMovieByTitle(title: String)

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist_movies WHERE title = :title)")
    fun isMovieSavedFlow(title: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRating(rating: MovieRatingEntity)

    @Query("SELECT * FROM movie_ratings WHERE title = :title LIMIT 1")
    suspend fun getRatingByTitle(title: String): MovieRatingEntity?

    @Query("SELECT * FROM movie_ratings ORDER BY timestamp DESC")
    fun getAllRatingsFlow(): Flow<List<MovieRatingEntity>>

    @Query("DELETE FROM movie_ratings WHERE title = :title")
    suspend fun deleteRatingByTitle(title: String)
}

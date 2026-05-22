package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Movie

@Entity(tableName = "watchlist_movies")
data class MovieEntity(
    @PrimaryKey val title: String,
    val year: String,
    val director: String,
    val description: String,
    val genres: String, // Comma-separated list of genres
    val rating: Double,
    val duration: String,
    val matchPercentage: Int,
    val platforms: String, // Comma-separated list of platforms
    val reason: String, // Curated reason why it matched the prompt
    val moodTags: String, // Comma-separated list of mood tags
    val posterKeyword: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Extension functions to transform between Domain Model and Room Entities easily.
 */
fun Movie.toEntity(): MovieEntity {
    return MovieEntity(
        title = this.title,
        year = this.year,
        director = this.director,
        description = this.description,
        genres = this.genres.joinToString(","),
        rating = this.rating,
        duration = this.duration,
        matchPercentage = this.matchPercentage,
        platforms = this.platforms.joinToString(","),
        reason = this.reason,
        moodTags = this.moodTags.joinToString(","),
        posterKeyword = this.posterKeyword
    )
}

fun MovieEntity.toDomain(): Movie {
    return Movie(
        title = this.title,
        year = this.year,
        director = this.director,
        description = this.description,
        genres = if (this.genres.isEmpty()) emptyList() else this.genres.split(","),
        rating = this.rating,
        duration = this.duration,
        matchPercentage = this.matchPercentage,
        platforms = if (this.platforms.isEmpty()) emptyList() else this.platforms.split(","),
        reason = this.reason,
        moodTags = if (this.moodTags.isEmpty()) emptyList() else this.moodTags.split(","),
        posterKeyword = this.posterKeyword
    )
}

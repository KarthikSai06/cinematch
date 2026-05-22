package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "movie_ratings")
data class MovieRatingEntity(
    @PrimaryKey val title: String,
    val rating: Int, // User rating (1 to 5 stars)
    val review: String, // Optional user-written short review
    val timestamp: Long = System.currentTimeMillis()
)

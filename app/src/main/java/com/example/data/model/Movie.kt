package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Movie(
    val title: String,
    val year: String,
    val director: String,
    val description: String,
    val genres: List<String>,
    val rating: Double,
    val duration: String,
    val matchPercentage: Int,
    val platforms: List<String>,
    val reason: String,
    val moodTags: List<String>,
    val posterKeyword: String
)

/**
 * Maps the movie's genre or visual keyword to a hand-picked, high-density,
 * atmospheric Unsplash cinematic backdrop, ensuring consistent loading of beautiful movie-hall themes.
 */
fun getPosterUrlForMovie(movie: Movie): String {
    val text = (movie.title + " " + movie.posterKeyword + " " + movie.genres.joinToString(" ")).lowercase()
    return when {
        "anime" in text || "animation" in text || "animated" in text || "spirited" in text -> {
            "https://images.unsplash.com/photo-1578632767115-351597cf2477?q=80&w=600&auto=format&fit=crop" // Whimsical magical neon anime sky
        }
        "cyberpunk" in text || "sci" in text || "star" in text || "space" in text || "galaxy" in text || "interstellar" in text || "future" in text || "neon" in text -> {
            "https://images.unsplash.com/photo-1506703719100-a0f3a48c0f86?q=80&w=600&auto=format&fit=crop" // Ambient galactic cinematic mist
        }
        "action" in text || "thrill" in text || "chase" in text || "car" in text || "fast" in text || "speed" in text || "fight" in text || "weapon" in text -> {
            "https://images.unsplash.com/photo-1542282088-72c9c27ed0cd?q=80&w=600&auto=format&fit=crop" // Motion blurred cinematic velocity tail-lights
        }
        "comedy" in text || "funny" in text || "parody" in text || "joke" in text || "laugh" in text -> {
            "https://images.unsplash.com/photo-1509281373149-e957c6296406?q=80&w=600&auto=format&fit=crop" // Vibrant artistic neon marquee letters
        }
        "horror" in text || "scary" in text || "creepy" in text || "ghost" in text || "zombie" in text || "dark" in text -> {
            "https://images.unsplash.com/photo-1509248961158-e54f6934749c?q=80&w=600&auto=format&fit=crop" // Dark eerie foggy moonlit silhouettes
        }
        "drama" in text || "romance" in text || "love" in text || "warm" in text || "cozy" in text || "indie" in text || "heart" in text || "sad" in text -> {
            "https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?q=80&w=600&auto=format&fit=crop" // Warm vintage theater velvet cinema lighting
        }
        else -> {
            // General premium cinematic backdrop: retro stage lights / cinema projector ambient haze
            "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?q=80&w=600&auto=format&fit=crop"
        }
    }
}

package com.example.data.repository

import com.example.BuildConfig
import com.example.data.api.Content
import com.example.data.api.GenerateContentRequest
import com.example.data.api.GenerationConfig
import com.example.data.api.Part
import com.example.data.api.RetrofitClient
import com.example.data.local.MovieDao
import com.example.data.local.MovieEntity
import com.example.data.local.MovieRatingEntity
import com.example.data.local.toEntity
import com.example.data.model.Movie
import com.example.data.model.SearchFilters
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MovieRepository(private val movieDao: MovieDao) {

    // Retrieve saved watchlist from database
    val watchlist: Flow<List<MovieEntity>> = movieDao.getAllWatchlist()

    suspend fun saveToWatchlist(movie: Movie) = withContext(Dispatchers.IO) {
        val entity = movie.toEntity()
        movieDao.insertMovie(entity)
    }

    suspend fun removeFromWatchlist(title: String) = withContext(Dispatchers.IO) {
        movieDao.deleteMovieByTitle(title)
    }

    // Retrieve all ratings/reviews from database
    val allRatings: Flow<List<MovieRatingEntity>> = movieDao.getAllRatingsFlow()

    suspend fun getRatingByTitle(title: String): MovieRatingEntity? = withContext(Dispatchers.IO) {
        movieDao.getRatingByTitle(title)
    }

    suspend fun saveRating(title: String, rating: Int, review: String) = withContext(Dispatchers.IO) {
        movieDao.insertRating(MovieRatingEntity(title, rating, review))
    }

    suspend fun deleteRatingByTitle(title: String) = withContext(Dispatchers.IO) {
        movieDao.deleteRatingByTitle(title)
    }

    fun isMovieSavedFlow(title: String): Flow<Boolean> {
        return movieDao.isMovieSavedFlow(title)
    }

    /**
     * Contacts the Gemini 3.5 Flash model, provides system parameters,
     * and request structured Movie suggestions based on the user's cinematic request.
     */
    suspend fun recommendMovies(
        userQuery: String,
        filters: SearchFilters,
        previousRatings: List<MovieRatingEntity>,
        apiKey: String
    ): List<Movie> = withContext(Dispatchers.IO) {
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            throw IllegalStateException("Gemini API Key is missing. Please toggle Demo Mode ON, or configure a valid API Key in the Settings panel.")
        }

        val systemPrompt = """
            You are CineMuse, a highly artistic, sophisticated, and deeply knowledgeable cinematic cinephile matchmaking assistant. 
            Your goal is to recommend a list of EXACTLY 4 to 6 films based on the user's aesthetic query. 
            You MUST output a JSON array of objects conforming EXACTLY to this structure. Do not include any normal conversational text, intro, or outro. Just output the raw JSON array:
            [
              {
                "title": "Movie Title",
                "year": "Release Year (e.g., 2021)",
                "director": "Director Name",
                "description": "Engaging, artistic, and visually captivating 2-sentence synopsis emphasizing the film's visual and narrative beauty.",
                "genres": ["Genre1", "Genre2"],
                "rating": 8.7,
                "duration": "e.g., 2h 5m",
                "matchPercentage": 96,
                "platforms": ["Netflix", "Prime Video", "Disney+"],
                "reason": "A highly tailored, compelling, and gorgeous explanation of EXACTLY why this film matches the cinematic mood or streaming platform specified in the user's query.",
                "moodTags": ["Atmospheric", "Mind-bending", "Visually Stunning"],
                "posterKeyword": "A precise visual keyword to search for photographic backdrop vibes relative to this film, e.g., 'anime', 'synthwave', 'noir', 'neon', 'cyberpunk', 'nature', 'drama'"
              }
            ]
            It is critical that the films actually match the query. Mix visually stunning, legendary masterpieces with hidden indie art-house gems!
            If MPAA ratings, moods, year ranges, or cast filters are specified, you MUST strictly filter candidates to meet those criteria.
        """.trimIndent()

        // Formulate filters block
        val filterInstructions = StringBuilder()
        if (filters.minYear.isNotEmpty() || filters.maxYear.isNotEmpty()) {
            val min = if (filters.minYear.isNotEmpty()) filters.minYear else "any"
            val max = if (filters.maxYear.isNotEmpty()) filters.maxYear else "any"
            filterInstructions.append("- Release Year: Must be between $min and $max.\n")
        }
        if (filters.actorOrDirector.isNotEmpty()) {
            filterInstructions.append("- Cast & Crew: Must feature, direct or relate to actor or director: \"${filters.actorOrDirector}\".\n")
        }
        if (filters.selectedMpaaRatings.isNotEmpty()) {
            filterInstructions.append("- MPAA Ratings (strictly limit to film ratings in this set): ${filters.selectedMpaaRatings.joinToString(", ")}.\n")
        }
        if (filters.selectedMoods.isNotEmpty()) {
            filterInstructions.append("- Moods/Vibe (Recommend movies matching or having similar moods to these): ${filters.selectedMoods.joinToString(", ")}.\n")
        }

        val filterPrompt = if (filterInstructions.isNotEmpty()) {
            "CRITICAL: The recommended movies MUST obey these filters:\n$filterInstructions\n"
        } else {
            ""
        }

        // Formulate ratings block for personalization
        val ratingsPrompt = if (previousRatings.isNotEmpty()) {
            "User's movie rating & review history (personalization guidance):\n" +
            previousRatings.joinToString("\n") { 
                "- \"${it.title}\" is rated ${it.rating}/5 stars. ${if (it.review.isNotBlank()) "User's review: \"${it.review}\"" else ""}"
            } + "\nPersonalization Instructions: Recommend movies similar in atmosphere, style, genre or tone for items rated highly (4-5 stars) and avoid recommending anything similar to items rated poorly (1-2 stars).\n"
        } else {
            ""
        }

        val fullPrompt = """
            Recommend movies for user query: "$userQuery"
            
            $filterPrompt
            $ratingsPrompt
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = fullPrompt)))
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.5f
            ),
            systemInstruction = Content(parts = listOf(Part(text = systemPrompt)))
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: throw Exception("Empty recommendation returned from Gemini service.")

            // Format, clean and parse JSON
            val cleanedJsonText = cleanJsonText(jsonText)
            val moshi = RetrofitClient.moshiInstance
            val listType = Types.newParameterizedType(List::class.java, Movie::class.java)
            val adapter = moshi.adapter<List<Movie>>(listType)

            adapter.fromJson(cleanedJsonText) ?: emptyList()
        } catch (e: Exception) {
            throw e
        }
    }

    /**
     * Generates extremely clean mock/demo recommendation results matching genres/tags
     * from the pool of trending, new releases and genre movies.
     */
    fun generateMockRecommendations(
        userQuery: String,
        filters: SearchFilters
    ): List<Movie> {
        val pool = (getTrendingMovies() + getNewReleases() + 
                    getDiscoverGenreMovies("sci-fi") + 
                    getDiscoverGenreMovies("cozy & indie") + 
                    getDiscoverGenreMovies("anime") + 
                    getDiscoverGenreMovies("horror")).distinctBy { it.title }
        
        val queryLower = userQuery.lowercase()
        val queryKeywords = queryLower.split(Regex("\\s+")).filter { it.length > 2 }
        
        // Filter pool by keywords if matching
        var matches = pool.filter { movie ->
            queryKeywords.any { keyword ->
                movie.title.lowercase().contains(keyword) ||
                movie.description.lowercase().contains(keyword) ||
                movie.genres.any { it.lowercase().contains(keyword) } ||
                movie.moodTags.any { it.lowercase().contains(keyword) }
            }
        }
        
        if (matches.isEmpty()) {
            matches = pool
        }
        
        // Apply filters
        var filtered = matches
        if (filters.minYear.isNotEmpty()) {
            val min = filters.minYear.toIntOrNull() ?: 0
            filtered = filtered.filter { (it.year.toIntOrNull() ?: 0) >= min }
        }
        if (filters.maxYear.isNotEmpty()) {
            val max = filters.maxYear.toIntOrNull() ?: Int.MAX_VALUE
            filtered = filtered.filter { (it.year.toIntOrNull() ?: 0) <= max }
        }
        if (filters.selectedMoods.isNotEmpty()) {
            filtered = filtered.filter { movie ->
                movie.moodTags.any { mood -> 
                    filters.selectedMoods.any { selected -> selected.equals(mood, ignoreCase = true) }
                }
            }
        }
        
        if (filtered.isEmpty()) {
            filtered = pool
        }
        
        return filtered.shuffled().take(4)
    }

    /**
     * Cleans up potential markdown code block anchors around the JSON response
     */
    private fun cleanJsonText(text: String): String {
        var clean = text.trim()
        if (clean.startsWith("```json")) {
            clean = clean.substring("```json".length)
        } else if (clean.startsWith("```")) {
            clean = clean.substring("```".length)
        }
        if (clean.endsWith("```")) {
            clean = clean.substring(0, clean.length - "```".length)
        }
        return clean.trim()
    }

    /**
     * Pre-populated wide collection of curated Trending Movies for the Discover Tab.
     */
    fun getTrendingMovies(): List<Movie> {
        return listOf(
            Movie(
                title = "Dune: Part Two",
                year = "2024",
                director = "Denis Villeneuve",
                description = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
                genres = listOf("Sci-Fi", "Adventure", "Epic"),
                rating = 9.2,
                duration = "2h 46m",
                matchPercentage = 98,
                platforms = listOf("Max", "Prime Video"),
                reason = "As one of the most visually breathtaking sci-fi epics of our generation, it matches your love for massive world-building.",
                moodTags = listOf("Epic", "Atmospheric", "Visually Stunning"),
                posterKeyword = "cyberpunk"
            ),
            Movie(
                title = "Oppenheimer",
                year = "2023",
                director = "Christopher Nolan",
                description = "The story of American scientist J. Robert Oppenheimer and his role in the development of the atomic bomb.",
                genres = listOf("Drama", "Biography", "History"),
                rating = 8.9,
                duration = "3h 0m",
                matchPercentage = 95,
                platforms = listOf("Prime Video", "Peacock"),
                reason = "A deeply intellectual and cinematic triumph exploring complex moral weight and brilliant cinematography.",
                moodTags = listOf("Thought-Provoking", "Gritty", "Atmospheric"),
                posterKeyword = "drama"
            ),
            Movie(
                title = "Spider-Man: Across the Spider-Verse",
                year = "2023",
                director = "Kemp Powers",
                description = "Miles Morales catapults across the Multiverse, where he encounters a team of Spider-People charged with protecting its existence.",
                genres = listOf("Animation", "Action", "Adventure"),
                rating = 9.0,
                duration = "2h 20m",
                matchPercentage = 97,
                platforms = listOf("Netflix"),
                reason = "A visual masterpiece that redefines the animated medium with mind-bending artistic color and motion design.",
                moodTags = listOf("Mind-Bending", "Visually Stunning", "Uplifting"),
                posterKeyword = "anime"
            ),
            Movie(
                title = "Everything Everywhere All at Once",
                year = "2022",
                director = "Daniel Kwan",
                description = "A middle-aged Chinese immigrant is swept up into an insane adventure in which she alone can save existence by exploring alternate universes.",
                genres = listOf("Sci-Fi", "Action", "Comedy"),
                rating = 8.7,
                duration = "2h 19m",
                matchPercentage = 94,
                platforms = listOf("Max", "Prime Video"),
                reason = "Blending absolute absurdism with profound emotional truth, it's a stellar visual roller coaster.",
                moodTags = listOf("Mind-Bending", "Uplifting", "Thought-Provoking"),
                posterKeyword = "neon"
            )
        )
    }

    /**
     * Curated New Releases movie shelf.
     */
    fun getNewReleases(): List<Movie> {
        return listOf(
            Movie(
                title = "Challengers",
                year = "2024",
                director = "Luca Guadagnino",
                description = "Three players who knew each other when they were teenagers compete in a tennis tournament to be the world-famous grand slam winner.",
                genres = listOf("Drama", "Romance", "Sport"),
                rating = 7.8,
                duration = "2h 11m",
                matchPercentage = 91,
                platforms = listOf("Prime Video"),
                reason = "A masterclass in tension, kinetic camera movement, and an electric techno soundtrack that feels incredibly fresh.",
                moodTags = listOf("Thrilling", "Atmospheric", "Romantic"),
                posterKeyword = "drama"
            ),
            Movie(
                title = "Civil War",
                year = "2024",
                director = "Alex Garland",
                description = "A journey across a dystopian future America, following a team of military-embedded journalists as they race against time to reach DC.",
                genres = listOf("Action", "Thriller", "Sci-Fi"),
                rating = 7.6,
                duration = "1h 49m",
                matchPercentage = 89,
                platforms = listOf("Max"),
                reason = "A gritty, immersive, and uncompromising perspective on conflict seen through the lens of battlefield photographers.",
                moodTags = listOf("Gritty", "Thrilling", "Atmospheric"),
                posterKeyword = "chase"
            ),
            Movie(
                title = "Furiosa: A Mad Max Saga",
                year = "2024",
                director = "George Miller",
                description = "The origin story of renegade warrior Furiosa before her encounter and alliance with Mad Max in the Wasteland.",
                genres = listOf("Action", "Adventure", "Sci-Fi"),
                rating = 8.0,
                duration = "2h 28m",
                matchPercentage = 93,
                platforms = listOf("Max", "Prime Video"),
                reason = "George Miller returns with a high-velocity, orange-drenched operational heavy metal visual marvel.",
                moodTags = listOf("Epic", "Visually Stunning", "Gritty"),
                posterKeyword = "chase"
            ),
            Movie(
                title = "Perfect Days",
                year = "2023",
                director = "Wim Wenders",
                description = "Hirayama seems utterly content with his simple life as a cleaner of toilets in Tokyo. Outside of his structured routine he enjoys music and books.",
                genres = listOf("Drama", "Indie"),
                rating = 8.3,
                duration = "2h 4m",
                matchPercentage = 92,
                platforms = listOf("Hulu"),
                reason = "A gentle, deeply cozy, and philosophical exploration of finding beautiful magic in everyday life.",
                moodTags = listOf("Cozy", "Uplifting", "Atmospheric"),
                posterKeyword = "warm"
            )
        )
    }

    /**
     * Shelf listings filtered by custom thematic genres.
     */
    fun getDiscoverGenreMovies(genre: String): List<Movie> {
        val allGenreMovies = listOf(
            Movie(
                title = "Blade Runner 2049",
                year = "2017",
                director = "Denis Villeneuve",
                description = "A new blade runner, LAPD Officer K, unearths a long-buried secret that has the potential to plunge what's left of society into chaos.",
                genres = listOf("Sci-Fi", "Cyberpunk", "Mystery"),
                rating = 8.4,
                duration = "2h 44m",
                matchPercentage = 96,
                platforms = listOf("Max", "Hulu"),
                reason = "The absolute golden standard of neon atmospheric dystopia, boasting gorgeous Roger Deakins visuals.",
                moodTags = listOf("Atmospheric", "Visually Stunning", "Mind-Bending"),
                posterKeyword = "cyberpunk"
            ),
            Movie(
                title = "Interstellar",
                year = "2014",
                director = "Christopher Nolan",
                description = "When Earth becomes uninhabitable, a team of explorers travels through a wormhole in space in an attempt to ensure humanity's survival.",
                genres = listOf("Sci-Fi", "Adventure", "Epic"),
                rating = 8.7,
                duration = "2h 49m",
                matchPercentage = 98,
                platforms = listOf("Prime Video", "Paramount+"),
                reason = "An emotional sci-fi powerhouse exploring black holes, time dilation, and the infinite stretch of human connection.",
                moodTags = listOf("Epic", "Thought-Provoking", "Mind-Bending"),
                posterKeyword = "space"
            ),
            Movie(
                title = "Past Lives",
                year = "2023",
                director = "Celine Song",
                description = "Nora and Hae Sung, two deeply connected childhood friends, are wrested apart after Nora's family emigrates from South Korea.",
                genres = listOf("Drama", "Indie", "Romance"),
                rating = 8.0,
                duration = "1h 45m",
                matchPercentage = 94,
                platforms = listOf("Hulu", "Paramount+"),
                reason = "A tender, heart-aching, and quietly profound exploration of love, fate, and path deviations.",
                moodTags = listOf("Cozy", "Romantic", "Atmospheric"),
                posterKeyword = "warm"
            ),
            Movie(
                title = "Amélie",
                year = "2001",
                director = "Jean-Pierre Jeunet",
                description = "Amélie is an innocent and naive girl in Paris with her own sense of justice. She decides to help those around her and, along the way, discovers love.",
                genres = listOf("Comedy", "Romance", "Indie"),
                rating = 8.3,
                duration = "2h 2m",
                matchPercentage = 93,
                platforms = listOf("Prime Video"),
                reason = "A whimsical, amber-hued, and vibrant fairy-tale style comedy that will warm your heart completely.",
                moodTags = listOf("Uplifting", "Cozy", "Visually Stunning"),
                posterKeyword = "comedy"
            ),
            Movie(
                title = "Spirited Away",
                year = "2001",
                director = "Hayao Miyazaki",
                description = "During her family's move to the suburbs, a sullen 10-year-old girl wanders into a world ruled by gods, witches, and spirits.",
                genres = listOf("Anime", "Animation", "Fantasy"),
                rating = 8.6,
                duration = "2h 5m",
                matchPercentage = 97,
                platforms = listOf("Max"),
                reason = "Miyazaki's crown jewel fantasy, overflowing with hand-drawn magical details and comforting atmospheric visual scores.",
                moodTags = listOf("Visually Stunning", "Cozy", "Uplifting"),
                posterKeyword = "anime"
            ),
            Movie(
                title = "Your Name",
                year = "2016",
                director = "Makoto Shinkai",
                description = "Two strangers find themselves linked in a bizarre way. When a connection forms, will distance be the only thing to keep them apart?",
                genres = listOf("Anime", "Romance", "Drama"),
                rating = 8.4,
                duration = "1h 46m",
                matchPercentage = 95,
                platforms = listOf("Prime Video"),
                reason = "Stunning comet-lit skies and heart-swelling romance fused with mind-bending cosmic connection rules.",
                moodTags = listOf("Visually Stunning", "Romantic", "Mind-Bending"),
                posterKeyword = "anime"
            ),
            Movie(
                title = "The Lighthouse",
                year = "2019",
                director = "Robert Eggers",
                description = "Two lighthouse keepers attempt to maintain their sanity while living on a remote and mysterious New England island in the 1890s.",
                genres = listOf("Horror", "Drama", "Gothic"),
                rating = 7.5,
                duration = "1h 49m",
                matchPercentage = 91,
                platforms = listOf("Hulu"),
                reason = "Shot in high-contrast square black-and-white, this is a chaotic, salty, and mythic descent into madness.",
                moodTags = listOf("Gritty", "Atmospheric", "Thought-Provoking"),
                posterKeyword = "horror"
            ),
            Movie(
                title = "Midsommar",
                year = "2019",
                director = "Ari Aster",
                description = "A couple travels to Scandinavia to visit a rural hometown's fabled midsummer festival. What begins as an idyllic retreat quickly devolves into a sinister competition.",
                genres = listOf("Horror", "Mystery", "Drama"),
                rating = 7.1,
                duration = "2h 28m",
                matchPercentage = 90,
                platforms = listOf("Max", "Hulu"),
                reason = "A unique daytime folk horror saturated in bright, over-exposed Swedish summer light and floral aesthetics.",
                moodTags = listOf("Atmospheric", "Visually Stunning", "Mind-Bending"),
                posterKeyword = "horror"
            )
        )

        return when (genre.lowercase()) {
            "sci-fi" -> allGenreMovies.filter { "Sci-Fi" in it.genres || "Cyberpunk" in it.genres }
            "cozy & indie" -> allGenreMovies.filter { "Indie" in it.genres || "Romance" in it.genres }
            "anime" -> allGenreMovies.filter { "Anime" in it.genres }
            "horror" -> allGenreMovies.filter { "Horror" in it.genres }
            else -> allGenreMovies.take(4)
        }
    }
}


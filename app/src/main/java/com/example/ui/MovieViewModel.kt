package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MovieDatabase
import com.example.data.local.MovieEntity
import com.example.data.local.MovieRatingEntity
import com.example.data.model.Movie
import com.example.data.model.SearchFilters
import com.example.data.repository.MovieRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

sealed interface MovieUiState {
    object Idle : MovieUiState
    object Loading : MovieUiState
    data class Success(val movies: List<Movie>) : MovieUiState
    data class Error(val message: String) : MovieUiState
}

class MovieViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MovieDatabase.getDatabase(application)
    private val repository = MovieRepository(database.movieDao())

    private val sharedPrefs = application.getSharedPreferences("cinematch_prefs", Context.MODE_PRIVATE)

    // User Configured Gemini API Key & Demo Mode
    private val _apiKey = MutableStateFlow(sharedPrefs.getString("gemini_api_key", "") ?: "")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _isDemoMode = MutableStateFlow(sharedPrefs.getBoolean("is_demo_mode", true))
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    fun saveApiKey(key: String) {
        sharedPrefs.edit().putString("gemini_api_key", key).apply()
        _apiKey.value = key
    }

    fun setDemoMode(enabled: Boolean) {
        sharedPrefs.edit().putBoolean("is_demo_mode", enabled).apply()
        _isDemoMode.value = enabled
    }

    // UI Input Binding State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Advanced Search Filters state
    private val _searchFilters = MutableStateFlow(SearchFilters())
    val searchFilters: StateFlow<SearchFilters> = _searchFilters.asStateFlow()

    // Service Call UI State
    private val _uiState = MutableStateFlow<MovieUiState>(MovieUiState.Idle)
    val uiState: StateFlow<MovieUiState> = _uiState.asStateFlow()

    // Watchlist persistence state Flow
    val watchlistState: StateFlow<List<MovieEntity>> = repository.watchlist
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Movie ratings state Flow (Reactive)
    val ratingsState: StateFlow<List<MovieRatingEntity>> = repository.allRatings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Detailing dialog/sheet target state
    private val _selectedMovie = MutableStateFlow<Movie?>(null)
    val selectedMovie: StateFlow<Movie?> = _selectedMovie.asStateFlow()

    // History of queries executed in this session for quick backtracking
    private val _searchHistory = MutableStateFlow<List<String>>(
        listOf(
            "Retro Synthwave Cyberpunk Thrillers",
            "Cozy rain-soaked indie dramas",
            "Action-packed animated movies on Netflix"
        )
    )
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    // UI Tab Navigation State (0 = Match, 1 = Discover, 2 = Favourites)
    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    // Favourites Screen sub-tab state (0 = Watchlist, 1 = Journal Reviews)
    private val _selectedFavSubTab = MutableStateFlow(0)
    val selectedFavSubTab: StateFlow<Int> = _selectedFavSubTab.asStateFlow()

    // Active Card Index for the Swipeable Match Card Stack Deck
    private val _activeCardIndex = MutableStateFlow(0)
    val activeCardIndex: StateFlow<Int> = _activeCardIndex.asStateFlow()

    // Immersive pre-populated collections for the Discover Page
    val trendingMovies: List<Movie> = repository.getTrendingMovies()
    val newReleases: List<Movie> = repository.getNewReleases()

    fun getGenreMovies(genre: String): List<Movie> {
        return repository.getDiscoverGenreMovies(genre)
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun selectFavSubTab(index: Int) {
        _selectedFavSubTab.value = index
    }

    /**
     * Swiping Likes a movie: saves it to the watchlist database and advances the card index.
     */
    fun likeMovie(movie: Movie) {
        viewModelScope.launch {
            repository.saveToWatchlist(movie)
            _activeCardIndex.value += 1
        }
    }

    /**
     * Swiping Skips a movie: advances the card index.
     */
    fun skipMovie() {
        _activeCardIndex.value += 1
    }

    fun resetDeck() {
        _activeCardIndex.value = 0
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSearchFilters(filters: SearchFilters) {
        _searchFilters.value = filters
    }

    fun resetSearchFilters() {
        _searchFilters.value = SearchFilters()
    }

    /**
     * Executes the Gemini recommendations call with the query, search filters and database of user ratings.
     */
    fun recommendMovies() {
        val query = _searchQuery.value.trim()
        val filters = _searchFilters.value
        val ratings = ratingsState.value

        // Allow executing recommendMovies even if query is empty *if* filters are specified
        val hasActiveFilters = filters.minYear.isNotEmpty() || 
                filters.maxYear.isNotEmpty() || 
                filters.actorOrDirector.isNotEmpty() || 
                filters.selectedMpaaRatings.isNotEmpty() || 
                filters.selectedMoods.isNotEmpty()

        if (query.isEmpty() && !hasActiveFilters) return

        val finalQuery = if (query.isEmpty()) "custom curated movies matching my interests" else query

        viewModelScope.launch {
            _uiState.value = MovieUiState.Loading
            try {
                val results = if (_isDemoMode.value) {
                    // Simulate a network/AI delay for realistic demo experience
                    delay(1500)
                    repository.generateMockRecommendations(finalQuery, filters)
                } else {
                    val keyToUse = _apiKey.value.trim().ifEmpty { com.example.BuildConfig.GEMINI_API_KEY }
                    repository.recommendMovies(finalQuery, filters, ratings, keyToUse)
                }
                
                _activeCardIndex.value = 0 // Reset card swiper stack index to top
                _uiState.value = MovieUiState.Success(results)

                // Add prompt / filtered tag combo to search history if appropriate
                val historyEntry = if (query.isNotEmpty()) query else {
                    val moodPrefix = if (filters.selectedMoods.isNotEmpty()) filters.selectedMoods.first() + " " else ""
                    "${moodPrefix}Filtered Search"
                }

                val history = _searchHistory.value.toMutableList()
                if (historyEntry !in history) {
                    history.add(0, historyEntry)
                    _searchHistory.value = history.take(8) // Limit cache
                }
            } catch (e: Exception) {
                _uiState.value = MovieUiState.Error(e.localizedMessage ?: "An unexpected error occurred.")
            }
        }
    }

    /**
     * Instantly runs a recommendation query from user preset choices
     */
    fun selectPresetQuery(query: String) {
        _searchQuery.value = query
        recommendMovies()
    }

    /**
     * Detailed modal state modifications
     */
    fun selectMovie(movie: Movie?) {
        _selectedMovie.value = movie
    }

    /**
     * Watchlist management actions
     */
    fun toggleWatchlist(movie: Movie, isSaved: Boolean) {
        viewModelScope.launch {
            if (isSaved) {
                repository.removeFromWatchlist(movie.title)
            } else {
                repository.saveToWatchlist(movie)
            }
        }
    }

    fun deleteWatchlistItem(title: String) {
        viewModelScope.launch {
            repository.removeFromWatchlist(title)
        }
    }

    /**
     * User Rating & Review management actions
     */
    fun saveRatingAndReview(title: String, rating: Int, review: String) {
        viewModelScope.launch {
            repository.saveRating(title, rating, review)
        }
    }

    fun removeRatingAndReview(title: String) {
        viewModelScope.launch {
            repository.deleteRatingByTitle(title)
        }
    }
}

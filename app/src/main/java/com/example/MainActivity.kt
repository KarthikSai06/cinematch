package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.Tab
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.MovieEntity
import com.example.data.local.MovieRatingEntity
import com.example.data.local.toDomain
import com.example.data.model.Movie
import com.example.data.model.getPosterUrlForMovie
import com.example.ui.MovieUiState
import com.example.ui.MovieViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CineMuseTheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("cine_match_scaffold"),
                    containerColor = CinemaBlack
                ) { innerPadding ->
                    CineMatchApp(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding())
                    )
                }
            }
        }
    }
}

/**
 * Custom Vintage Cinema Ticket outline with classic left-and-right clip semicircles.
 */
class TicketShape(private val cornerRadius: Float, private val scallopRadius: Float) : Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply {
            reset()
            val w = size.width
            val h = size.height
            
            // Top left corner curve
            moveTo(0f, cornerRadius)
            quadraticTo(0f, 0f, cornerRadius, 0f)
            
            // Top edge line
            lineTo(w - cornerRadius, 0f)
            
            // Top right corner curve
            quadraticTo(w, 0f, w, cornerRadius)
            
            // Right edge down to ticket bite scallop
            val middleY = h * 0.7f // Place scallop around 70% of ticket length
            lineTo(w, middleY - scallopRadius)
            
            // Semicircle bite arch inward
            arcTo(
                rect = Rect(w - scallopRadius, middleY - scallopRadius, w + scallopRadius, middleY + scallopRadius),
                startAngleDegrees = -90f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false
            )
            
            // Back to right edge
            lineTo(w, h - cornerRadius)
            
            // Bottom right corner curve
            quadraticTo(w, h, w - cornerRadius, h)
            
            // Bottom edge line
            lineTo(cornerRadius, h)
            
            // Bottom left corner curve
            quadraticTo(0f, h, 0f, h - cornerRadius)
            
            // Left edge up to ticket bite scallop
            lineTo(0f, middleY + scallopRadius)
            
            // Semicircle bite arch inward
            arcTo(
                rect = Rect(-scallopRadius, middleY - scallopRadius, scallopRadius, middleY + scallopRadius),
                startAngleDegrees = 90f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false
            )
            
            // Back to left edge
            lineTo(0f, cornerRadius)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
fun CineMatchApp(
    modifier: Modifier = Modifier,
    viewModel: MovieViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val watchlist by viewModel.watchlistState.collectAsState()
    val ratings by viewModel.ratingsState.collectAsState()
    val selectedMovie by viewModel.selectedMovie.collectAsState()
    val history by viewModel.searchHistory.collectAsState()
    
    // Tab states
    val selectedTab by viewModel.selectedTab.collectAsState()
    val selectedFavSubTab by viewModel.selectedFavSubTab.collectAsState()
    val activeCardIndex by viewModel.activeCardIndex.collectAsState()
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val userApiKey by viewModel.apiKey.collectAsState()

    var showSearchPanel by remember { mutableStateOf(false) }
    var showFiltersInPanel by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Pulsing Projector Ambient Halo Background
    val infiniteTransition = rememberInfiniteTransition(label = "ProjectorPulse")
    val projectorScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ProjectorScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = CinemaBlack)
                
                // Cyan Projector Lens Bleed (top-left)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CinemaTeal.copy(alpha = 0.14f * projectorScale),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.15f, -80f),
                        radius = size.width * 0.75f
                    )
                )

                // Warm Marquee Gold glow (bottom-right)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CinemaGold.copy(alpha = 0.08f * projectorScale),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height + 120f),
                        radius = size.width * 0.65f
                    )
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // --- CINE-MATCH HIGH-END HEADER ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Custom C+ movie logo
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(CinemaTeal, Color(0xFF8B5CF6))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "C",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = CinemaBlack
                                )
                            )
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaBlack
                                ),
                                modifier = Modifier.offset(y = (-2).dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "CineMatch",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            fontSize = 21.sp
                        ),
                        color = CinemaWhite
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Search toggle button
                    IconButton(
                        onClick = { showSearchPanel = !showSearchPanel },
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (showSearchPanel) CinemaTeal.copy(0.15f) else Color.Transparent,
                                RoundedCornerShape(20.dp)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Recommender",
                            tint = if (showSearchPanel) CinemaTeal else CinemaWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Settings Configuration Button
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (showSettingsDialog) CinemaTeal.copy(0.15f) else Color.Transparent,
                                RoundedCornerShape(20.dp)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = if (showSettingsDialog) CinemaTeal else CinemaWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // User avatar
                    AsyncImage(
                        model = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?q=80&w=120&auto=format&fit=crop",
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.2.dp, CinemaWhite.copy(0.12f), RoundedCornerShape(18.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
            }

            // --- SLIDE-DOWN SEARCH & FILTER PANEL ---
            AnimatedVisibility(
                visible = showSearchPanel,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("search_sliding_panel"),
                    colors = CardDefaults.cardColors(containerColor = CinemaSlate),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, CinemaWhite.copy(0.08f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "AI",
                                tint = CinemaTeal,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GENERATE MATCH RECOMMENDATIONS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    fontSize = 9.sp
                                ),
                                color = CinemaTeal
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextField(
                                value = searchQuery,
                                onValueChange = { viewModel.updateSearchQuery(it) },
                                placeholder = {
                                    Text(
                                        "\"Cyberpunk retro neon sci-fi\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = CinemaWhite.copy(0.45f))
                                    )
                                },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = CinemaWhite,
                                    unfocusedTextColor = CinemaWhite,
                                    cursorColor = CinemaTeal
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(onClick = { showFiltersInPanel = !showFiltersInPanel }) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Filters",
                                    tint = if (showFiltersInPanel) CinemaTeal else CinemaWhite.copy(0.6f)
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.recommendMovies()
                                    showSearchPanel = false // Collapse panel on request submit
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("MATCH", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        }

                        // Advanced Filter Sub-Card inside Panel
                        AnimatedVisibility(visible = showFiltersInPanel) {
                            val filters by viewModel.searchFilters.collectAsState()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(color = CinemaWhite.copy(0.08f))
                                
                                // Year shelf
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = filters.minYear,
                                        onValueChange = { viewModel.updateSearchFilters(filters.copy(minYear = it)) },
                                        label = { Text("From Year", style = MaterialTheme.typography.bodySmall) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = filters.maxYear,
                                        onValueChange = { viewModel.updateSearchFilters(filters.copy(maxYear = it)) },
                                        label = { Text("To Year", style = MaterialTheme.typography.bodySmall) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Cast and Crew
                                OutlinedTextField(
                                    value = filters.actorOrDirector,
                                    onValueChange = { viewModel.updateSearchFilters(filters.copy(actorOrDirector = it)) },
                                    label = { Text("Director/Actor", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Mood Chips
                                Column {
                                    Text("Atmospheric Vibe", style = MaterialTheme.typography.labelSmall, color = CinemaWhite.copy(0.5f))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val moods = listOf("uplifting", "thrilling", "thought-provoking", "atmospheric", "mind-bending", "scary", "romantic")
                                        moods.forEach { mood ->
                                            val isSelected = filters.selectedMoods.contains(mood)
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isSelected) CinemaTeal else CinemaSlateLight)
                                                    .clickable {
                                                        val nextSet = if (isSelected) filters.selectedMoods - mood else filters.selectedMoods + mood
                                                        viewModel.updateSearchFilters(filters.copy(selectedMoods = nextSet))
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(mood, style = MaterialTheme.typography.labelSmall, color = if (isSelected) CinemaBlack else CinemaWhite.copy(0.7f))
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { viewModel.resetSearchFilters() }) {
                                        Text("RESET", color = CinemaWhite.copy(0.6f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- MAIN VIEWPORT BOARD ---
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedTab) {
                    0 -> MatchTabScreen(
                        uiState = uiState,
                        activeCardIndex = activeCardIndex,
                        history = history,
                        watchlist = watchlist,
                        onHistoryClick = { viewModel.selectPresetQuery(it) },
                        onMovieSelect = { viewModel.selectMovie(it) },
                        onLike = { viewModel.likeMovie(it) },
                        onSkip = { viewModel.skipMovie() },
                        onResetQuery = { showSearchPanel = true },
                        viewModel = viewModel,
                        onConfigureSettings = { showSettingsDialog = true }
                    )
                    1 -> DiscoverScreen(
                        trending = viewModel.trendingMovies,
                        newReleases = viewModel.newReleases,
                        onMovieSelect = { viewModel.selectMovie(it) },
                        viewModel = viewModel
                    )
                    2 -> FavouritesScreen(
                        watchlist = watchlist,
                        ratings = ratings,
                        selectedSubTab = selectedFavSubTab,
                        onSubTabSelect = { viewModel.selectFavSubTab(it) },
                        onMovieSelect = { viewModel.selectMovie(it) },
                        onRemoveWatchlist = { viewModel.deleteWatchlistItem(it) },
                        onRemoveRating = { viewModel.removeRatingAndReview(it) }
                    )
                }

                // Curtains transition overlay loader
                TheaterCurtainsLoadingOverlay(isLoading = uiState is MovieUiState.Loading)
            }

            // --- GLASSMORPHIC BOTTOM NAVIGATION BAR ---
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .shadow(16.dp, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = CinemaSlate.copy(0.85f)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, CinemaWhite.copy(0.08f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple(0, "Match", Icons.Default.Favorite),
                        Triple(1, "Discover", Icons.Default.PlayArrow),
                        Triple(2, "Favourites", Icons.Default.FavoriteBorder)
                    )
                    
                    tabs.forEach { (index, title, icon) ->
                        val isSelected = selectedTab == index
                        
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.selectTab(index) }
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) CinemaTeal.copy(0.18f) else Color.Transparent)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = title,
                                    tint = if (isSelected) CinemaTeal else CinemaWhite.copy(alpha = 0.5f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 10.sp
                                ),
                                color = if (isSelected) CinemaTeal else CinemaWhite.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }

        // --- FULL DETAILS CINEMA TICKET OVERLAY ---
        DetailedTicketModal(
            selectedMovie = selectedMovie,
            watchlist = watchlist,
            ratings = ratings,
            onClose = { viewModel.selectMovie(null) },
            onToggleWatchlist = { m, saved -> viewModel.toggleWatchlist(m, saved) },
            onSaveRatingReview = { title, rating, review -> viewModel.saveRatingAndReview(title, rating, review) },
            onRemoveRatingReview = { title -> viewModel.removeRatingAndReview(title) }
        )

        // --- DYNAMIC SETTINGS CONFIGURATION OVERLAY ---
        if (showSettingsDialog) {
            SettingsDialog(
                currentApiKey = userApiKey,
                currentDemoMode = isDemoMode,
                onDismiss = { showSettingsDialog = false },
                onSave = { key, demo ->
                    viewModel.saveApiKey(key)
                    viewModel.setDemoMode(demo)
                    showSettingsDialog = false
                }
            )
        }
    }
}

/**
 * Renders sprocket film perforations on card boundaries representing vintage cellulose reels.
 */
@Composable
fun CelluloidFilmSidePerforations(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val totalHeight = size.height
        val sprocketHeight = 8.dp.toPx()
        val sprocketWidth = 5.dp.toPx()
        val spacing = 10.dp.toPx()
        var currentY = spacing

        while (currentY + sprocketHeight < totalHeight) {
            // Left margins
            drawRoundRect(
                color = CinemaBlack,
                topLeft = Offset(4.dp.toPx(), currentY),
                size = androidx.compose.ui.geometry.Size(sprocketWidth, sprocketHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            // Right margins
            drawRoundRect(
                color = CinemaBlack,
                topLeft = Offset(size.width - 4.dp.toPx() - sprocketWidth, currentY),
                size = androidx.compose.ui.geometry.Size(sprocketWidth, sprocketHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            currentY += sprocketHeight + spacing
        }
    }
}

/**
 * Match tab housing Tinder swiper deck, search prompts suggestions, or idle signboard.
 */
@Composable
fun MatchTabScreen(
    uiState: MovieUiState,
    activeCardIndex: Int,
    history: List<String>,
    watchlist: List<MovieEntity>,
    onHistoryClick: (String) -> Unit,
    onMovieSelect: (Movie) -> Unit,
    onLike: (Movie) -> Unit,
    onSkip: () -> Unit,
    onResetQuery: () -> Unit,
    viewModel: MovieViewModel,
    onConfigureSettings: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        
        // Horizontal Suggestion Presets
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val presets = listOf(
                "🍿 Animated Action",
                "🌌 Cyberpunk Retro",
                "🍵 Cozy Indie",
                "🕯️ Victorian Horrors",
                "🧠 Mind Sci-Fi"
            )
            items(presets) { item ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaSlateLight)
                        .clickable { viewModel.selectPresetQuery(item.substring(2)) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = item,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CinemaWhite
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (uiState) {
                is MovieUiState.Idle -> {
                    IdleStatePlaceholder(history = history, onHistoryClick = onHistoryClick)
                }
                is MovieUiState.Success -> {
                    val movies = uiState.movies
                    if (activeCardIndex < movies.size) {
                        MovieCardDeck(
                            movies = movies,
                            activeIndex = activeCardIndex,
                            watchlist = watchlist,
                            onMovieSelect = onMovieSelect,
                            onLike = onLike,
                            onSkip = onSkip
                        )
                    } else {
                        // End of Reel deck completion state
                        DeckCompletedState(
                            onRestart = { viewModel.recommendMovies() },
                            onNewQuery = onResetQuery
                        )
                    }
                }
                is MovieUiState.Error -> {
                    ErrorSignboard(
                        message = uiState.message,
                        onRetry = { viewModel.recommendMovies() },
                        onConfigureSettings = onConfigureSettings
                    )
                }
                else -> {}
            }
        }
    }
}

/**
 * Tinder-style layered card stack swiper deck with Like & Skip displacements.
 */
/**
 * Helper to dynamically resolve actor cast text for mocked movies to match mockup layout.
 */
fun getCastForMovie(movie: Movie): String {
    val title = movie.title.lowercase()
    return when {
        "dune" in title -> "ZENDAYA / CHALAMET"
        "oppenheimer" in title -> "MURPHY / BLUNT"
        "spider-man" in title || "spider-verse" in title -> "MOORE / STEINFELD"
        "everything everywhere" in title -> "YEOH / QUAN"
        "challengers" in title -> "ZENDAYA / FAIST"
        "civil war" in title -> "DUNST / SPAENY"
        "furiosa" in title -> "TAYLOR-JOY / HEMSWORTH"
        "perfect days" in title -> "YAKUSHO / ARANO"
        "blade runner" in title -> "GOSLING / FORD"
        "interstellar" in title -> "MCCONAUGHEY / HATHAWAY"
        "past lives" in title -> "LEE / YOO"
        "amélie" in title -> "TAUTOU / KASSOWITZ"
        "spirited away" in title -> "HIROGI / IRINO"
        "your name" in title -> "KAMIKI / SHISHIHARA"
        "the lighthouse" in title -> "PATTINSON / DAFOE"
        "midsommar" in title -> "PUGH / REYNOR"
        else -> movie.director.uppercase()
    }
}

/**
 * Tinder-style layered card stack swiper deck with Like & Skip displacements.
 */
@Composable
fun MovieCardDeck(
    movies: List<Movie>,
    activeIndex: Int,
    watchlist: List<MovieEntity>,
    onMovieSelect: (Movie) -> Unit,
    onLike: (Movie) -> Unit,
    onSkip: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        // 1. Draw Background Card (activeIndex + 1) for visual stacked depth
        if (activeIndex + 1 < movies.size) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.94f)
                    .offset(y = 14.dp)
                    .alpha(0.6f)
                    .graphicsLayer { scaleX = 0.96f; scaleY = 0.96f },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CinemaSlate),
                border = BorderStroke(1.dp, CinemaWhite.copy(0.06f))
            ) {}
        }

        // 2. Draw Top Active Card with spring displacement transitions
        val movie = movies[activeIndex]
        val isSaved = watchlist.any { it.title == movie.title }
        
        var swipeDirection by remember(activeIndex) { mutableStateOf(0) } // -1 = Left/Skip, 1 = Right/Like, 0 = Normal
        
        val swipeOffset by animateFloatAsState(
            targetValue = when (swipeDirection) {
                -1 -> -1200f
                1 -> 1200f
                else -> 0f
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            finishedListener = {
                if (swipeDirection != 0) {
                    if (swipeDirection == 1) onLike(movie) else onSkip()
                    swipeDirection = 0
                }
            },
            label = "CardSwipeTransition"
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .offset(x = (swipeOffset / 3).dp)
                .graphicsLayer {
                    rotationZ = swipeOffset * 0.02f
                }
                .clickable { onMovieSelect(movie) }
                .shadow(12.dp, RoundedCornerShape(24.dp))
                .border(2.dp, CinemaWhite.copy(0.12f), RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaSlate)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Top nested Box (approx 68% height)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.68f)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, CinemaWhite.copy(0.08f), RoundedCornerShape(20.dp))
                ) {
                    // Movie Poster image
                    AsyncImage(
                        model = getPosterUrlForMovie(movie),
                        contentDescription = movie.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )

                    // Cast/Actor Text overlay at the top center
                    Text(
                        text = getCastForMovie(movie),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            color = CinemaWhite.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                    )

                    // Center "Watch Trailer" Overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clickable { onMovieSelect(movie) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(CinemaWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play Trailer",
                                tint = CinemaBlack,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Watch Trailer",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = CinemaWhite
                            )
                        )
                    }
                }

                // Info & Action buttons (bottom ~32%)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.32f)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            ),
                            color = CinemaWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        
                        Spacer(modifier = Modifier.height(2.dp))
                        
                        // Row for Gold rating and genres
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${movie.rating}/10",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaGold
                                )
                            )
                            Text(
                                text = " · ${movie.genres.joinToString(", ")}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = CinemaWhite.copy(alpha = 0.6f)
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = movie.description,
                            style = MaterialTheme.typography.bodySmall.copy(
                                lineHeight = 15.sp,
                                color = CinemaWhite.copy(0.7f)
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Swipe Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Like Button (Left)
                        Button(
                            onClick = { swipeDirection = 1 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaTeal,
                                contentColor = CinemaBlack
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Like",
                                tint = CinemaBlack,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Like",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaBlack
                                )
                            )
                        }

                        // Skip Button (Right)
                        Button(
                            onClick = { swipeDirection = -1 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaOrange,
                                contentColor = CinemaBlack
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Skip",
                                tint = CinemaBlack,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Skip",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaBlack
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Deck completion state when all AI recommended movies are swiped.
 */
@Composable
fun DeckCompletedState(
    onRestart: () -> Unit,
    onNewQuery: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .border(1.dp, CinemaGold.copy(0.2f), RoundedCornerShape(20.dp))
                .background(CinemaSlate)
                .padding(28.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Done,
                contentDescription = "Complete",
                tint = CinemaTeal,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "END OF THE REEL",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                ),
                color = CinemaGold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "You've swiped through all matched recommendations. Save more items to your watchlist or request another custom AI match query!",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                color = CinemaWhite.copy(0.6f)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaSlateLight)
                ) {
                    Text("REPLAY DECK")
                }
                Button(
                    onClick = onNewQuery,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaTeal, contentColor = CinemaBlack)
                ) {
                    Text("NEW QUERY", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/**
 * Discover Screen View containing carousel sections and genre maps.
 */
@Composable
fun DiscoverScreen(
    trending: List<Movie>,
    newReleases: List<Movie>,
    onMovieSelect: (Movie) -> Unit,
    viewModel: MovieViewModel
) {
    var selectedGenreChip by remember { mutableStateOf("Sci-Fi") }
    val genreMovies = remember(selectedGenreChip) { viewModel.getGenreMovies(selectedGenreChip) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        // TITLE
        Text(
            text = "EXPLORE CINEMA",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                fontSize = 22.sp
            ),
            color = CinemaWhite,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // SECTION 1: TRENDING NOW (Landscape Carousel)
        Text(
            text = "TRENDING NOW",
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = CinemaTeal,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(trending) { movie ->
                Card(
                    modifier = Modifier
                        .size(width = 240.dp, height = 140.dp)
                        .clickable { onMovieSelect(movie) }
                        .border(1.dp, CinemaWhite.copy(0.08f), RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = getPosterUrlForMovie(movie),
                            contentDescription = movie.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, CinemaBlack.copy(0.85f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = movie.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = CinemaWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${movie.year} • Directing: ${movie.director}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = CinemaWhite.copy(0.6f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // SECTION 2: NEW RELEASES (Portrait scroll stubs)
        Text(
            text = "NEW THEATER SENSATIONS",
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = CinemaGold,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(newReleases) { movie ->
                Card(
                    modifier = Modifier
                        .size(width = 110.dp, height = 160.dp)
                        .clickable { onMovieSelect(movie) }
                        .border(0.8.dp, CinemaWhite.copy(0.08f), RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = getPosterUrlForMovie(movie),
                            contentDescription = movie.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(CinemaBlack.copy(0.7f))
                                .padding(4.dp)
                        ) {
                            Text(
                                text = movie.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CinemaWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // SECTION 3: EXPLORE BY GENRE
        Text(
            text = "EXPLORE GENRE CLUSTERS",
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = CinemaTeal,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        
        // Genre shelf chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val genresList = listOf("Sci-Fi", "Cozy & Indie", "Anime", "Horror")
            genresList.forEach { genre ->
                val isSelected = selectedGenreChip == genre
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) CinemaTeal else CinemaSlateLight)
                        .clickable { selectedGenreChip = genre }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = genre,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) CinemaBlack else CinemaWhite.copy(0.7f)
                    )
                }
            }
        }

        // Sub shelf displaying filtered genre movies
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(genreMovies) { movie ->
                FilmGridItem(movie = movie, onClick = { onMovieSelect(movie) })
            }
        }
    }
}

@Composable
fun FilmGridItem(movie: Movie, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .size(width = 130.dp, height = 180.dp)
            .clickable { onClick() }
            .border(0.8.dp, CinemaWhite.copy(0.08f), RoundedCornerShape(10.dp)),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CinemaSlateLight)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = getPosterUrlForMovie(movie),
                contentDescription = movie.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(CinemaBlack.copy(0.8f))
                    .padding(6.dp)
            ) {
                Column {
                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = CinemaWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "★ ${movie.rating}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = CinemaGold
                    )
                }
            }
        }
    }
}

/**
 * Favourites/My Cinema Screen splitting Saved Watchlist grid and Written star review journals.
 */
@Composable
fun FavouritesScreen(
    watchlist: List<MovieEntity>,
    ratings: List<MovieRatingEntity>,
    selectedSubTab: Int,
    onSubTabSelect: (Int) -> Unit,
    onMovieSelect: (Movie) -> Unit,
    onRemoveWatchlist: (String) -> Unit,
    onRemoveRating: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "MY JOURNAL & SEASONS",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                fontSize = 22.sp
            ),
            color = CinemaWhite,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Split Sub-Tab selector M3 row
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = Color.Transparent,
            contentColor = CinemaTeal,
            divider = { HorizontalDivider(color = CinemaWhite.copy(0.08f)) },
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { onSubTabSelect(0) },
                text = { Text("Watchlist (${watchlist.size})", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { onSubTabSelect(1) },
                text = { Text("My Journal (${ratings.size})", fontWeight = FontWeight.Bold) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (selectedSubTab == 0) {
                // Watchlist Grid Layout
                if (watchlist.isEmpty()) {
                    EmptySubStatePlaceholder("Watchlist is empty", "Tap 'Like' on recommended film cards to save them to your seasons list.")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(watchlist) { entity ->
                            val domain = entity.toDomain()
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clickable { onMovieSelect(domain) }
                                    .border(1.dp, CinemaWhite.copy(0.08f), RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = CinemaSlateLight)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AsyncImage(
                                        model = getPosterUrlForMovie(domain),
                                        contentDescription = entity.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(CinemaBlack.copy(0.8f))
                                            .padding(8.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = entity.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = CinemaWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(text = entity.year, style = MaterialTheme.typography.labelSmall, color = CinemaWhite.copy(0.5f))
                                                IconButton(
                                                    onClick = { onRemoveWatchlist(entity.title) },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Delete",
                                                        tint = CinemaRed,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Journal Reviews Section
                if (ratings.isEmpty()) {
                    EmptySubStatePlaceholder("Journal is empty", "Select a film ticket, write custom notes, and save star scores to populate your private cinephile journal.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(ratings) { rating ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, CinemaWhite.copy(0.06f), RoundedCornerShape(14.dp)),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = CinemaSlate)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rating.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = CinemaWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onRemoveRating(rating.title) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = CinemaWhite.copy(0.4f), modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    // Display stars row
                                    Row(modifier = Modifier.padding(vertical = 4.dp)) {
                                        (1..5).forEach { starIndex ->
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = if (starIndex <= rating.rating) CinemaGold else CinemaWhite.copy(0.15f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    if (rating.review.isNotBlank()) {
                                        Text(
                                            text = "\"${rating.review}\"",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                            color = CinemaWhite.copy(0.8f),
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptySubStatePlaceholder(title: String, desc: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.FavoriteBorder,
            contentDescription = null,
            tint = CinemaWhite.copy(0.2f),
            modifier = Modifier.size(54.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = CinemaWhite.copy(0.7f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = desc,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp),
            color = CinemaWhite.copy(0.4f),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Idle screen built like the outside board of a legendary art-house cinema theater.
 */
@Composable
fun IdleStatePlaceholder(
    history: List<String>,
    onHistoryClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .drawBehind {
                    drawCircle(color = CinemaGold.copy(0.06f), radius = size.width * 0.9f)
                    drawCircle(color = CinemaTeal.copy(0.04f), radius = size.width * 0.6f)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Cinema logo icon",
                tint = CinemaGold.copy(alpha = 0.8f),
                modifier = Modifier.size(48.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Welcome to the CineMatch Hall",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = CinemaWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tap the search lens at the top right, key in your cinematic craving, and let CineMatch generate interactive Tinder-style cards matching your tastes!",
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            ),
            color = CinemaWhite.copy(alpha = 0.55f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // History list
        if (history.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CinemaSlate),
                border = BorderStroke(1.dp, CinemaSlateLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "SESSION SEARCH HISTORY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CinemaTeal
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    history.take(3).forEach { prev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onHistoryClick(prev) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "History",
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = prev,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinemaWhite.copy(0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(color = CinemaSlateLight.copy(0.4f))
                    }
                }
            }
        }
    }
}

/**
 * Neon error plaque representing a damaged movie light strip.
 */
@Composable
fun ErrorSignboard(
    message: String,
    onRetry: () -> Unit,
    onConfigureSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .border(1.5.dp, CinemaRed, RoundedCornerShape(16.dp))
                .background(CinemaSlate)
                .padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Error",
                tint = CinemaRed,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "SIGNALS INTERRUPTED",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                ),
                color = CinemaRed
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = CinemaWhite.copy(0.7f)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onConfigureSettings,
                    border = BorderStroke(1.dp, CinemaWhite.copy(alpha = 0.3f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaWhite)
                ) {
                    Text("SETTINGS")
                }
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Text("RETRY")
                }
            }
        }
    }
}

/**
 * Curtains opening/closing animation loader utilizing custom canvas drawings
 * and spring transitions to deliver an unforgettable theatrical reveal experience.
 */
@Composable
fun TheaterCurtainsLoadingOverlay(isLoading: Boolean) {
    var loadingActive by remember { mutableStateOf(false) }
    
    LaunchedEffect(isLoading) {
        loadingActive = isLoading
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val curtainAnimationSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )

    val leftCurtainOffset by animateDpAsState(
        targetValue = if (loadingActive) 0.dp else -screenWidth / 2,
        animationSpec = curtainAnimationSpec,
        label = "LeftCurtain"
    )

    val rightCurtainOffset by animateDpAsState(
        targetValue = if (loadingActive) 0.dp else screenWidth / 2,
        animationSpec = curtainAnimationSpec,
        label = "RightCurtain"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "ReelSpin")
    val reelRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ReelRotation"
    )

    val pulsingBulb by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "MarqueeBulb"
    )

    val loadingLines = listOf(
        "Dimming auditorium house lights...",
        "Opening the vintage reel vaults...",
        "Booting theater laser project beam...",
        "Sifting artistic celluloid stock...",
        "Curating high-fidelity masterpieces..."
    )
    var activeLineIndex by remember { mutableStateOf(0) }
    
    LaunchedEffect(loadingActive) {
        if (loadingActive) {
            activeLineIndex = 0
            while (loadingActive) {
                delay(1800)
                activeLineIndex = (activeLineIndex + 1) % loadingLines.size
            }
        }
    }

    if (leftCurtainOffset > -screenWidth / 2 || rightCurtainOffset < screenWidth / 2) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
        ) {
            // --- LEFT VELVET CURTAIN ---
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(screenWidth / 2)
                    .offset(x = leftCurtainOffset)
                    .drawBehind {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    CinemaRed.copy(0.85f),
                                    CinemaRed.copy(alpha = 1f),
                                    Color(0xFF6B1010)
                                )
                            )
                        )
                        drawLine(
                            color = CinemaGold.copy(0.4f),
                            start = Offset(size.width - 24.dp.toPx(), 0f),
                            end = Offset(size.width - 24.dp.toPx(), size.height),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
            )

            // --- RIGHT VELVET CURTAIN ---
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(screenWidth / 2)
                    .align(Alignment.TopEnd)
                    .offset(x = rightCurtainOffset)
                    .drawBehind {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF6B1010),
                                    CinemaRed.copy(alpha = 1f),
                                    CinemaRed.copy(0.85f)
                                )
                            )
                        )
                        drawLine(
                            color = CinemaGold.copy(0.4f),
                            start = Offset(24.dp.toPx(), 0f),
                            end = Offset(24.dp.toPx(), size.height),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
            )

            if (loadingActive) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer { rotationZ = reelRotation }
                            .size(64.dp)
                            .drawBehind {
                                drawCircle(
                                    color = CinemaGold,
                                    radius = size.width / 2f,
                                    style = Stroke(width = 3.dp.toPx())
                                )
                                repeat(5) { index ->
                                    val angle = (index * 72) * (Math.PI / 180f)
                                    val hx = (size.width / 2f) + (size.width * 0.28f * Math.cos(angle)).toFloat()
                                    val hy = (size.height / 2f) + (size.width * 0.28f * Math.sin(angle)).toFloat()
                                    drawCircle(color = CinemaBlack, radius = 6.dp.toPx(), center = Offset(hx, hy))
                                }
                            }
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "FILMING NOW",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 4.sp
                        ),
                        color = CinemaGold.copy(alpha = pulsingBulb)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = loadingLines[activeLineIndex],
                        style = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center),
                        color = CinemaWhite.copy(0.8f)
                    )
                }
            }
        }
    }
}

/**
 * Captivating Cinema Ticket design representing an elaborate golden coupon with Scallop cuts.
 */
@Composable
fun DetailedTicketModal(
    selectedMovie: Movie?,
    watchlist: List<MovieEntity>,
    ratings: List<MovieRatingEntity>,
    onClose: () -> Unit,
    onToggleWatchlist: (Movie, Boolean) -> Unit,
    onSaveRatingReview: (String, Int, String) -> Unit,
    onRemoveRatingReview: (String) -> Unit
) {
    AnimatedVisibility(
        visible = selectedMovie != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
    ) {
        if (selectedMovie == null) return@AnimatedVisibility

        val isSaved = watchlist.any { it.title == selectedMovie.title }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinemaBlack.copy(0.85f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.85f)
                    .clip(TicketShape(cornerRadius = 24.dp.value, scallopRadius = 14.dp.value))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { /* Halt dismiss click bubble */ }
                    .testTag("detail_ticket_card"),
                colors = CardDefaults.cardColors(containerColor = CinemaSlateLight),
                border = BorderStroke(2.dp, CinemaGold)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    
                    // Top Cinematic Cover banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.35f)
                    ) {
                        AsyncImage(
                            model = getPosterUrlForMovie(selectedMovie),
                            contentDescription = selectedMovie.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, CinemaSlateLight)
                                    )
                                )
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp)
                                .background(CinemaBlack.copy(0.6f), RoundedCornerShape(18.dp))
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close details", tint = CinemaWhite)
                        }
                    }

                    // Bottom Ticket Stub Section
                    Column(
                        modifier = Modifier
                            .weight(0.65f)
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Title header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedMovie.title,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 22.sp
                                    ),
                                    color = CinemaWhite
                                )
                                Text(
                                    text = "Directed by ${selectedMovie.director} • ${selectedMovie.year}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CinemaTeal
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(CinemaGold.copy(0.12f), RoundedCornerShape(8.dp))
                                    .border(BorderStroke(1.dp, CinemaGold), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "★ ${selectedMovie.rating}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CinemaGold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .background(CinemaSlate, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "MATCH: ${selectedMovie.matchPercentage}%",
                                    color = CinemaTeal,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(CinemaSlate, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = selectedMovie.duration,
                                    color = CinemaWhite.copy(0.7f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Segment divider: ticket tear line dash separator
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .padding(vertical = 4.dp)
                        ) {
                            val pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                            drawLine(
                                color = CinemaGold.copy(0.35f),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, 0f),
                                pathEffect = pathEffect,
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // YOUR RATING & REVIEW CONTROLS
                        Text(
                            text = "RATE & JOURNAL REVIEW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = CinemaGold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        val existingRating = ratings.firstOrNull { it.title == selectedMovie.title }
                        var userRating by remember(selectedMovie.title) { mutableIntStateOf(existingRating?.rating ?: 0) }
                        var userReview by remember(selectedMovie.title) { mutableStateOf(existingRating?.review ?: "") }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .border(1.dp, CinemaWhite.copy(0.08f), RoundedCornerShape(12.dp)),
                            colors = CardDefaults.cardColors(containerColor = CinemaSlate.copy(0.40f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Star Selector Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    (1..5).forEach { starIndex ->
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = "Star $starIndex",
                                            tint = if (starIndex <= userRating) CinemaGold else CinemaWhite.copy(alpha = 0.20f),
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clickable { userRating = starIndex }
                                                .padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(10.dp))
                                
                                // Review Input Text Field
                                OutlinedTextField(
                                    value = userReview,
                                    onValueChange = { userReview = it },
                                    placeholder = {
                                        Text(
                                            "Optionally write a short review",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = CinemaWhite.copy(0.4f))
                                        )
                                    },
                                    maxLines = 3,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = CinemaWhite),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CinemaTeal,
                                        unfocusedBorderColor = CinemaWhite.copy(0.12f),
                                        focusedTextColor = CinemaWhite,
                                        unfocusedTextColor = CinemaWhite
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (userRating > 0) {
                                                onSaveRatingReview(selectedMovie.title, userRating, userReview)
                                            }
                                        },
                                        enabled = userRating > 0,
                                        colors = ButtonDefaults.buttonColors(containerColor = CinemaTeal, contentColor = CinemaBlack),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("SAVE JOURNAL", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    }
                                    
                                    if (existingRating != null) {
                                        Button(
                                            onClick = {
                                                onRemoveRatingReview(selectedMovie.title)
                                                userRating = 0
                                                userReview = ""
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CinemaSlateLight, contentColor = CinemaRed),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // WHY IT MATCHES YOU
                        Text(
                            text = "WHY IT MATCHES YOU:",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = CinemaGold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = selectedMovie.reason,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                            color = CinemaWhite,
                            modifier = Modifier
                                .background(CinemaSlate.copy(0.5f), RoundedCornerShape(8.dp))
                                .border(1.dp, CinemaWhite.copy(0.04f), RoundedCornerShape(8.dp))
                                .padding(12.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Description
                        Text(
                            text = "THE PROJECTION PROFILE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = CinemaWhite.copy(0.5f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = selectedMovie.description,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = CinemaWhite.copy(0.85f)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Aesthetic markers
                        Text(
                            text = "AESTHETIC MARKERS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = CinemaWhite.copy(0.5f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (selectedMovie.genres + selectedMovie.moodTags).distinct().forEach { chip ->
                                Box(
                                    modifier = Modifier
                                        .background(CinemaSlate, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(text = "# $chip", style = MaterialTheme.typography.labelSmall, color = CinemaTeal)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Watchlist toggle button
                        Button(
                            onClick = { onToggleWatchlist(selectedMovie, isSaved) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSaved) CinemaSlate else CinemaGold
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Delete else Icons.Default.Favorite,
                                contentDescription = "Watchlist toggle",
                                tint = if (isSaved) CinemaRed else CinemaBlack
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isSaved) "REMOVE FROM SEASONS" else "ADD TO SEASONS WATCHLIST",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                ),
                                color = if (isSaved) CinemaWhite else CinemaBlack
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    currentApiKey: String,
    currentDemoMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit
) {
    var apiKeyText by remember { mutableStateOf(currentApiKey) }
    var demoModeEnabled by remember { mutableStateOf(currentDemoMode) }
    var keyVisible by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight()
                .border(1.5.dp, CinemaTeal.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = CinemaSlate),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = CinemaTeal,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "CONFIGURATION",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        ),
                        color = CinemaWhite
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Demo Mode Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaSlateLight)
                        .clickable { demoModeEnabled = !demoModeEnabled }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Demo Mode (Offline)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CinemaWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Use mock AI matches without configuring an external Gemini API Key.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinemaWhite.copy(alpha = 0.6f)
                        )
                    }
                    Switch(
                        checked = demoModeEnabled,
                        onCheckedChange = { demoModeEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CinemaBlack,
                            checkedTrackColor = CinemaTeal,
                            uncheckedThumbColor = CinemaWhite.copy(alpha = 0.4f),
                            uncheckedTrackColor = CinemaBlack
                        )
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // API Key Section (visible/editable when Demo Mode is false)
                AnimatedVisibility(visible = !demoModeEnabled) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Gemini API Key",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CinemaWhite,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        
                        OutlinedTextField(
                            value = apiKeyText,
                            onValueChange = { apiKeyText = it },
                            placeholder = { Text("AIzaSy...", color = CinemaWhite.copy(alpha = 0.3f)) },
                            singleLine = true,
                            visualTransformation = if (keyVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { keyVisible = !keyVisible }) {
                                    Text(
                                        text = if (keyVisible) "HIDE" else "SHOW",
                                        color = CinemaTeal,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = CinemaWhite,
                                unfocusedTextColor = CinemaWhite,
                                focusedBorderColor = CinemaTeal,
                                unfocusedBorderColor = CinemaWhite.copy(alpha = 0.15f),
                                focusedContainerColor = CinemaSlateLight,
                                unfocusedContainerColor = CinemaSlateLight
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "You can obtain a free Gemini API Key from Google AI Studio. It is stored securely in local app preferences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinemaGold.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, CinemaWhite.copy(alpha = 0.2f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("CANCEL")
                    }

                    Button(
                        onClick = { onSave(apiKeyText, demoModeEnabled) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaTeal, contentColor = CinemaBlack),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            "SAVE",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}


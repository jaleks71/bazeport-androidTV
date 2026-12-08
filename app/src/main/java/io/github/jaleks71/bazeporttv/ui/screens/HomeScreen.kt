package io.github.jaleks71.bazeporttv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.jaleks71.bazeporttv.data.*
import io.github.jaleks71.bazeporttv.ui.components.*
import io.github.jaleks71.bazeporttv.ui.theme.BazeColors
import io.github.jaleks71.bazeporttv.viewmodel.MainUiState

@Composable
fun HomeScreen(
    state: MainUiState,
    continueWatching: List<ContinueWatchingItem>,
    api: BazeportApi,
    onMovieClick: (Movie) -> Unit,
    onPlayMovie: (Movie) -> Unit,
    onSeriesClick: (Series) -> Unit,
    onSportsClick: (SportsItem) -> Unit,
    onPodcastClick: (PodcastShow, Boolean) -> Unit,
    onResumeContinueWatching: (ContinueWatchingItem) -> Unit,
    onInfoClick: (InfoPortalItem) -> Unit
) {
    val featuredMovie = state.movies.firstOrNull { it.genres.contains("New arrivals") }
        ?: state.movies.firstOrNull()
    val newArrivals = state.movies.filter { it.genres.contains("New arrivals") }.take(20)
    val trendingMovies = state.movies.filter { it.genres.contains("Trending now") }.take(20)
    val rowPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Hero Spotlight Banner
        if (featuredMovie != null) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BazeColors.Surface)
                ) {
                    val backdrop = api.resolveImageUrl(featuredMovie.bestBackdrop, 1280, 720)
                    if (!backdrop.isNullOrBlank()) {
                        AsyncImage(
                            model = backdrop,
                            contentDescription = featuredMovie.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        BazeColors.Background.copy(alpha = 0.96f),
                                        BazeColors.Background.copy(alpha = 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.58f)
                            .padding(horizontal = 32.dp, vertical = 22.dp)
                    ) {
                        Text(
                            text = "FEATURED",
                            color = BazeColors.Accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = featuredMovie.title,
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val meta = listOfNotNull(
                            featuredMovie.year?.toString(),
                            featuredMovie.displayDuration.ifBlank { null },
                            featuredMovie.genres.take(3).joinToString(", ").ifBlank { null }
                        ).joinToString("  •  ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                color = BazeColors.TextSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = featuredMovie.description ?: "",
                            color = BazeColors.TextPrimary.copy(alpha = 0.86f),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvActionButton(
                                text = "Watch Now",
                                icon = Icons.Filled.PlayArrow,
                                onClick = { onPlayMovie(featuredMovie) }
                            )
                            TvActionButton(
                                text = "Details",
                                icon = Icons.Filled.Info,
                                primary = false,
                                onClick = { onMovieClick(featuredMovie) }
                            )
                        }
                    }
                }
            }
        }

        // Continue Watching
        if (continueWatching.isNotEmpty()) {
            item(key = "continue_watching") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "Continue Watching",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(continueWatching, key = { it.mediaId }) { item ->
                            val remaining = if (item.durationMs > item.positionMs) {
                                "${formatMillis(item.durationMs - item.positionMs)} left"
                            } else formatMillis(item.positionMs)
                            WideMediaCard(
                                title = item.title,
                                subtitle = item.subtitle.ifBlank { remaining },
                                imageUrl = item.imageUrl,
                                badge = remaining,
                                progress = item.progressFraction,
                                onClick = { onResumeContinueWatching(item) }
                            )
                        }
                    }
                }
            }
        }

        // New Arrivals
        if (newArrivals.isNotEmpty()) {
            item(key = "new_arrivals") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "New Arrivals",
                        subtitle = "${newArrivals.size} titles",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(newArrivals, key = { it.id }) { movie ->
                            PosterCard(
                                title = movie.title,
                                subtitle = listOfNotNull(movie.year?.toString(), movie.displayDuration.ifBlank { null }).joinToString(" • "),
                                imageUrl = api.resolveImageUrl(movie.bestPoster, 240, 360),
                                onClick = { onMovieClick(movie) }
                            )
                        }
                    }
                }
            }
        }

        // Sports Highlights
        if (state.sportsItems.isNotEmpty()) {
            item(key = "sports_row") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = state.sportsServices.firstOrNull()?.title ?: "Sports Highlights",
                        subtitle = state.sportsGroups.firstOrNull()?.title,
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(state.sportsItems.take(12), key = { it.id }) { item ->
                            WideMediaCard(
                                title = item.title,
                                subtitle = item.groupTitle,
                                imageUrl = api.resolveUrl(item.artworkUrl),
                                badge = item.formattedDuration.ifBlank { null },
                                onClick = { onSportsClick(item) }
                            )
                        }
                    }
                }
            }
        }

        // Trending Movies
        if (trendingMovies.isNotEmpty()) {
            item(key = "trending_movies") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "Trending Movies",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(trendingMovies, key = { it.id }) { movie ->
                            PosterCard(
                                title = movie.title,
                                subtitle = listOfNotNull(movie.year?.toString(), movie.displayDuration.ifBlank { null }).joinToString(" • "),
                                imageUrl = api.resolveImageUrl(movie.bestPoster, 240, 360),
                                onClick = { onMovieClick(movie) }
                            )
                        }
                    }
                }
            }
        }

        // Series
        if (state.series.isNotEmpty()) {
            item(key = "series_row") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "Series",
                        subtitle = "${state.series.size} shows",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(state.series.take(20), key = { it.id }) { series ->
                            val epCount = series.allEpisodes.size
                            PosterCard(
                                title = series.title,
                                subtitle = "${series.seasons.size} season${if (series.seasons.size == 1) "" else "s"} • $epCount ep",
                                imageUrl = api.resolveImageUrl(series.bestPoster, 240, 360),
                                onClick = { onSeriesClick(series) }
                            )
                        }
                    }
                }
            }
        }

        // News Videos
        if (state.newsShows.isNotEmpty()) {
            item(key = "news_row") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "News Channels",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(state.newsShows, key = { it.id }) { show ->
                            WideMediaCard(
                                title = show.title,
                                subtitle = show.first?.title ?: "${show.count} episodes",
                                imageUrl = api.resolveImageUrl(show.imagePath, 400, 225),
                                badge = "${show.count} videos",
                                onClick = { onPodcastClick(show, true) }
                            )
                        }
                    }
                }
            }
        }

        // Podcasts
        if (state.podcasts.isNotEmpty()) {
            item(key = "podcasts_row") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "Podcasts",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(state.podcasts, key = { it.id }) { show ->
                            PosterCard(
                                title = show.title,
                                subtitle = show.author ?: "${show.count} episodes",
                                imageUrl = api.resolveImageUrl(show.imagePath, 300, 300),
                                width = 160.dp,
                                height = 160.dp,
                                onClick = { onPodcastClick(show, false) }
                            )
                        }
                    }
                }
            }
        }

        // Information Portal Highlights
        if (state.infoItems.isNotEmpty()) {
            item(key = "info_row") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = "Information & Updates",
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                    LazyRow(
                        contentPadding = rowPadding,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(state.infoItems.take(8), key = { it.id }) { info ->
                            WideMediaCard(
                                title = info.title,
                                subtitle = stripHtml(info.body),
                                imageUrl = api.resolveImageUrl(info.imageUrl, 500, 280),
                                onClick = { onInfoClick(info) }
                            )
                        }
                    }
                }
            }
        }
    }
}

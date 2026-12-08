package io.github.jaleks71.bazeporttv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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

@Composable
fun MoviesScreen(
    movies: List<Movie>,
    genres: List<String>,
    selectedGenre: String,
    api: BazeportApi,
    onSelectGenre: (String) -> Unit,
    onMovieClick: (Movie) -> Unit
) {
    val effectiveGenres = remember(genres) {
        if (genres.isEmpty()) listOf("All")
        else if (genres.contains("All")) genres else listOf("All") + genres
    }
    val filtered = remember(movies, selectedGenre) {
        if (selectedGenre == "All") movies
        else movies.filter { it.genres.any { g -> g.equals(selectedGenre, ignoreCase = true) } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SectionHeader(title = "Movies", subtitle = "${filtered.size} titles")
        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(effectiveGenres, key = { it }) { genre ->
                TvChip(
                    label = genre,
                    selected = genre == selectedGenre,
                    onClick = { onSelectGenre(genre) }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { movie ->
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

@Composable
fun SeriesScreen(
    seriesList: List<Series>,
    api: BazeportApi,
    onSeriesClick: (Series) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SectionHeader(title = "Series", subtitle = "${seriesList.size} shows")
        Spacer(modifier = Modifier.height(18.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(seriesList, key = { it.id }) { series ->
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

@Composable
fun MovieDetailScreen(
    movie: Movie,
    savedProgress: ContinueWatchingItem?,
    api: BazeportApi,
    onPlay: (startFromBeginning: Boolean) -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BazeColors.Background)
    ) {
        val backdrop = api.resolveImageUrl(movie.bestBackdrop, 1280, 720)
        if (!backdrop.isNullOrBlank()) {
            AsyncImage(
                model = backdrop,
                contentDescription = movie.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            BazeColors.Background,
                            BazeColors.Background.copy(alpha = 0.88f),
                            BazeColors.Background.copy(alpha = 0.35f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            BazeColors.Background.copy(alpha = 0.7f),
                            BazeColors.Background
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(44.dp),
            horizontalArrangement = Arrangement.spacedBy(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val poster = api.resolveImageUrl(movie.bestPoster, 340, 510)
            if (!poster.isNullOrBlank()) {
                AsyncImage(
                    model = poster,
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(230.dp)
                        .height(345.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = movie.title,
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold
                )

                val meta = listOfNotNull(
                    movie.year?.toString(),
                    movie.displayDuration.ifBlank { null },
                    movie.pg?.takeIf { it.isNotBlank() }?.let { "PG $it" },
                    movie.genres.joinToString(", ").ifBlank { null }
                ).joinToString("  •  ")
                if (meta.isNotBlank()) {
                    Text(text = meta, color = BazeColors.Accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }

                if (!movie.description.isNullOrBlank()) {
                    Text(
                        text = movie.description,
                        color = BazeColors.TextPrimary.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!movie.actors.isNullOrBlank()) {
                    Text(
                        text = "Cast: ${movie.actors}",
                        color = BazeColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (movie.audioTracks.isNotEmpty() || movie.subtitleTracks.isNotEmpty()) {
                    val tracksInfo = buildString {
                        if (movie.audioTracks.isNotEmpty()) append("Audio: ${movie.audioTracks.joinToString(", ")}")
                        if (movie.audioTracks.isNotEmpty() && movie.subtitleTracks.isNotEmpty()) append("\n")
                        if (movie.subtitleTracks.isNotEmpty()) append("Subtitles: ${movie.subtitleTracks.joinToString(", ")}")
                    }
                    Text(
                        text = tracksInfo,
                        color = BazeColors.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (savedProgress != null && savedProgress.positionMs > 10_000L) {
                        TvActionButton(
                            text = "Resume (${formatMillis(savedProgress.positionMs)})",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { onPlay(false) }
                        )
                        TvActionButton(
                            text = "Start Over",
                            icon = Icons.Filled.Replay,
                            primary = false,
                            onClick = { onPlay(true) }
                        )
                    } else {
                        TvActionButton(
                            text = "Play Movie",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { onPlay(true) }
                        )
                    }
                    TvActionButton(
                        text = "Back",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        primary = false,
                        onClick = onBack
                    )
                }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(
    series: Series,
    continueWatching: List<ContinueWatchingItem>,
    api: BazeportApi,
    onPlayEpisode: (Episode, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val sortedSeasons = remember(series) { series.seasons.sortedBy { it.seasonNumber } }
    var selectedSeasonNum by remember(series.id) {
        mutableIntStateOf(sortedSeasons.firstOrNull()?.seasonNumber ?: 1)
    }
    val currentSeason = sortedSeasons.firstOrNull { it.seasonNumber == selectedSeasonNum }
        ?: sortedSeasons.firstOrNull()
    val episodes = remember(currentSeason) {
        currentSeason?.episodes?.sortedBy { it.episode } ?: emptyList()
    }
    val progressMap = remember(continueWatching) {
        continueWatching.associateBy { it.mediaId }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BazeColors.Background)
    ) {
        val backdrop = api.resolveImageUrl(series.bestBackdrop, 1280, 720)
        if (!backdrop.isNullOrBlank()) {
            AsyncImage(
                model = backdrop,
                contentDescription = series.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            BazeColors.Background.copy(alpha = 0.55f),
                            BazeColors.Background.copy(alpha = 0.96f),
                            BazeColors.Background
                        ),
                        endY = 480f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 40.dp, vertical = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvActionButton(
                    text = "Back",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    primary = false,
                    onClick = onBack
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = series.title,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!series.description.isNullOrBlank()) {
                        Text(
                            text = series.description,
                            color = BazeColors.TextSecondary,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Season selector tabs
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(sortedSeasons, key = { it.seasonNumber }) { season ->
                    TvChip(
                        label = "Season ${season.seasonNumber} (${season.episodes.size})",
                        selected = season.seasonNumber == selectedSeasonNum,
                        onClick = { selectedSeasonNum = season.seasonNumber }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Episode list
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(episodes, key = { it.id }) { ep ->
                    val saved = progressMap[ep.id]
                    TvFocusableCard(
                        onClick = { onPlayEpisode(ep, false) },
                        scaleOnFocus = 1.02f,
                        modifier = Modifier.fillMaxWidth()
                    ) { _ ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(102.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BazeColors.SurfaceElevated)
                            ) {
                                val thumb = api.resolveImageUrl(ep.thumbnail ?: series.bestBackdrop, 360, 204)
                                if (!thumb.isNullOrBlank()) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (saved != null && saved.progressFraction > 0.01f) {
                                    LinearProgressIndicator(
                                        progress = { saved.progressFraction },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(4.dp),
                                        color = BazeColors.Accent,
                                        trackColor = Color.Black.copy(alpha = 0.6f)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ep.code}  •  ${ep.title}",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = buildList {
                                    if (ep.displayDuration.isNotBlank()) add(ep.displayDuration)
                                    if (saved != null && saved.positionMs > 10_000L) {
                                        add("Resume at ${formatMillis(saved.positionMs)}")
                                    }
                                }.joinToString("  •  ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        color = BazeColors.Accent,
                                        fontSize = 13.sp
                                    )
                                }
                                if (!ep.description.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = ep.description,
                                        color = BazeColors.TextSecondary,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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

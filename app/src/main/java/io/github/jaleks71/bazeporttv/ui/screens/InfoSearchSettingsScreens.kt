package io.github.jaleks71.bazeporttv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
fun InfoPortalScreen(
    items: List<InfoPortalItem>,
    api: BazeportApi,
    onItemClick: (InfoPortalItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SectionHeader(title = "Information", subtitle = "${items.size} items")
        Spacer(modifier = Modifier.height(18.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 270.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items, key = { it.id }) { info ->
                WideMediaCard(
                    title = info.title,
                    subtitle = stripHtml(info.body),
                    imageUrl = api.resolveImageUrl(info.imageUrl, 520, 290),
                    badge = if (info.isFolder) "Folder" else null,
                    onClick = { onItemClick(info) },
                    width = 280.dp,
                    height = 158.dp
                )
            }
        }
    }
}

@Composable
fun InfoDetailScreen(
    item: InfoPortalItem,
    children: List<InfoPortalItem>,
    api: BazeportApi,
    onChildClick: (InfoPortalItem) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BazeColors.Background)
            .padding(horizontal = 44.dp, vertical = 28.dp)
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
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(20.dp))

        if (children.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 260.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(children, key = { it.id }) { child ->
                    WideMediaCard(
                        title = child.title,
                        subtitle = stripHtml(child.body),
                        imageUrl = api.resolveImageUrl(child.imageUrl, 500, 280),
                        onClick = { onChildClick(child) },
                        width = 270.dp,
                        height = 152.dp
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                val img = api.resolveImageUrl(item.imageUrl, 1000, 460)
                if (!img.isNullOrBlank()) {
                    AsyncImage(
                        model = img,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                Text(
                    text = stripHtml(item.body),
                    color = BazeColors.TextPrimary,
                    fontSize = 18.sp,
                    lineHeight = 28.sp
                )
            }
        }
    }
}

@Composable
fun SearchScreen(
    state: MainUiState,
    api: BazeportApi,
    onQueryChange: (String) -> Unit,
    onMovieClick: (Movie) -> Unit,
    onSeriesClick: (Series) -> Unit,
    onSportsClick: (SportsItem) -> Unit,
    onPodcastClick: (PodcastShow, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SectionHeader(title = "Search")
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search movies, series, cast, genres, sports, podcasts...", color = BazeColors.TextMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = BazeColors.Accent) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BazeColors.Accent,
                    unfocusedBorderColor = BazeColors.SurfaceElevated,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = BazeColors.Accent,
                    focusedContainerColor = BazeColors.Surface,
                    unfocusedContainerColor = BazeColors.Surface
                ),
                modifier = Modifier.weight(1f)
            )
            if (state.searchQuery.isNotEmpty()) {
                TvActionButton(
                    text = "Clear",
                    primary = false,
                    onClick = { onQueryChange("") }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (state.searchQuery.isBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Enter a title, actor, genre, or team to search Bazeport.",
                    color = BazeColors.TextSecondary,
                    fontSize = 16.sp
                )
            }
        } else {
            val noResults = state.searchMovies.isEmpty() && state.searchSeries.isEmpty() &&
                state.searchSports.isEmpty() && state.searchPodcasts.isEmpty()
            if (noResults) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No results for \"${state.searchQuery}\"",
                        color = BazeColors.TextSecondary,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    contentPadding = PaddingValues(bottom = 36.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (state.searchMovies.isNotEmpty()) {
                        item(key = "s_movies") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader("Movies", "${state.searchMovies.size} matches")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    items(state.searchMovies, key = { it.id }) { movie ->
                                        PosterCard(
                                            title = movie.title,
                                            subtitle = movie.year?.toString(),
                                            imageUrl = api.resolveImageUrl(movie.bestPoster, 240, 360),
                                            onClick = { onMovieClick(movie) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.searchSeries.isNotEmpty()) {
                        item(key = "s_series") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader("Series", "${state.searchSeries.size} matches")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    items(state.searchSeries, key = { it.id }) { series ->
                                        PosterCard(
                                            title = series.title,
                                            subtitle = "${series.seasons.size} seasons",
                                            imageUrl = api.resolveImageUrl(series.bestPoster, 240, 360),
                                            onClick = { onSeriesClick(series) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.searchSports.isNotEmpty()) {
                        item(key = "s_sports") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader("Sports Highlights", "${state.searchSports.size} matches")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    items(state.searchSports, key = { it.id }) { item ->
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

                    if (state.searchPodcasts.isNotEmpty()) {
                        item(key = "s_pods") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader("Podcasts & News", "${state.searchPodcasts.size} matches")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    items(state.searchPodcasts, key = { it.id }) { show ->
                                        PosterCard(
                                            title = show.title,
                                            subtitle = show.author,
                                            imageUrl = api.resolveImageUrl(show.imagePath, 260, 260),
                                            width = 160.dp,
                                            height = 160.dp,
                                            onClick = { onPodcastClick(show, show.type == "news") }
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
fun SettingsScreen(
    storage: LocalStorage,
    api: BazeportApi,
    continueWatchingCount: Int,
    onClearContinueWatching: () -> Unit,
    onRefreshCatalog: () -> Unit
) {
    val audioOptions = listOf(
        "eng" to "English",
        "nor" to "Norwegian",
        "deu" to "German",
        "spa" to "Spanish",
        "fra" to "French",
        "por" to "Portuguese",
        "ita" to "Italian"
    )
    val subOptions = listOf("off" to "Off") + audioOptions

    var selectedAudio by remember { mutableStateOf(storage.getPreferredAudioLang()) }
    var selectedSub by remember { mutableStateOf(storage.getPreferredSubtitleLang()) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        SectionHeader(title = "Settings")

        // Preferred Audio Language
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Preferred Audio Language", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(audioOptions) { (code, label) ->
                    TvChip(
                        label = label,
                        selected = selectedAudio == code,
                        onClick = {
                            selectedAudio = code
                            storage.setPreferredAudioLang(code)
                            statusNote = "Preferred audio language set to $label"
                        }
                    )
                }
            }
        }

        // Preferred Subtitle Language
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Preferred Subtitles", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(subOptions) { (code, label) ->
                    TvChip(
                        label = label,
                        selected = selectedSub == code,
                        onClick = {
                            selectedSub = code
                            storage.setPreferredSubtitleLang(code)
                            statusNote = "Preferred subtitles set to $label"
                        }
                    )
                }
            }
        }

        // Actions
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvActionButton(
                text = "Refresh Catalog",
                icon = Icons.Filled.Refresh,
                onClick = {
                    onRefreshCatalog()
                    statusNote = "Refreshing Bazeport catalog..."
                }
            )
            TvActionButton(
                text = "Clear Continue Watching ($continueWatchingCount)",
                icon = Icons.Filled.Delete,
                primary = false,
                onClick = {
                    onClearContinueWatching()
                    statusNote = "Continue Watching history cleared"
                }
            )
        }

        if (statusNote != null) {
            Text(text = statusNote ?: "", color = BazeColors.Accent, fontSize = 14.sp)
        }

        // Connection & Device Information
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BazeColors.Surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Connection & Device", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("Server: ${api.baseUrl}", color = BazeColors.TextSecondary, fontSize = 14.sp)
            Text("Device ID: ${storage.getOrCreateDeviceId()}", color = BazeColors.TextSecondary, fontSize = 14.sp)
            Text("Playback Engine: AndroidX Media3 ExoPlayer (Hardware + Widevine DRM)", color = BazeColors.TextMuted, fontSize = 13.sp)
        }
    }
}

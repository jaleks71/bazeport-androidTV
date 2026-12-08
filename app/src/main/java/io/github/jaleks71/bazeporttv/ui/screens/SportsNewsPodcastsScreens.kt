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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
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
fun SportsScreen(
    state: MainUiState,
    api: BazeportApi,
    onSelectService: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onPlayItem: (SportsItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        val activeService = state.sportsServices.firstOrNull { it.id == state.selectedSportsServiceId }
        SectionHeader(
            title = activeService?.title ?: "Sports",
            subtitle = activeService?.description
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (state.sportsServices.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.sportsServices, key = { it.id }) { svc ->
                    TvChip(
                        label = svc.title,
                        selected = svc.id == state.selectedSportsServiceId,
                        onClick = { onSelectService(svc.id) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (state.sportsGroups.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.sportsGroups, key = { it.id }) { grp ->
                    TvChip(
                        label = grp.title,
                        selected = grp.id == state.selectedSportsGroupId,
                        onClick = { onSelectGroup(grp.id) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        if (state.isLoadingSports) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BazeColors.Accent)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 250.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.sportsItems, key = { it.id }) { item ->
                    WideMediaCard(
                        title = item.title,
                        subtitle = item.groupTitle ?: item.serviceTitle,
                        imageUrl = api.resolveUrl(item.artworkUrl),
                        badge = item.formattedDuration.ifBlank { null },
                        onClick = { onPlayItem(item) },
                        width = 270.dp,
                        height = 152.dp
                    )
                }
            }
        }
    }
}

@Composable
fun NewsScreen(
    newsShows: List<PodcastShow>,
    rssFeeds: List<RssFeed>,
    api: BazeportApi,
    onShowClick: (PodcastShow) -> Unit,
    onRssClick: (RssItem, String) -> Unit
) {
    var selectedFeedIdx by remember(rssFeeds) { mutableIntStateOf(0) }
    val activeFeed = rssFeeds.getOrNull(selectedFeedIdx)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (newsShows.isNotEmpty()) {
            item(key = "video_news") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Video News", subtitle = "${newsShows.size} channels")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(newsShows, key = { it.id }) { show ->
                            WideMediaCard(
                                title = show.title,
                                subtitle = show.first?.title ?: "${show.count} episodes",
                                imageUrl = api.resolveImageUrl(show.imagePath, 400, 225),
                                badge = "${show.count} videos",
                                onClick = { onShowClick(show) }
                            )
                        }
                    }
                }
            }
        }

        if (rssFeeds.isNotEmpty()) {
            item(key = "rss_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "News Headlines")
                    if (rssFeeds.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(rssFeeds.size) { idx ->
                                TvChip(
                                    label = rssFeeds[idx].displayTitle,
                                    selected = idx == selectedFeedIdx,
                                    onClick = { selectedFeedIdx = idx }
                                )
                            }
                        }
                    }
                }
            }

            if (activeFeed != null) {
                items(activeFeed.items.take(30)) { article ->
                    TvFocusableCard(
                        onClick = { onRssClick(article, activeFeed.displayTitle) },
                        scaleOnFocus = 1.02f,
                        modifier = Modifier.fillMaxWidth()
                    ) { _ ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = article.title,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val snippet = stripHtml(article.bodyText)
                            if (snippet.isNotBlank()) {
                                Text(
                                    text = snippet,
                                    color = BazeColors.TextSecondary,
                                    fontSize = 14.sp,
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

@Composable
fun PodcastsScreen(
    podcasts: List<PodcastShow>,
    api: BazeportApi,
    onPodcastClick: (PodcastShow) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SectionHeader(title = "Podcasts", subtitle = "${podcasts.size} shows")
        Spacer(modifier = Modifier.height(18.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 185.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(podcasts, key = { it.id }) { show ->
                PosterCard(
                    title = show.title,
                    subtitle = show.author ?: "${show.count} episodes",
                    imageUrl = api.resolveImageUrl(show.imagePath, 340, 340),
                    width = 185.dp,
                    height = 185.dp,
                    onClick = { onPodcastClick(show) }
                )
            }
        }
    }
}

@Composable
fun PodcastDetailScreen(
    show: PodcastShow,
    isNews: Boolean,
    episodes: List<PodcastEpisode>,
    isLoading: Boolean,
    api: BazeportApi,
    onPlayEpisode: (PodcastEpisode) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BazeColors.Background)
            .padding(horizontal = 40.dp, vertical = 28.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvActionButton(
                text = "Back",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                primary = false,
                onClick = onBack
            )
            val art = api.resolveImageUrl(show.imagePath, 200, 200)
            if (!art.isNullOrBlank()) {
                AsyncImage(
                    model = art,
                    contentDescription = show.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show.title,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val desc = stripHtml(show.description?.short ?: show.description?.long)
                if (desc.isNotBlank()) {
                    Text(
                        text = desc,
                        color = BazeColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BazeColors.Accent)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(episodes, key = { it.effectiveId }) { ep ->
                    TvFocusableCard(
                        onClick = { onPlayEpisode(ep) },
                        scaleOnFocus = 1.02f,
                        modifier = Modifier.fillMaxWidth()
                    ) { _ ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ep.title,
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val cleanDesc = stripHtml(ep.description)
                                if (cleanDesc.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = cleanDesc,
                                        color = BazeColors.TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!ep.published.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = ep.published.take(10),
                                        color = BazeColors.Accent,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Text(
                                text = if (isNews || ep.isVideo) "Play Video" else "Play Audio",
                                color = BazeColors.Accent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RssArticleScreen(
    item: RssItem,
    feedTitle: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BazeColors.Background)
            .padding(horizontal = 48.dp, vertical = 32.dp)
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
            Text(text = feedTitle, color = BazeColors.Accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(20.dp))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 38.sp
            )
            Text(
                text = stripHtml(item.bodyText),
                color = BazeColors.TextPrimary.copy(alpha = 0.92f),
                fontSize = 18.sp,
                lineHeight = 28.sp
            )
        }
    }
}

@Composable
fun LiveChannelsScreen(
    title: String,
    channels: List<TvChannel>,
    api: BazeportApi,
    onChannelClick: (TvChannel) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SectionHeader(title = title, subtitle = "${channels.size} channels")
        Spacer(modifier = Modifier.height(18.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 230.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(channels, key = { it.effectiveId }) { ch ->
                WideMediaCard(
                    title = if (ch.number != null) "${ch.number}. ${ch.name}" else ch.name,
                    subtitle = title,
                    imageUrl = api.resolveUrl(ch.imageUrl),
                    onClick = { onChannelClick(ch) },
                    width = 240.dp,
                    height = 135.dp
                )
            }
        }
    }
}

package io.github.jaleks71.bazeporttv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.jaleks71.bazeporttv.ui.components.TvActionButton
import io.github.jaleks71.bazeporttv.ui.player.PlayerScreen
import io.github.jaleks71.bazeporttv.ui.screens.*
import io.github.jaleks71.bazeporttv.ui.theme.BazeColors
import io.github.jaleks71.bazeporttv.ui.theme.BazeportTheme
import io.github.jaleks71.bazeporttv.viewmodel.BazeportViewModel
import io.github.jaleks71.bazeporttv.viewmodel.DetailScreen
import io.github.jaleks71.bazeporttv.viewmodel.NavTab

class MainActivity : ComponentActivity() {
    private val viewModel: BazeportViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            BazeportTheme {
                BazeportRootApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun BazeportRootApp(viewModel: BazeportViewModel) {
    val state by viewModel.uiState.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()

    // Back handling for Detail screens and non-Home tabs
    BackHandler(enabled = state.activePlayback == null && (state.detailScreen != DetailScreen.None || state.activeTab != NavTab.HOME)) {
        if (state.detailScreen != DetailScreen.None) {
            viewModel.closeDetail()
        } else if (state.activeTab != NavTab.HOME) {
            viewModel.selectTab(NavTab.HOME)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BazeColors.Background)
    ) {
        when {
            state.activePlayback != null -> {
                val req = state.activePlayback!!
                PlayerScreen(
                    request = req,
                    api = viewModel.api,
                    storage = viewModel.storage,
                    onSaveProgress = { r, pos, dur -> viewModel.savePlaybackProgress(r, pos, dur) },
                    onSwitchPlayback = { next -> viewModel.switchPlaybackTo(next) },
                    onClose = { viewModel.closePlayback() }
                )
            }

            state.isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "BAZEPORT",
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp
                    )
                    CircularProgressIndicator(color = BazeColors.Accent, strokeWidth = 3.dp)
                    Text(
                        text = "Connecting to ${viewModel.api.baseUrl}...",
                        color = BazeColors.TextSecondary,
                        fontSize = 15.sp
                    )
                }
            }

            state.errorMessage != null -> {
                val retryFocus = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { retryFocus.requestFocus() } }
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 560.dp)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Connection Error",
                        color = BazeColors.Error,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.errorMessage ?: "",
                        color = BazeColors.TextPrimary,
                        fontSize = 15.sp
                    )
                    TvActionButton(
                        text = "Retry Connection",
                        icon = Icons.Filled.Refresh,
                        onClick = { viewModel.loadAll() },
                        modifier = Modifier.focusRequester(retryFocus)
                    )
                }
            }

            state.detailScreen != DetailScreen.None -> {
                when (val detail = state.detailScreen) {
                    is DetailScreen.MovieDetail -> MovieDetailScreen(
                        movie = detail.movie,
                        savedProgress = continueWatching.firstOrNull { it.mediaId == detail.movie.id },
                        api = viewModel.api,
                        onPlay = { fromStart -> viewModel.playMovie(detail.movie, fromStart) },
                        onBack = { viewModel.closeDetail() }
                    )

                    is DetailScreen.SeriesDetail -> SeriesDetailScreen(
                        series = detail.series,
                        continueWatching = continueWatching,
                        api = viewModel.api,
                        onPlayEpisode = { ep, fromStart -> viewModel.playEpisode(detail.series, ep, fromStart) },
                        onBack = { viewModel.closeDetail() }
                    )

                    is DetailScreen.PodcastDetail -> PodcastDetailScreen(
                        show = detail.show,
                        isNews = detail.isNews,
                        episodes = state.podcastEpisodes,
                        isLoading = state.isLoadingEpisodes,
                        api = viewModel.api,
                        onPlayEpisode = { ep -> viewModel.playPodcastEpisode(detail.show, ep, detail.isNews) },
                        onBack = { viewModel.closeDetail() }
                    )

                    is DetailScreen.InfoDetail -> InfoDetailScreen(
                        item = detail.item,
                        children = state.infoFolderChildren,
                        api = viewModel.api,
                        onChildClick = { viewModel.openInfoDetail(it) },
                        onBack = { viewModel.closeDetail() }
                    )

                    is DetailScreen.RssArticle -> RssArticleScreen(
                        item = detail.item,
                        feedTitle = detail.feedTitle,
                        onBack = { viewModel.closeDetail() }
                    )

                    DetailScreen.None -> Unit
                }
            }

            else -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    TvNavigationRail(
                        tabs = state.visibleTabs,
                        activeTab = state.activeTab,
                        onSelectTab = { viewModel.selectTab(it) }
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (state.activeTab) {
                            NavTab.HOME -> HomeScreen(
                                state = state,
                                continueWatching = continueWatching,
                                api = viewModel.api,
                                onMovieClick = { viewModel.openMovieDetail(it) },
                                onPlayMovie = { viewModel.playMovie(it) },
                                onSeriesClick = { viewModel.openSeriesDetail(it) },
                                onSportsClick = { viewModel.playSportsItem(it) },
                                onPodcastClick = { show, isNews -> viewModel.openPodcastDetail(show, isNews) },
                                onResumeContinueWatching = { viewModel.resumeContinueWatching(it) },
                                onInfoClick = { viewModel.openInfoDetail(it) }
                            )

                            NavTab.MOVIES -> MoviesScreen(
                                movies = state.movies,
                                genres = state.genres,
                                selectedGenre = state.selectedGenre,
                                api = viewModel.api,
                                onSelectGenre = { viewModel.selectGenre(it) },
                                onMovieClick = { viewModel.openMovieDetail(it) }
                            )

                            NavTab.SERIES -> SeriesScreen(
                                seriesList = state.series,
                                api = viewModel.api,
                                onSeriesClick = { viewModel.openSeriesDetail(it) }
                            )

                            NavTab.SPORTS -> SportsScreen(
                                state = state,
                                api = viewModel.api,
                                onSelectService = { viewModel.selectSportsService(it) },
                                onSelectGroup = { viewModel.selectSportsGroup(it) },
                                onPlayItem = { viewModel.playSportsItem(it) }
                            )

                            NavTab.NEWS -> NewsScreen(
                                newsShows = state.newsShows,
                                rssFeeds = state.rssFeeds,
                                api = viewModel.api,
                                onShowClick = { viewModel.openPodcastDetail(it, isNews = true) },
                                onRssClick = { article, feed -> viewModel.openRssArticle(article, feed) }
                            )

                            NavTab.PODCASTS -> PodcastsScreen(
                                podcasts = state.podcasts,
                                api = viewModel.api,
                                onPodcastClick = { viewModel.openPodcastDetail(it, isNews = false) }
                            )

                            NavTab.INFO -> InfoPortalScreen(
                                items = state.infoItems,
                                api = viewModel.api,
                                onItemClick = { viewModel.openInfoDetail(it) }
                            )

                            NavTab.LIVE_TV -> LiveChannelsScreen(
                                title = state.settings.customMenuTitles["Live TV"] ?: "Live TV",
                                channels = state.tvChannels,
                                api = viewModel.api,
                                onChannelClick = { viewModel.playTvChannel(it, isRadio = false) }
                            )

                            NavTab.RADIO -> LiveChannelsScreen(
                                title = "Radio",
                                channels = state.radioChannels,
                                api = viewModel.api,
                                onChannelClick = { viewModel.playTvChannel(it, isRadio = true) }
                            )

                            NavTab.SEARCH -> SearchScreen(
                                state = state,
                                api = viewModel.api,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onMovieClick = { viewModel.openMovieDetail(it) },
                                onSeriesClick = { viewModel.openSeriesDetail(it) },
                                onSportsClick = { viewModel.playSportsItem(it) },
                                onPodcastClick = { show, isNews -> viewModel.openPodcastDetail(show, isNews) }
                            )

                            NavTab.SETTINGS -> SettingsScreen(
                                storage = viewModel.storage,
                                api = viewModel.api,
                                continueWatchingCount = continueWatching.size,
                                onClearContinueWatching = { viewModel.storage.clearContinueWatching() },
                                onRefreshCatalog = { viewModel.loadAll() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvNavigationRail(
    tabs: List<NavTab>,
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(196.dp)
            .fillMaxHeight()
            .background(BazeColors.SurfaceRail)
            .padding(vertical = 22.dp, horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "BAZEPORT",
            color = BazeColors.Accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.5.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(tabs, key = { it.name }) { tab ->
                val interactionSource = remember { MutableInteractionSource() }
                val isFocused by interactionSource.collectIsFocusedAsState()
                val isSelected = tab == activeTab

                val bgColor = when {
                    isFocused -> Color.White
                    isSelected -> BazeColors.Accent.copy(alpha = 0.22f)
                    else -> Color.Transparent
                }
                val contentColor = when {
                    isFocused -> Color(0xFF04131E)
                    isSelected -> BazeColors.Accent
                    else -> BazeColors.TextSecondary
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        )
                        .focusable(interactionSource = interactionSource),
                    shape = RoundedCornerShape(10.dp),
                    color = bgColor,
                    border = if (isFocused) BorderStroke(2.dp, BazeColors.FocusBorder) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.label,
                            color = contentColor,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: NavTab): ImageVector = when (tab) {
    NavTab.HOME -> Icons.Filled.Home
    NavTab.MOVIES -> Icons.Filled.Movie
    NavTab.SERIES -> Icons.Filled.Tv
    NavTab.SPORTS -> Icons.Filled.SportsSoccer
    NavTab.NEWS -> Icons.Filled.Newspaper
    NavTab.PODCASTS -> Icons.Filled.Podcasts
    NavTab.INFO -> Icons.Filled.Info
    NavTab.LIVE_TV -> Icons.Filled.LiveTv
    NavTab.RADIO -> Icons.Filled.Radio
    NavTab.SEARCH -> Icons.Filled.Search
    NavTab.SETTINGS -> Icons.Filled.Settings
}

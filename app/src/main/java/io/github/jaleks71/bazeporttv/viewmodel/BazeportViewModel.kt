package io.github.jaleks71.bazeporttv.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.github.jaleks71.bazeporttv.BazeportApplication
import io.github.jaleks71.bazeporttv.data.*

enum class NavTab(val label: String, val disableKey: String? = null) {
    HOME("Home"),
    MOVIES("Movies", "MOVIES"),
    SERIES("Series", "SERIES"),
    SPORTS("Sports", "SPORTS"),
    NEWS("News", "NEWS"),
    PODCASTS("Podcasts", "PODCASTS"),
    INFO("Information", "INFORMATION"),
    LIVE_TV("Live TV", "TV"),
    RADIO("Radio", "RADIO"),
    SEARCH("Search"),
    SETTINGS("Settings")
}

sealed interface DetailScreen {
    data object None : DetailScreen
    data class MovieDetail(val movie: Movie) : DetailScreen
    data class SeriesDetail(val series: Series) : DetailScreen
    data class PodcastDetail(val show: PodcastShow, val isNews: Boolean = false) : DetailScreen
    data class InfoDetail(val item: InfoPortalItem) : DetailScreen
    data class RssArticle(val item: RssItem, val feedTitle: String) : DetailScreen
}

data class MainUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val settings: ClientSettings = ClientSettings(),
    val activeTab: NavTab = NavTab.HOME,
    val detailScreen: DetailScreen = DetailScreen.None,
    val activePlayback: PlaybackRequest? = null,

    // Catalog
    val genres: List<String> = emptyList(),
    val selectedGenre: String = "All",
    val movies: List<Movie> = emptyList(),
    val series: List<Series> = emptyList(),
    val sportsServices: List<SportsService> = emptyList(),
    val selectedSportsServiceId: String? = null,
    val sportsGroups: List<SportsGroup> = emptyList(),
    val selectedSportsGroupId: String? = null,
    val sportsItems: List<SportsItem> = emptyList(),
    val isLoadingSports: Boolean = false,
    val newsShows: List<PodcastShow> = emptyList(),
    val podcasts: List<PodcastShow> = emptyList(),
    val podcastEpisodes: List<PodcastEpisode> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val rssFeeds: List<RssFeed> = emptyList(),
    val infoItems: List<InfoPortalItem> = emptyList(),
    val infoFolderChildren: List<InfoPortalItem> = emptyList(),
    val tvChannels: List<TvChannel> = emptyList(),
    val radioChannels: List<TvChannel> = emptyList(),

    // Search
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchMovies: List<Movie> = emptyList(),
    val searchSeries: List<Series> = emptyList(),
    val searchSports: List<SportsItem> = emptyList(),
    val searchPodcasts: List<PodcastShow> = emptyList()
) {
    val visibleTabs: List<NavTab>
        get() {
            val disabled = settings.disabledApps.map { it.uppercase() }.toSet()
            return NavTab.entries.filter { tab ->
                when (tab) {
                    NavTab.HOME, NavTab.SEARCH, NavTab.SETTINGS -> true
                    NavTab.SPORTS -> !disabled.contains("SPORTS") && (settings.hasSportsContent || sportsServices.isNotEmpty())
                    NavTab.LIVE_TV -> !disabled.contains("TV") && tvChannels.isNotEmpty()
                    NavTab.RADIO -> !disabled.contains("RADIO") && radioChannels.isNotEmpty()
                    else -> tab.disableKey == null || !disabled.contains(tab.disableKey)
                }
            }
        }
}

class BazeportViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BazeportApplication
    val api: BazeportApi = app.api
    val storage: LocalStorage = app.storage

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val continueWatching: StateFlow<List<ContinueWatchingItem>> = storage.continueWatching

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val ok = api.ensureSession()
                if (!ok) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Could not connect to ${api.baseUrl}. Verify you are on the workplace network."
                        )
                    }
                    return@launch
                }

                val settings = runCatching { api.getSettings() }.getOrDefault(ClientSettings())
                val lang = settings.contentMainLanguage.ifBlank { "eng" }
                val disabled = settings.disabledApps.map { it.uppercase() }.toSet()

                coroutineScope {
                    val genresDef = async { runCatching { api.getGenres() }.getOrDefault(emptyList()) }
                    val moviesDef = async { runCatching { api.getMovies(lang) }.getOrDefault(emptyList()) }
                    val seriesDef = async { runCatching { api.getSeries(lang) }.getOrDefault(emptyList()) }
                    val sportsDef = async {
                        if (settings.hasSportsContent) runCatching { api.getSportsServices() }.getOrDefault(emptyList())
                        else emptyList()
                    }
                    val podcastsDef = async { runCatching { api.getPodcasts() }.getOrDefault(emptyList()) }
                    val newsDef = async { runCatching { api.getNewsPodcasts() }.getOrDefault(emptyList()) }
                    val rssDef = async { runCatching { api.getRssFeeds() }.getOrDefault(emptyList()) }
                    val infoDef = async { runCatching { api.getInfoPortalRoot(lang) }.getOrDefault(emptyList()) }
                    val tvDef = async {
                        if (!disabled.contains("TV")) runCatching { api.getTvChannels() }.getOrDefault(emptyList())
                        else emptyList()
                    }
                    val radioDef = async {
                        if (!disabled.contains("RADIO")) runCatching { api.getRadioChannels() }.getOrDefault(emptyList())
                        else emptyList()
                    }

                    val sportsServices = sportsDef.await()
                    val firstService = sportsServices.firstOrNull()
                    val firstGroups = if (firstService != null) {
                        runCatching { api.getSportsGroups(firstService.id) }.getOrDefault(emptyList())
                    } else emptyList()
                    val firstGroup = firstGroups.firstOrNull()
                    val firstItems = if (firstGroup != null) {
                        runCatching { api.getSportsItems(firstGroup.id) }.getOrDefault(emptyList())
                    } else emptyList()

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            settings = settings,
                            genres = genresDef.await(),
                            movies = moviesDef.await(),
                            series = seriesDef.await(),
                            sportsServices = sportsServices,
                            selectedSportsServiceId = firstService?.id,
                            sportsGroups = firstGroups,
                            selectedSportsGroupId = firstGroup?.id,
                            sportsItems = firstItems,
                            podcasts = podcastsDef.await(),
                            newsShows = newsDef.await(),
                            rssFeeds = rssDef.await().filter { f -> f.enabled && f.items.isNotEmpty() },
                            infoItems = infoDef.await().sortedBy { item -> item.sortOrder },
                            tvChannels = tvDef.await(),
                            radioChannels = radioDef.await()
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to load Bazeport: ${e.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(activeTab = tab, detailScreen = DetailScreen.None) }
    }

    fun selectGenre(genre: String) {
        _uiState.update { it.copy(selectedGenre = genre) }
    }

    fun openMovieDetail(movie: Movie) {
        _uiState.update { it.copy(detailScreen = DetailScreen.MovieDetail(movie)) }
    }

    fun openSeriesDetail(series: Series) {
        _uiState.update { it.copy(detailScreen = DetailScreen.SeriesDetail(series)) }
    }

    fun openPodcastDetail(show: PodcastShow, isNews: Boolean = false) {
        _uiState.update {
            it.copy(
                detailScreen = DetailScreen.PodcastDetail(show, isNews),
                podcastEpisodes = emptyList(),
                isLoadingEpisodes = true
            )
        }
        viewModelScope.launch {
            val eps = runCatching { api.getPodcastEpisodes(show.id) }.getOrDefault(emptyList())
            _uiState.update { it.copy(podcastEpisodes = eps, isLoadingEpisodes = false) }
        }
    }

    fun openInfoDetail(item: InfoPortalItem) {
        _uiState.update {
            it.copy(
                detailScreen = DetailScreen.InfoDetail(item),
                infoFolderChildren = emptyList()
            )
        }
        if (item.isFolder) {
            viewModelScope.launch {
                val lang = _uiState.value.settings.contentMainLanguage.ifBlank { "eng" }
                val children = runCatching { api.getInfoPortalChildren(item.id, lang) }.getOrDefault(emptyList())
                _uiState.update { it.copy(infoFolderChildren = children.sortedBy { c -> c.sortOrder }) }
            }
        }
    }

    fun openRssArticle(item: RssItem, feedTitle: String) {
        _uiState.update { it.copy(detailScreen = DetailScreen.RssArticle(item, feedTitle)) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(detailScreen = DetailScreen.None) }
    }

    fun selectSportsService(serviceId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedSportsServiceId = serviceId, isLoadingSports = true) }
            val groups = runCatching { api.getSportsGroups(serviceId) }.getOrDefault(emptyList())
            val firstGroup = groups.firstOrNull()
            val items = if (firstGroup != null) {
                runCatching { api.getSportsItems(firstGroup.id) }.getOrDefault(emptyList())
            } else emptyList()
            _uiState.update {
                it.copy(
                    sportsGroups = groups,
                    selectedSportsGroupId = firstGroup?.id,
                    sportsItems = items,
                    isLoadingSports = false
                )
            }
        }
    }

    fun selectSportsGroup(groupId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedSportsGroupId = groupId, isLoadingSports = true) }
            val items = runCatching { api.getSportsItems(groupId) }.getOrDefault(emptyList())
            _uiState.update { it.copy(sportsItems = items, isLoadingSports = false) }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            _uiState.update {
                it.copy(
                    searchMovies = emptyList(),
                    searchSeries = emptyList(),
                    searchSports = emptyList(),
                    searchPodcasts = emptyList(),
                    isSearching = false
                )
            }
            return
        }

        // Instant local filter across everything already loaded
        val state = _uiState.value
        val localMovies = state.movies.filter {
            it.title.lowercase().contains(q) ||
                (it.actors?.lowercase()?.contains(q) == true) ||
                it.genres.any { g -> g.lowercase().contains(q) }
        }
        val localSeries = state.series.filter {
            it.title.lowercase().contains(q) ||
                (it.actors?.lowercase()?.contains(q) == true)
        }
        val localSports = state.sportsItems.filter {
            it.title.lowercase().contains(q) ||
                it.participants.any { p -> p.lowercase().contains(q) }
        }
        val localPods = (state.podcasts + state.newsShows).filter {
            it.title.lowercase().contains(q) ||
                (it.author?.lowercase()?.contains(q) == true)
        }

        _uiState.update {
            it.copy(
                searchMovies = localMovies,
                searchSeries = localSeries,
                searchSports = localSports,
                searchPodcasts = localPods
            )
        }
    }

    fun playMovie(movie: Movie, startFromBeginning: Boolean = false) {
        val streamUrl = api.resolveUrl(movie.url) ?: return
        val savedPos = if (startFromBeginning) 0L else (storage.getProgressFor(movie.id)?.positionMs ?: 0L)
        _uiState.update {
            it.copy(
                activePlayback = PlaybackRequest(
                    mediaId = movie.id,
                    contentType = "MOVIE",
                    title = movie.title,
                    subtitle = listOfNotNull(movie.year?.toString(), movie.displayDuration.ifBlank { null }).joinToString(" • "),
                    streamUrl = streamUrl,
                    imageUrl = api.resolveImageUrl(movie.bestBackdrop, 800, 450),
                    isDrm = movie.isWideVine || streamUrl.endsWith(".mpd", ignoreCase = true),
                    startPositionMs = savedPos,
                    vodPlaybackType = "movie"
                )
            )
        }
    }

    fun playEpisode(series: Series, episode: Episode, startFromBeginning: Boolean = false) {
        val req = buildEpisodeRequest(series, episode, startFromBeginning) ?: return
        _uiState.update { it.copy(activePlayback = req) }
    }

    private fun buildEpisodeRequest(
        series: Series,
        episode: Episode,
        startFromBeginning: Boolean
    ): PlaybackRequest? {
        val streamUrl = api.resolveUrl(episode.url) ?: return null
        val all = series.allEpisodes
        val idx = all.indexOfFirst { it.id == episode.id }
        val nextEp = if (idx >= 0 && idx + 1 < all.size) all[idx + 1] else null
        val nextReq = nextEp?.let {
            val nextUrl = api.resolveUrl(it.url) ?: return@let null
            PlaybackRequest(
                mediaId = it.id,
                contentType = "EPISODE",
                title = "${series.title} - ${it.code}",
                subtitle = it.title,
                streamUrl = nextUrl,
                imageUrl = api.resolveImageUrl(it.thumbnail ?: series.bestBackdrop, 800, 450),
                isDrm = it.isWideVine || nextUrl.endsWith(".mpd", ignoreCase = true),
                startPositionMs = 0L,
                vodPlaybackType = "series",
                seriesId = series.id,
                seasonNumber = it.season,
                episodeNumber = it.episode
            )
        }

        val savedPos = if (startFromBeginning) 0L else (storage.getProgressFor(episode.id)?.positionMs ?: 0L)
        return PlaybackRequest(
            mediaId = episode.id,
            contentType = "EPISODE",
            title = "${series.title} - ${episode.code}",
            subtitle = episode.title,
            streamUrl = streamUrl,
            imageUrl = api.resolveImageUrl(episode.thumbnail ?: series.bestBackdrop, 800, 450),
            isDrm = episode.isWideVine || streamUrl.endsWith(".mpd", ignoreCase = true),
            startPositionMs = savedPos,
            vodPlaybackType = "series",
            seriesId = series.id,
            seasonNumber = episode.season,
            episodeNumber = episode.episode,
            nextEpisode = nextReq
        )
    }

    fun playSportsItem(item: SportsItem) {
        val streamUrl = api.resolveUrl(item.webUrl) ?: return
        val savedPos = storage.getProgressFor(item.id)?.positionMs ?: 0L
        _uiState.update {
            it.copy(
                activePlayback = PlaybackRequest(
                    mediaId = item.id,
                    contentType = "SPORTS",
                    title = item.title,
                    subtitle = listOfNotNull(item.groupTitle, item.serviceTitle).joinToString(" • "),
                    streamUrl = streamUrl,
                    imageUrl = api.resolveUrl(item.artworkUrl),
                    isDrm = streamUrl.endsWith(".mpd", ignoreCase = true),
                    startPositionMs = savedPos
                )
            )
        }
    }

    fun playPodcastEpisode(show: PodcastShow, episode: PodcastEpisode, isNews: Boolean) {
        val streamUrl = api.resolveUrl(episode.webUrl) ?: return
        val savedPos = storage.getProgressFor(episode.effectiveId)?.positionMs ?: 0L
        _uiState.update {
            it.copy(
                activePlayback = PlaybackRequest(
                    mediaId = episode.effectiveId,
                    contentType = if (isNews) "NEWS" else "PODCAST",
                    title = episode.title,
                    subtitle = show.title,
                    streamUrl = streamUrl,
                    imageUrl = api.resolveImageUrl(episode.imagePath ?: show.imagePath, 600, 600),
                    isDrm = false,
                    isAudioOnly = !episode.isVideo,
                    startPositionMs = savedPos
                )
            )
        }
    }

    fun playTvChannel(channel: TvChannel, isRadio: Boolean = false) {
        val streamUrl = api.resolveUrl(channel.streamUrl) ?: return
        _uiState.update {
            it.copy(
                activePlayback = PlaybackRequest(
                    mediaId = channel.effectiveId,
                    contentType = if (isRadio) "RADIO" else "LIVE_TV",
                    title = channel.name,
                    subtitle = if (isRadio) "Live Radio" else "Live TV",
                    streamUrl = streamUrl,
                    imageUrl = api.resolveUrl(channel.imageUrl),
                    isDrm = false,
                    isAudioOnly = isRadio,
                    startPositionMs = 0L
                )
            )
        }
    }

    fun resumeContinueWatching(item: ContinueWatchingItem) {
        // If it's a series episode, resolve full next-episode chaining if series is loaded
        if (item.contentType == "EPISODE" && item.seriesId != null) {
            val series = _uiState.value.series.firstOrNull { it.id == item.seriesId }
            val ep = series?.allEpisodes?.firstOrNull { it.id == item.mediaId }
            if (series != null && ep != null) {
                playEpisode(series, ep, startFromBeginning = false)
                return
            }
        }
        val isAudio = item.streamUrl.lowercase().endsWith(".mp3") || item.streamUrl.lowercase().endsWith(".aac")
        _uiState.update {
            it.copy(
                activePlayback = PlaybackRequest(
                    mediaId = item.mediaId,
                    contentType = item.contentType,
                    title = item.title,
                    subtitle = item.subtitle,
                    streamUrl = item.streamUrl,
                    imageUrl = item.imageUrl,
                    isDrm = item.isDrm,
                    isAudioOnly = isAudio,
                    startPositionMs = item.positionMs,
                    vodPlaybackType = when (item.contentType) {
                        "MOVIE" -> "movie"
                        "EPISODE" -> "series"
                        else -> null
                    },
                    seriesId = item.seriesId,
                    seasonNumber = item.seasonNumber,
                    episodeNumber = item.episodeNumber
                )
            )
        }
    }

    fun switchPlaybackTo(next: PlaybackRequest) {
        // If next episode belongs to a series, chain its own next episode too
        val enriched = if (next.contentType == "EPISODE" && next.seriesId != null) {
            val series = _uiState.value.series.firstOrNull { it.id == next.seriesId }
            val ep = series?.allEpisodes?.firstOrNull { it.id == next.mediaId }
            if (series != null && ep != null) buildEpisodeRequest(series, ep, startFromBeginning = true) ?: next
            else next
        } else next
        _uiState.update { it.copy(activePlayback = enriched) }
    }

    fun closePlayback() {
        _uiState.update { it.copy(activePlayback = null) }
    }

    fun savePlaybackProgress(request: PlaybackRequest, positionMs: Long, durationMs: Long) {
        if (request.contentType == "LIVE_TV" || request.contentType == "RADIO") return
        storage.saveProgress(
            ContinueWatchingItem(
                mediaId = request.mediaId,
                contentType = request.contentType,
                title = request.title,
                subtitle = request.subtitle,
                seriesId = request.seriesId,
                seasonNumber = request.seasonNumber,
                episodeNumber = request.episodeNumber,
                imageUrl = request.imageUrl,
                streamUrl = request.streamUrl,
                isDrm = request.isDrm,
                positionMs = positionMs,
                durationMs = durationMs
            )
        )
    }
}

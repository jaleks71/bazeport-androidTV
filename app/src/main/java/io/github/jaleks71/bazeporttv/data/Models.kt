package io.github.jaleks71.bazeporttv.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ClientSettings(
    val contentMainLanguage: String = "eng",
    val contentLanguages: List<String> = listOf("eng"),
    val pgRatingPinRequired: Int = 0,
    val customMenuTitles: Map<String, String> = emptyMap(),
    val client: ClientThemeWrapper? = null,
    val disabledApps: List<String> = emptyList(),
    val hasBcsContent: Boolean = true,
    val hasNetPvr: Boolean = false,
    val hasSportsContent: Boolean = false,
    val isSeea: Boolean = false
)

@Serializable
data class ClientThemeWrapper(
    val theme: ClientTheme? = null
)

@Serializable
data class ClientTheme(
    val logo: String? = null,
    val color1: String? = null
)

@Serializable
data class Movie(
    val id: String = "",
    val title: String = "",
    val originalTitle: String? = null,
    val year: Int? = null,
    val pg: String? = null,
    val duration: String? = null,
    val runningTime: String? = null,
    val description: String? = null,
    val actors: String? = null,
    val directors: String? = null,
    val genres: List<String> = emptyList(),
    val audioTracks: List<String> = emptyList(),
    val subtitleTracks: List<String> = emptyList(),
    val url: String? = null,
    val thumbnail: String? = null,
    val poster: String? = null,
    val cover: String? = null,
    val backdrop: String? = null,
    val artwork: String? = null,
    val copyright: String? = null,
    val isWideVine: Boolean = false,
    val isFairPlay: Boolean = false,
    val created: Long = 0L
) {
    val bestPoster: String? get() = poster ?: thumbnail ?: artwork ?: cover ?: backdrop
    val bestBackdrop: String? get() = backdrop ?: cover ?: artwork ?: poster ?: thumbnail
    val displayDuration: String get() = duration ?: runningTime ?: ""
}

@Serializable
data class Series(
    val id: String = "",
    val title: String = "",
    val originalTitle: String? = null,
    val year: Int? = null,
    val pg: String? = null,
    val description: String? = null,
    val actors: String? = null,
    val genres: List<String> = emptyList(),
    val thumbnail: String? = null,
    val poster: String? = null,
    val cover: String? = null,
    val backdrop: String? = null,
    val artwork: String? = null,
    val copyright: String? = null,
    val seasons: List<Season> = emptyList(),
    val created: Long = 0L
) {
    val bestPoster: String? get() = poster ?: thumbnail ?: artwork ?: cover ?: backdrop
    val bestBackdrop: String? get() = backdrop ?: cover ?: artwork ?: poster ?: thumbnail
    val allEpisodes: List<Episode>
        get() = seasons.sortedBy { it.seasonNumber }
            .flatMap { s -> s.episodes.sortedBy { it.episode } }
}

@Serializable
data class Season(
    val seasonNumber: Int = 1,
    val episodes: List<Episode> = emptyList()
)

@Serializable
data class Episode(
    val id: String = "",
    val title: String = "",
    val originalTitle: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val description: String? = null,
    val duration: String? = null,
    val runningTime: String? = null,
    val url: String? = null,
    val thumbnail: String? = null,
    val audioTracks: List<String> = emptyList(),
    val subtitleTracks: List<String> = emptyList(),
    val isWideVine: Boolean = false,
    val isFairPlay: Boolean = false
) {
    val displayDuration: String get() = duration ?: runningTime ?: ""
    val code: String get() = "S%02dE%02d".format(season, episode)
}

@Serializable
data class SportsService(
    val id: String = "",
    val key: String = "",
    val title: String = "",
    val description: String? = null,
    val artworkUrl: String? = null,
    val licensor: String? = null,
    val itemCount: Int = 0
)

@Serializable
data class SportsGroup(
    val id: String = "",
    val service: String = "",
    val ordinal: Int = 0,
    val title: String = "",
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val artworkUrl: String? = null,
    val itemCount: Int = 0
)

@Serializable
data class SportsItem(
    val id: String = "",
    val service: String = "",
    val serviceTitle: String? = null,
    val group: String = "",
    val groupTitle: String? = null,
    val groupOrdinal: Int = 0,
    val ordinal: Int = 0,
    val title: String = "",
    val participants: List<String> = emptyList(),
    val playedAt: String? = null,
    val published: String? = null,
    val description: String? = null,
    val artworkUrl: String? = null,
    val durationSeconds: Int = 0,
    val webUrl: String? = null
) {
    val formattedDuration: String
        get() = if (durationSeconds > 0) {
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m ${secs}s"
        } else ""
}

@Serializable
data class PodcastShow(
    val id: String = "",
    val title: String = "",
    val author: String? = null,
    val type: String? = null,
    val description: PodcastDescription? = null,
    val imagePath: String? = null,
    val count: Int = 0,
    val mostRecentEpisode: String? = null,
    val first: PodcastEpisodeSummary? = null
)

@Serializable
data class PodcastDescription(
    val short: String? = null,
    val long: String? = null
)

@Serializable
data class PodcastEpisodeSummary(
    val id: String = "",
    val title: String = "",
    val description: String? = null,
    val published: String? = null,
    val webUrl: String? = null
)

@Serializable
data class PodcastEpisode(
    val id: String = "",
    @SerialName("_id") val mongoId: String? = null,
    val title: String = "",
    val description: String? = null,
    val published: String? = null,
    val duration: String? = null,
    val webUrl: String? = null,
    val imagePath: String? = null,
    val podcast: PodcastShow? = null
) {
    val effectiveId: String get() = id.ifEmpty { mongoId ?: title }
    val isVideo: Boolean get() = (webUrl ?: "").lowercase().let {
        it.endsWith(".mp4") || it.endsWith(".m3u8") || it.endsWith(".mpd") || it.endsWith(".webm")
    }
}

@Serializable
data class RssFeed(
    @SerialName("_id") val id: String = "",
    val title: String? = null,
    val name: String? = null,
    val enabled: Boolean = true,
    val items: List<RssItem> = emptyList()
) {
    val displayTitle: String get() = title ?: name ?: "News Feed"
}

@Serializable
data class RssItem(
    val title: String = "",
    val content: String? = null,
    val description: String? = null,
    val pubDate: String? = null,
    val isoDate: String? = null,
    val link: String? = null
) {
    val bodyText: String get() = content ?: description ?: ""
}

@Serializable
data class InfoPortalItem(
    val id: String = "",
    val title: String = "",
    val body: String? = null,
    val isFolder: Boolean = false,
    val imageUrl: String? = null,
    val parentId: String? = null,
    val sortOrder: Int = 0,
    val type: String? = null
)

@Serializable
data class TvChannel(
    val id: String = "",
    @SerialName("_id") val mongoId: String? = null,
    val name: String = "",
    val number: Int? = null,
    val url: String? = null,
    val hlsUrl: String? = null,
    val logo: String? = null,
    val icon: String? = null
) {
    val effectiveId: String get() = id.ifEmpty { mongoId ?: name }
    val streamUrl: String? get() = hlsUrl ?: url
    val imageUrl: String? get() = logo ?: icon
}

@Serializable
data class VodPlaybackCheck(
    val status: Boolean = true,
    val reason: String? = null
)

@Serializable
data class ContinueWatchingItem(
    val mediaId: String,
    val contentType: String, // MOVIE, EPISODE, SPORTS, NEWS, PODCAST
    val title: String,
    val subtitle: String = "",
    val seriesId: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val imageUrl: String? = null,
    val streamUrl: String,
    val isDrm: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class PlaybackRequest(
    val mediaId: String,
    val contentType: String, // MOVIE, EPISODE, SPORTS, NEWS, PODCAST, LIVE_TV, RADIO
    val title: String,
    val subtitle: String = "",
    val streamUrl: String,
    val imageUrl: String? = null,
    val isDrm: Boolean = false,
    val isAudioOnly: Boolean = false,
    val startPositionMs: Long = 0L,
    val vodPlaybackType: String? = null, // "movie" or "series" for /api/restng/vod/playback
    val seriesId: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val nextEpisode: PlaybackRequest? = null
)

package io.github.jaleks71.bazeporttv.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import io.github.jaleks71.bazeporttv.BuildConfig
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class BazeportApi(private val storage: LocalStorage) {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val loginMutex = Mutex()
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val hostCookies = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(hostCookies) {
                for (cookie in cookies) {
                    hostCookies.removeAll { it.name == cookie.name }
                    hostCookies.add(cookie)
                    if (cookie.name == "bp.jwt") {
                        storage.saveJwtCookie(cookie.value)
                    }
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val hostCookies = cookieStore[url.host]
            if (hostCookies != null && hostCookies.isNotEmpty()) {
                return synchronized(hostCookies) { hostCookies.toList() }
            }
            val savedJwt = storage.getJwtCookie()
            if (!savedJwt.isNullOrBlank()) {
                val restored = Cookie.Builder()
                    .name("bp.jwt")
                    .value(savedJwt)
                    .domain(url.host)
                    .path("/")
                    .build()
                return listOf(restored)
            }
            return emptyList()
        }
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val baseUrl: String get() = storage.getBaseUrl()

    val drmLicenseUrl: String get() = "$baseUrl/drm/widevine/license"

    fun resolveUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val cleaned = path.replace("/mnt", "")
        return when {
            cleaned.startsWith("http://") || cleaned.startsWith("https://") -> cleaned
            cleaned.startsWith("/") -> "$baseUrl$cleaned"
            else -> "$baseUrl/$cleaned"
        }
    }

    fun resolveImageUrl(path: String?, width: Int? = null, height: Int? = null): String? {
        val base = resolveUrl(path) ?: return null
        if (width == null && height == null) return base
        if (!base.contains("/api/images/")) return base
        val sep = if (base.contains("?")) "&" else "?"
        val params = buildList {
            add("preventUpscale=true")
            add("crop=true")
            add("format=webp")
            if (width != null) add("w=$width")
            if (height != null) add("h=$height")
        }.joinToString("&")
        return "$base$sep$params"
    }

    suspend fun login(): Boolean = loginMutex.withLock {
        withContext(Dispatchers.IO) {
            val aesKey = BuildConfig.BAZEPORT_AES_KEY
            if (aesKey.toByteArray(Charsets.UTF_8).size != 32) {
                throw IllegalStateException(
                    "Client login key is not configured. Set bazeport.aesKey in local.properties before building."
                )
            }
            val deviceId = storage.getOrCreateDeviceId()
            val ivBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val ivHex = ivBytes.joinToString("") { "%02x".format(it) }

            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            val secretKey = SecretKeySpec(aesKey.toByteArray(Charsets.UTF_8), "AES")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, IvParameterSpec(ivBytes))
            val encrypted = cipher.doFinal(deviceId.toByteArray(Charsets.UTF_8))
            val passwordB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)

            val payload = """{"username":"==$deviceId$ivHex","password":"$passwordB64","iv":"$ivHex"}"""
            val request = Request.Builder()
                .url("$baseUrl/api/restng/app/login")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            okHttpClient.newCall(request).execute().use { resp ->
                resp.isSuccessful
            }
        }
    }

    private suspend fun getJsonString(path: String, retryAuth: Boolean = true): String =
        withContext(Dispatchers.IO) {
            val url = if (path.startsWith("http")) path else "$baseUrl$path"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            okHttpClient.newCall(request).execute().use { resp ->
                if (resp.code == 401 && retryAuth) {
                    if (login()) {
                        return@withContext getJsonString(path, retryAuth = false)
                    }
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code} for $path")
                }
                resp.body?.string() ?: ""
            }
        }

    suspend fun ensureSession(): Boolean {
        if (storage.getJwtCookie().isNullOrBlank()) {
            return login()
        }
        return try {
            checkLicense()
            true
        } catch (_: Exception) {
            login()
        }
    }

    suspend fun checkLicense(): Boolean {
        val body = getJsonString("/api/restng/client/license?t=${System.currentTimeMillis()}")
        return body.contains("OK", ignoreCase = true)
    }

    suspend fun getSettings(): ClientSettings {
        val raw = getJsonString("/api/restng/client/settings?flavor=web")
        return json.decodeFromString(raw)
    }

    suspend fun getGenres(): List<String> {
        val raw = getJsonString("/api/restng/client/vod/genres")
        return json.decodeFromString(raw)
    }

    suspend fun getMovies(lang: String = "eng"): List<Movie> {
        val raw = getJsonString("/api/restng/client/vod/movies?lang=$lang&widevine=true")
        return json.decodeFromString(raw)
    }

    suspend fun getSeries(lang: String = "eng"): List<Series> {
        val raw = getJsonString("/api/restng/client/vod/series?lang=$lang&widevine=true")
        return json.decodeFromString(raw)
    }

    suspend fun checkVodPlayback(title: String, type: String, id: String): VodPlaybackCheck {
        return try {
            val encTitle = URLEncoder.encode(title, "UTF-8")
            val encType = URLEncoder.encode(type, "UTF-8")
            val encId = URLEncoder.encode(id, "UTF-8")
            val raw = getJsonString("/api/restng/vod/playback?title=$encTitle&type=$encType&id=$encId")
            json.decodeFromString(raw)
        } catch (_: Exception) {
            VodPlaybackCheck(status = true)
        }
    }

    suspend fun getSportsServices(): List<SportsService> {
        val raw = getJsonString("/api/restng/client/sports/services")
        return json.decodeFromString(raw)
    }

    suspend fun getSportsGroups(serviceId: String): List<SportsGroup> {
        val raw = getJsonString("/api/restng/client/sports/services/$serviceId/groups")
        return json.decodeFromString(raw)
    }

    suspend fun getSportsItems(groupId: String): List<SportsItem> {
        val raw = getJsonString("/api/restng/client/sports/groups/$groupId/items")
        return json.decodeFromString(raw)
    }

    suspend fun getPodcasts(): List<PodcastShow> {
        val raw = getJsonString("/api/restng/client/podcasts/podcast")
        return json.decodeFromString(raw)
    }

    suspend fun getNewsPodcasts(): List<PodcastShow> {
        val raw = getJsonString("/api/restng/client/podcasts/podcast/news")
        return json.decodeFromString(raw)
    }

    suspend fun getPodcastEpisodes(podcastId: String): List<PodcastEpisode> {
        val raw = getJsonString("/api/restng/client/podcasts/episodesFor/$podcastId")
        return json.decodeFromString(raw)
    }

    suspend fun getRssFeeds(): List<RssFeed> {
        val raw = getJsonString("/api/restng/client/rss/0")
        return json.decodeFromString(raw)
    }

    suspend fun getInfoPortalRoot(lang: String = "eng"): List<InfoPortalItem> {
        val raw = getJsonString(
            "/api/restng/client/infoportal/children/all/$lang?fallbackLanguage=$lang&utcOffsetMinutes=0"
        )
        return json.decodeFromString(raw)
    }

    suspend fun getInfoPortalChildren(parentId: String, lang: String = "eng"): List<InfoPortalItem> {
        val raw = getJsonString(
            "/api/restng/client/infoportal/children/$parentId/$lang?fallbackLanguage=$lang&utcOffsetMinutes=0"
        )
        return json.decodeFromString(raw)
    }

    suspend fun getTvChannels(): List<TvChannel> {
        val raw = getJsonString("/api/restng/client/channels/tv")
        return json.decodeFromString(raw)
    }

    suspend fun getRadioChannels(): List<TvChannel> {
        val raw = getJsonString("/api/restng/client/channels/radio")
        return json.decodeFromString(raw)
    }

    suspend fun searchServer(query: String, lang: String = "eng"): Pair<List<Movie>, List<Series>> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        val raw = getJsonString("/api/restng/client/search/$lang/$encoded?widevine=true")
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyList<Movie>() to emptyList()
        val movies = (root["movies"] as? JsonArray)?.mapNotNull {
            runCatching { json.decodeFromJsonElement<Movie>(it) }.getOrNull()
        } ?: emptyList()
        val series = (root["series"] as? JsonArray)?.mapNotNull {
            runCatching { json.decodeFromJsonElement<Series>(it) }.getOrNull()
        } ?: emptyList()
        return movies to series
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

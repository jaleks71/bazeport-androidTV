package io.github.jaleks71.bazeporttv.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import io.github.jaleks71.bazeporttv.BuildConfig
import java.util.UUID

class LocalStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("bazeport_tv_prefs", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _continueWatching = MutableStateFlow(loadContinueWatching())
    val continueWatching: StateFlow<List<ContinueWatchingItem>> = _continueWatching.asStateFlow()

    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun getJwtCookie(): String? = prefs.getString(KEY_JWT_COOKIE, null)

    fun saveJwtCookie(value: String?) {
        prefs.edit().putString(KEY_JWT_COOKIE, value).apply()
    }

    fun getBaseUrl(): String =
        prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL)?.trimEnd('/') ?: DEFAULT_BASE_URL

    fun setBaseUrl(url: String) {
        val normalized = url.trim().trimEnd('/').ifEmpty { DEFAULT_BASE_URL }
        prefs.edit().putString(KEY_BASE_URL, normalized).apply()
    }

    fun getPreferredAudioLang(): String = prefs.getString(KEY_AUDIO_LANG, "eng") ?: "eng"

    fun setPreferredAudioLang(lang: String) {
        prefs.edit().putString(KEY_AUDIO_LANG, lang).apply()
    }

    fun getPreferredSubtitleLang(): String = prefs.getString(KEY_SUBTITLE_LANG, "off") ?: "off"

    fun setPreferredSubtitleLang(lang: String) {
        prefs.edit().putString(KEY_SUBTITLE_LANG, lang).apply()
    }

    private fun loadContinueWatching(): List<ContinueWatchingItem> {
        val raw = prefs.getString(KEY_CONTINUE_WATCHING, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<ContinueWatchingItem>>(raw)
                .sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getProgressFor(mediaId: String): ContinueWatchingItem? =
        _continueWatching.value.firstOrNull { it.mediaId == mediaId }

    fun saveProgress(item: ContinueWatchingItem) {
        val current = _continueWatching.value.toMutableList()
        current.removeAll { it.mediaId == item.mediaId }

        val isFinished = item.durationMs > 30_000L &&
            (item.positionMs.toFloat() / item.durationMs.toFloat()) >= 0.95f
        val isBarelyStarted = item.positionMs < 5_000L

        if (!isFinished && !isBarelyStarted) {
            current.add(0, item.copy(updatedAt = System.currentTimeMillis()))
        }

        val trimmed = current.take(MAX_CONTINUE_WATCHING)
        _continueWatching.value = trimmed
        prefs.edit().putString(KEY_CONTINUE_WATCHING, json.encodeToString(trimmed)).apply()
    }

    fun removeContinueWatching(mediaId: String) {
        val updated = _continueWatching.value.filterNot { it.mediaId == mediaId }
        _continueWatching.value = updated
        prefs.edit().putString(KEY_CONTINUE_WATCHING, json.encodeToString(updated)).apply()
    }

    fun clearContinueWatching() {
        _continueWatching.value = emptyList()
        prefs.edit().remove(KEY_CONTINUE_WATCHING).apply()
    }

    companion object {
        val DEFAULT_BASE_URL: String = BuildConfig.BAZEPORT_BASE_URL.trimEnd('/')
        private const val MAX_CONTINUE_WATCHING = 30
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_JWT_COOKIE = "bp_jwt_cookie"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_AUDIO_LANG = "preferred_audio_lang"
        private const val KEY_SUBTITLE_LANG = "preferred_subtitle_lang"
        private const val KEY_CONTINUE_WATCHING = "continue_watching_v1"
    }
}

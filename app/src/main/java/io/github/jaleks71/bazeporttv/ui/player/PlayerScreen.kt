package io.github.jaleks71.bazeporttv.ui.player

import android.app.Activity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import io.github.jaleks71.bazeporttv.data.BazeportApi
import io.github.jaleks71.bazeporttv.data.LocalStorage
import io.github.jaleks71.bazeporttv.data.PlaybackRequest
import io.github.jaleks71.bazeporttv.ui.components.TvActionButton
import io.github.jaleks71.bazeporttv.ui.components.TvChip
import io.github.jaleks71.bazeporttv.ui.components.formatMillis
import io.github.jaleks71.bazeporttv.ui.theme.BazeColors

data class SelectableTrack(
    val id: String,
    val label: String,
    val language: String?,
    val group: TrackGroup?,
    val trackIndex: Int,
    val isSelected: Boolean
)

private enum class TrackPickerMode { NONE, AUDIO, SUBTITLES }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    api: BazeportApi,
    storage: LocalStorage,
    onSaveProgress: (PlaybackRequest, Long, Long) -> Unit,
    onSwitchPlayback: (PlaybackRequest) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(request.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showControls by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var seekToastText by remember { mutableStateOf<String?>(null) }
    var pickerMode by remember { mutableStateOf(TrackPickerMode.NONE) }
    var audioTracks by remember { mutableStateOf<List<SelectableTrack>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SelectableTrack>>(emptyList()) }
    var videoQualityLabel by remember { mutableStateOf("") }

    // Interactive scrubbing state
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPreviewMs by remember { mutableLongStateOf(0L) }
    var scrubStepCount by remember { mutableIntStateOf(0) }
    var lastScrubKeyTime by remember { mutableLongStateOf(0L) }

    val rootFocusRequester = remember { FocusRequester() }
    val seekBarFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var focusSeekBarOnShow by remember { mutableStateOf(false) }

    val trackSelector = remember {
        DefaultTrackSelector(context).apply {
            val prefAudio = storage.getPreferredAudioLang()
            val prefSub = storage.getPreferredSubtitleLang()
            val builder = buildUponParameters()
                .setForceHighestSupportedBitrate(true)
                .setPreferredAudioLanguage(prefAudio)
            if (prefSub == "off") {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            } else {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setPreferredTextLanguage(prefSub)
            }
            setParameters(builder)
        }
    }

    val exoPlayer = remember(request.mediaId, request.streamUrl) {
        val dataSourceFactory = OkHttpDataSource.Factory(api.okHttpClient)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
            .build()

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    fun refreshTrackLists(tracks: Tracks) {
        val audios = mutableListOf<SelectableTrack>()
        val subs = mutableListOf<SelectableTrack>()
        var anySubSelected = false

        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val label = fmt.label?.takeIf { it.isNotBlank() }
                            ?: fmt.language?.uppercase()
                            ?: "Audio ${audios.size + 1}"
                        val ch = if (fmt.channelCount > 2) " (${fmt.channelCount}ch)" else ""
                        audios.add(
                            SelectableTrack(
                                id = "${group.mediaTrackGroup.id}_$i",
                                label = "$label$ch",
                                language = fmt.language,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val selected = group.isTrackSelected(i)
                        if (selected) anySubSelected = true
                        val label = fmt.label?.takeIf { it.isNotBlank() }
                            ?: fmt.language?.uppercase()
                            ?: "Subtitle ${subs.size + 1}"
                        subs.add(
                            SelectableTrack(
                                id = "${group.mediaTrackGroup.id}_$i",
                                label = label,
                                language = fmt.language,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                isSelected = selected
                            )
                        )
                    }
                }
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i)) {
                            val fmt = group.getTrackFormat(i)
                            if (fmt.height > 0) {
                                val mbps = if (fmt.bitrate > 0) " • %.1f Mbps".format(fmt.bitrate / 1_000_000f) else ""
                                videoQualityLabel = "${fmt.height}p$mbps"
                            }
                        }
                    }
                }
            }
        }

        audioTracks = audios
        subtitleTracks = listOf(
            SelectableTrack(
                id = "off",
                label = "Off",
                language = "off",
                group = null,
                trackIndex = -1,
                isSelected = !anySubSelected
            )
        ) + subs
    }

    LaunchedEffect(request.mediaId, request.streamUrl) {
        errorText = null
        isBuffering = true
        if (request.vodPlaybackType != null) {
            val check = api.checkVodPlayback(request.title, request.vodPlaybackType, request.mediaId)
            if (!check.status && !check.reason.isNullOrBlank()) {
                errorText = check.reason
                isBuffering = false
                return@LaunchedEffect
            }
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(request.streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(request.title)
                    .setSubtitle(request.subtitle)
                    .build()
            )

        if (request.isDrm || request.streamUrl.endsWith(".mpd", ignoreCase = true)) {
            val drmConfig = MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                .setLicenseUri(api.drmLicenseUrl)
                .setMultiSession(true)
                .build()
            mediaItemBuilder.setDrmConfiguration(drmConfig)
        }

        exoPlayer.setMediaItem(mediaItemBuilder.build())
        if (request.startPositionMs > 0L) {
            exoPlayer.seekTo(request.startPositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    onSaveProgress(request, exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                    if (request.nextEpisode != null) {
                        onSwitchPlayback(request.nextEpisode)
                    } else {
                        showControls = true
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    onSaveProgress(request, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackLists(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorText = "Playback error (${error.errorCodeName}): ${error.localizedMessage ?: "Unable to play stream"}"
                showControls = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            onSaveProgress(request, pos, dur)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Auto-commit scrub after brief pause (500ms after last scrub key)
    LaunchedEffect(isScrubbing, lastScrubKeyTime) {
        if (isScrubbing) {
            delay(550)
            if (isScrubbing && System.currentTimeMillis() - lastScrubKeyTime >= 500L) {
                exoPlayer.seekTo(scrubPreviewMs)
                currentPosMs = scrubPreviewMs
                isScrubbing = false
                scrubStepCount = 0
                lastInteractionTime = System.currentTimeMillis()
            }
        }
    }

    // Periodic position update + Continue Watching save every 5 seconds
    LaunchedEffect(exoPlayer, request.mediaId) {
        var tick = 0
        while (true) {
            delay(500)
            if (!isScrubbing) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            val d = exoPlayer.duration
            if (d > 0L) durationMs = d
            tick++
            if (tick % 10 == 0 && durationMs > 0L && !isScrubbing) {
                onSaveProgress(request, currentPosMs, durationMs)
            }
            if (showControls && !isScrubbing && pickerMode == TrackPickerMode.NONE && isPlaying && !request.isAudioOnly) {
                if (System.currentTimeMillis() - lastInteractionTime > 5_000L) {
                    showControls = false
                }
            }
        }
    }

    LaunchedEffect(seekToastText) {
        if (seekToastText != null) {
            delay(1200)
            seekToastText = null
        }
    }

    LaunchedEffect(showControls, pickerMode) {
        if (showControls && pickerMode == TrackPickerMode.NONE) {
            if (focusSeekBarOnShow && durationMs > 0L) {
                runCatching { seekBarFocusRequester.requestFocus() }
            } else {
                runCatching { playPauseFocusRequester.requestFocus() }
            }
            focusSeekBarOnShow = false
        } else if (!showControls && pickerMode == TrackPickerMode.NONE) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    fun seekBy(deltaMs: Long) {
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(Long.MAX_VALUE / 2))
        exoPlayer.seekTo(target)
        currentPosMs = target
        val sec = deltaMs / 1000L
        seekToastText = if (sec > 0) "+${sec}s  (${formatMillis(target)})" else "${sec}s  (${formatMillis(target)})"
        lastInteractionTime = System.currentTimeMillis()
    }

    fun stepScrub(direction: Int) {
        if (durationMs <= 0L) return
        val now = System.currentTimeMillis()
        if (!isScrubbing) {
            isScrubbing = true
            scrubPreviewMs = currentPosMs
            scrubStepCount = 1
        } else {
            scrubStepCount = if (now - lastScrubKeyTime < 400L) (scrubStepCount + 1).coerceAtMost(40) else 1
        }
        lastScrubKeyTime = now
        lastInteractionTime = now

        // Adaptive acceleration: 10s -> 30s -> 60s -> 120s for effortless scrubbing across long movies
        val stepMs = when {
            scrubStepCount >= 18 -> 120_000L
            scrubStepCount >= 10 -> 60_000L
            scrubStepCount >= 4 -> 30_000L
            else -> 10_000L
        }
        scrubPreviewMs = (scrubPreviewMs + direction * stepMs).coerceIn(0L, durationMs)
    }

    fun commitScrubNow() {
        if (isScrubbing) {
            exoPlayer.seekTo(scrubPreviewMs)
            currentPosMs = scrubPreviewMs
            isScrubbing = false
            scrubStepCount = 0
            lastInteractionTime = System.currentTimeMillis()
        }
    }

    fun selectAudio(track: SelectableTrack) {
        val grp = track.group ?: return
        val params = trackSelector.buildUponParameters()
            .setOverrideForType(TrackSelectionOverride(grp, listOf(track.trackIndex)))
        if (!track.language.isNullOrBlank()) {
            storage.setPreferredAudioLang(track.language)
        }
        trackSelector.setParameters(params)
        pickerMode = TrackPickerMode.NONE
        lastInteractionTime = System.currentTimeMillis()
    }

    fun selectSubtitle(track: SelectableTrack) {
        val params = trackSelector.buildUponParameters()
        if (track.group == null) {
            params.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            storage.setPreferredSubtitleLang("off")
        } else {
            params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(track.group, listOf(track.trackIndex)))
            if (!track.language.isNullOrBlank()) {
                storage.setPreferredSubtitleLang(track.language)
            }
        }
        trackSelector.setParameters(params)
        pickerMode = TrackPickerMode.NONE
        lastInteractionTime = System.currentTimeMillis()
    }

    BackHandler {
        when {
            pickerMode != TrackPickerMode.NONE -> pickerMode = TrackPickerMode.NONE
            isScrubbing -> {
                isScrubbing = false
                scrubStepCount = 0
            }
            else -> onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode
                lastInteractionTime = System.currentTimeMillis()

                if (pickerMode != TrackPickerMode.NONE) {
                    if (code == KeyEvent.KEYCODE_BACK) {
                        pickerMode = TrackPickerMode.NONE
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                when (code) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        exoPlayer.play()
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        exoPlayer.pause()
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        seekBy(30_000L)
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        seekBy(-30_000L)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!showControls) {
                            focusSeekBarOnShow = true
                            showControls = true
                            stepScrub(1)
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!showControls) {
                            focusSeekBarOnShow = true
                            showControls = true
                            stepScrub(-1)
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!showControls) {
                            showControls = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (!showControls) {
                            focusSeekBarOnShow = true
                            showControls = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!showControls) {
                            focusSeekBarOnShow = false
                            showControls = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        if (request.isAudioOnly) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(BazeColors.AccentDark, BazeColors.Background)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 130.dp)
                ) {
                    if (!request.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = request.imageUrl,
                            contentDescription = request.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                    Text(
                        text = request.title,
                        color = BazeColors.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (request.subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = request.subtitle,
                            color = BazeColors.TextSecondary,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        subtitleView?.setStyle(
                            CaptionStyleCompat(
                                android.graphics.Color.WHITE,
                                android.graphics.Color.argb(170, 0, 0, 0),
                                android.graphics.Color.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                android.graphics.Color.BLACK,
                                null
                            )
                        )
                        subtitleView?.setFractionalTextSize(0.055f)
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isBuffering && errorText == null) {
            CircularProgressIndicator(
                color = BazeColors.Accent,
                strokeWidth = 4.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
            )
        }

        if (seekToastText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = seekToastText ?: "",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (errorText != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(BazeColors.Surface.copy(alpha = 0.95f))
                    .padding(32.dp)
                    .widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Playback Issue",
                    color = BazeColors.Error,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorText ?: "",
                    color = BazeColors.TextPrimary,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                TvActionButton(
                    text = "Back",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onClose
                )
            }
        }

        AnimatedVisibility(
            visible = (showControls || request.isAudioOnly) && errorText == null && pickerMode == TrackPickerMode.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient & Title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 40.dp, vertical = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.title,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (request.subtitle.isNotBlank()) {
                            Text(
                                text = request.subtitle,
                                color = BazeColors.TextSecondary,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (videoQualityLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(BazeColors.SurfaceElevated.copy(alpha = 0.85f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = videoQualityLabel,
                                color = BazeColors.Accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Bottom Controls Bar with Focusable Scrubbable SeekBar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.94f))
                            )
                        )
                        .padding(horizontal = 40.dp, vertical = 26.dp)
                ) {
                    if (durationMs > 0L) {
                        val displayPos = if (isScrubbing) scrubPreviewMs else currentPosMs
                        val deltaSec = if (isScrubbing) (scrubPreviewMs - currentPosMs) / 1000L else 0L
                        TvSeekBar(
                            positionMs = displayPos,
                            durationMs = durationMs,
                            isScrubbing = isScrubbing,
                            deltaSeconds = deltaSec,
                            onStepLeft = { stepScrub(-1) },
                            onStepRight = { stepScrub(1) },
                            onCommit = {
                                if (isScrubbing) {
                                    commitScrubNow()
                                } else {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(seekBarFocusRequester)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvActionButton(
                            text = if (isPlaying) "Pause" else "Play",
                            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                lastInteractionTime = System.currentTimeMillis()
                            },
                            modifier = Modifier.focusRequester(playPauseFocusRequester)
                        )
                        TvActionButton(
                            text = "-15s",
                            icon = Icons.Filled.Replay10,
                            primary = false,
                            onClick = { seekBy(-15_000L) }
                        )
                        TvActionButton(
                            text = "+15s",
                            icon = Icons.Filled.Forward10,
                            primary = false,
                            onClick = { seekBy(15_000L) }
                        )
                        if (audioTracks.size > 1) {
                            TvActionButton(
                                text = "Audio",
                                icon = Icons.Filled.Audiotrack,
                                primary = false,
                                onClick = { pickerMode = TrackPickerMode.AUDIO }
                            )
                        }
                        if (subtitleTracks.size > 1) {
                            TvActionButton(
                                text = "Subtitles",
                                icon = Icons.Filled.Subtitles,
                                primary = false,
                                onClick = { pickerMode = TrackPickerMode.SUBTITLES }
                            )
                        }
                        if (request.nextEpisode != null) {
                            TvActionButton(
                                text = "Next Episode",
                                icon = Icons.Filled.SkipNext,
                                primary = false,
                                onClick = { onSwitchPlayback(request.nextEpisode) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TvActionButton(
                            text = "Exit",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            primary = false,
                            onClick = onClose
                        )
                    }
                }
            }
        }

        // Audio / Subtitle Track Picker Modal
        if (pickerMode != TrackPickerMode.NONE) {
            val isAudio = pickerMode == TrackPickerMode.AUDIO
            val list = if (isAudio) audioTracks else subtitleTracks
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(360.dp)
                        .background(BazeColors.Surface)
                        .padding(28.dp)
                ) {
                    Text(
                        text = if (isAudio) "Audio Track" else "Subtitles",
                        color = BazeColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(list, key = { it.id }) { track ->
                            TvChip(
                                label = if (track.isSelected) "${track.label} (Active)" else track.label,
                                selected = track.isSelected,
                                onClick = {
                                    if (isAudio) selectAudio(track) else selectSubtitle(track)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TvActionButton(
                        text = "Close",
                        primary = false,
                        onClick = { pickerMode = TrackPickerMode.NONE }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSeekBar(
    positionMs: Long,
    durationMs: Long,
    isScrubbing: Boolean,
    deltaSeconds: Long,
    onStepLeft: () -> Unit,
    onStepRight: () -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val trackHeight by animateDpAsState(
        targetValue = if (isFocused || isScrubbing) 10.dp else 6.dp,
        animationSpec = tween(120),
        label = "seekTrackHeight"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isFocused || isScrubbing) 22.dp else 12.dp,
        animationSpec = tween(120),
        label = "seekThumbSize"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isFocused) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .border(
                width = if (isFocused) 1.5.dp else 0.dp,
                color = if (isFocused) BazeColors.FocusBorder.copy(alpha = 0.7f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        onStepLeft()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onStepRight()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        onCommit()
                        true
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCommit
            )
            .focusable(interactionSource = interactionSource)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMillis(positionMs),
                    color = if (isFocused || isScrubbing) BazeColors.Accent else Color.White,
                    fontSize = 15.sp,
                    fontWeight = if (isFocused || isScrubbing) FontWeight.Bold else FontWeight.Medium
                )
                if (isScrubbing && deltaSeconds != 0L) {
                    val sign = if (deltaSeconds > 0) "+" else "-"
                    val abs = kotlin.math.abs(deltaSeconds)
                    val deltaStr = if (abs >= 60) "${abs / 60}m ${abs % 60}s" else "${abs}s"
                    Text(
                        text = "($sign$deltaStr)",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (isFocused) {
                    Text(
                        text = "Hold Left / Right to scrub  •  OK to jump",
                        color = BazeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Text(
                text = formatMillis(durationMs),
                color = BazeColors.TextSecondary,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val totalWidth = maxWidth
            val fillWidth = (totalWidth * fraction).coerceIn(0.dp, totalWidth)
            val thumbOffset = (fillWidth - thumbSize / 2).coerceIn(0.dp, (totalWidth - thumbSize).coerceAtLeast(0.dp))

            // Background track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(trackHeight / 2))
                    .background(Color.White.copy(alpha = 0.28f))
            )
            // Filled progress track
            Box(
                modifier = Modifier
                    .width(fillWidth)
                    .height(trackHeight)
                    .clip(RoundedCornerShape(trackHeight / 2))
                    .background(if (isFocused || isScrubbing) Color.White else BazeColors.Accent)
            )
            // Thumb
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.5.dp, BazeColors.Accent, CircleShape)
            )
        }
    }
}

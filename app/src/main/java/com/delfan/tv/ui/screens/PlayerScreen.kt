package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.KeyEvent
import android.util.Log
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.delfan.tv.AppContainer
import com.delfan.tv.common.formatMillis
import com.delfan.tv.common.isPlayableTrailerUrl
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.domain.model.displayTitle
import com.delfan.tv.player.PlaybackProgress
import com.delfan.tv.player.PlayerControls
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.StreamSource
import com.delfan.tv.ui.components.InfoBadge
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay

private enum class TrackPanel { NONE, SUBTITLES, AUDIO }

@Composable
fun PlayerScreen(
    mediaId: String,
    episodeId: String?,
    container: AppContainer,
    onBack: () -> Unit,
    trailerUrl: String? = null,
) {
    val context = LocalContext.current
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    val trailer = trailerUrl?.takeIf { isPlayableTrailerUrl(it) }
    val mediaState = loadState("player-media-$mediaId-$mode", mode, 0) {
        container.catalogFor(mode).item(mediaId)
    }
    var currentEpisodeId by remember { mutableStateOf(episodeId) }
    val media = (mediaState as? RemoteUiState.Success)?.data
    val showEnglishTitles by container.settings.showEnglishTitles.collectAsStateWithLifecycle()
    LaunchedEffect(media?.id) {
        if (trailer == null) media?.let { container.settings.recordLastViewed(it.id, it.title, it.type, it.posterUrl) }
    }
    val episode = remember(media, currentEpisodeId) {
        media?.seasons?.flatMap { it.episodes }?.firstOrNull { it.id == currentEpisodeId }
    }
    val episodes = remember(media) { media?.seasons?.flatMap { it.episodes }.orEmpty() }
    val currentEpisodeIndex = episodes.indexOfFirst { it.id == currentEpisodeId }
    var selectedQualityId by remember(currentEpisodeId) { mutableStateOf<String?>(null) }
    // Restore the saved position for this exact movie/episode identity.
    var pendingSeekMs by remember(mediaId, currentEpisodeId) {
        mutableStateOf(
            if (trailer != null) {
                0L
            } else {
                PlaybackProgress.resumePosition(
                    container.settings.watchProgress.value,
                    mediaId,
                    currentEpisodeId,
                )
            }
        )
    }
    var qualityPanel by remember { mutableStateOf(false) }
    var sourceResult by remember(mediaId, currentEpisodeId, selectedQualityId, mode) {
        mutableStateOf<Result<StreamSource?>?>(null)
    }
    val source = sourceResult?.getOrNull()
    val title = media?.displayTitle(showEnglishTitles) ?: tr("پخش")
    val subtitle = episode?.let {
        val season = it.id.substringAfter("-s").substringBefore("-").toIntOrNull()?.toLocalizedDigits() ?: ""
        trf("فصل {0} • {1}", season, it.title)
    }
    val subtitleScale by container.settings.subtitleScale.collectAsStateWithLifecycle()
    val qualities = if (trailer != null) emptyList() else episode?.streams ?: media?.streams ?: emptyList()

    LaunchedEffect(mediaId, currentEpisodeId, selectedQualityId, mode, trailer) {
        sourceResult = if (trailer != null) {
            Result.success(StreamSource.Remote(url = trailer, label = tr("تیزر")))
        } else {
            container.streamsFor(mode).resolve(mediaId, currentEpisodeId, selectedQualityId)
        }
    }

    val player = remember(trailer) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
        }
    }
    val playerView = remember {
        PlayerView(context).apply {
            useController = false
            isFocusable = false
            isFocusableInTouchMode = false
            controllerAutoShow = false
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setShutterBackgroundColor(android.graphics.Color.BLACK)
        }
    }

    // Connect the player to the view surface so video frames actually render.
    DisposableEffect(player, playerView) {
        playerView.player = player
        onDispose { playerView.player = null }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsInteraction by remember { mutableStateOf(0) }
    var panel by remember { mutableStateOf(TrackPanel.NONE) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var tracks by remember { mutableStateOf<Tracks?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var ended by remember { mutableStateOf(false) }
    val playFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }
    val activity = remember(context) { context.findActivity() }

    val latestMedia by rememberUpdatedState(media)
    val latestTitle by rememberUpdatedState(title)
    val latestSubtitle by rememberUpdatedState(subtitle)
    val latestEpisodeId by rememberUpdatedState(currentEpisodeId)
    val latestTrailer by rememberUpdatedState(trailer)

    // Persists the real player position. Completed titles remove their saved
    // progress instead of leaving a stale Resume entry.
    fun persistProgress() {
        val currentMedia = latestMedia ?: return
        if (latestTrailer != null) return
        val duration = runCatching { player.duration }.getOrDefault(0L)
        if (duration <= 0L) return
        val position = PlaybackProgress.clampPosition(
            runCatching { player.currentPosition }.getOrDefault(0L),
            duration,
        )
        val epId = latestEpisodeId
        if (PlaybackProgress.isCompleted(position, duration)) {
            if (position > 0L) container.settings.removeProgress(currentMedia.id, epId)
            return
        }
        if (PlaybackProgress.isResumable(position, duration)) {
            container.settings.saveProgress(
                WatchProgress(
                    mediaId = currentMedia.id,
                    episodeId = epId,
                    positionMs = position,
                    durationMs = duration,
                    title = latestTitle,
                    subtitle = latestSubtitle,
                )
            )
        }
    }

    fun leavePlayer() {
        persistProgress()
        onBack()
    }

    // Prepare the media source once resolution finishes. The intermediate
    // play.php URL is handed to Media3 so it can follow the server redirect.
    LaunchedEffect(source, sourceResult) {
        val result = sourceResult ?: return@LaunchedEffect
        if (result.isFailure) {
            playbackError = result.exceptionOrNull()?.message?.let { tr(it) } ?: tr("پخش این عنوان در دسترس نیست.")
            return@LaunchedEffect
        }
        playbackError = null
        when (source) {
            is StreamSource.DemoAsset -> {
                player.setMediaItem(MediaItem.fromUri("asset:///${source.assetPath}"))
                player.prepare()
                if (pendingSeekMs > 0) player.seekTo(pendingSeekMs)
            }
            is StreamSource.Remote -> {
                Log.d("DelfanPlayer", "Preparing remote stream: ${source.url.substringBefore('?')} (quality=${source.label})")
                val builder = MediaItem.Builder().setUri(source.url)
                val subtitle = source.subtitleUrl
                if (!subtitle.isNullOrBlank() && (subtitle.startsWith("http://") || subtitle.startsWith("https://"))) {
                    builder.setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle))
                                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                                .setLanguage("fa")
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build()
                        )
                    )
                }
                player.setMediaItem(builder.build())
                player.prepare()
                if (pendingSeekMs > 0) {
                    player.seekTo(pendingSeekMs)
                }
            }
            null -> playbackError = tr("برای این عنوان، منبع پخش معتبری تنظیم نشده است.")
        }
    }

    // Player events.
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) persistProgress()
            }

            override fun onTracksChanged(currentTracks: Tracks) {
                tracks = currentTracks
            }

            override fun onPlaybackStateChanged(state: Int) {
                ended = state == Player.STATE_ENDED
                if (state == Player.STATE_ENDED && latestTrailer == null) {
                    latestMedia?.let { container.settings.removeProgress(it.id, latestEpisodeId) }
                    pendingSeekMs = 0
                }
                if (state == Player.STATE_READY && pendingSeekMs > 0) {
                    val dur = runCatching { player.duration }.getOrDefault(0L)
                    val target = if (dur > 0L) {
                        val clamped = PlaybackProgress.clampPosition(pendingSeekMs, dur)
                        if (PlaybackProgress.isCompleted(clamped, dur)) 0L else clamped
                    } else {
                        pendingSeekMs
                    }
                    player.seekTo(target)
                    pendingSeekMs = 0
                }
            }

            override fun onRenderedFirstFrame() {
                Log.d("DelfanPlayer", "First video frame rendered")
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                Log.d("DelfanPlayer", "Video size: ${videoSize.width}x${videoSize.height}")
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.e("DelfanPlayer", "Playback error: ${error.errorCodeName}", error)
                playbackError = trf("پخش ناموفق بود: {0}", error.errorCodeName)
            }
        }
        player.addListener(listener)
        onDispose {
            persistProgress()
            player.removeListener(listener)
            player.release()
        }
    }

    // Periodic save while playing, plus save on pause and on leaving the player.
    LaunchedEffect(player, media?.id, currentEpisodeId, trailer) {
        while (true) {
            if (trailer == null && runCatching { player.isPlaying }.getOrDefault(false)) {
                persistProgress()
            }
            delay(5_000L)
        }
    }

    // Show controls and focus the primary button whenever they appear.
    // When controls are hidden, move focus to the (invisible) root so the
    // screen keeps receiving remote key events and can re-show the controls.
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            runCatching { playFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }

    // Auto-hide controls after a period of inactivity while playing.
    // While paused the controls stay visible so the user can resume playback.
    LaunchedEffect(controlsVisible, panel, isPlaying, controlsInteraction) {
        if (PlayerControls.shouldAutoHide(controlsVisible, panel != TrackPanel.NONE, isPlaying)) {
            delay(PlayerControls.AUTO_HIDE_PLAYING_MS)
            controlsVisible = false
        }
    }

    // Poll playback position for the progress bar.
    LaunchedEffect(player, controlsVisible) {
        while (true) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(0L)
            durationMs = runCatching { player.duration }.getOrDefault(0L).coerceAtLeast(0L)
            delay(if (controlsVisible) 250L else 1000L)
        }
    }

    // Keep the TV screen on while playing and apply subtitle size.
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(subtitleScale, playerView) {
        playerView.subtitleView?.setFixedTextSize(
            android.util.TypedValue.COMPLEX_UNIT_SP,
            20f * subtitleScale,
        )
    }
    LaunchedEffect(player, panel) {
        if (panel != TrackPanel.NONE) {
            tracks = player.currentTracks
        }
    }

    BackHandler {
        when {
            panel != TrackPanel.NONE -> panel = TrackPanel.NONE
            controlsVisible -> controlsVisible = false
            else -> leavePlayer()
        }
    }

    fun showControls() {
        controlsVisible = true
        controlsInteraction++
    }

    fun seekBy(deltaMs: Long, showControlsAfter: Boolean = true) {
        val dur = runCatching { player.duration }.getOrDefault(0L).let { if (it > 0L) it else durationMs }
        val target = PlayerControls.seekTarget(player.currentPosition, deltaMs, dur)
        player.seekTo(target)
        if (showControlsAfter) showControls()
    }

    fun togglePlay() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
        showControls()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocus)
            .focusable()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val key = when (code) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> PlayerControls.Key.LEFT
                    KeyEvent.KEYCODE_DPAD_RIGHT -> PlayerControls.Key.RIGHT
                    KeyEvent.KEYCODE_DPAD_CENTER -> PlayerControls.Key.CENTER
                    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> PlayerControls.Key.ENTER
                    KeyEvent.KEYCODE_DPAD_UP -> PlayerControls.Key.UP
                    KeyEvent.KEYCODE_DPAD_DOWN -> PlayerControls.Key.DOWN
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> PlayerControls.Key.MEDIA_PLAY_PAUSE
                    KeyEvent.KEYCODE_MEDIA_REWIND -> PlayerControls.Key.MEDIA_REWIND
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> PlayerControls.Key.MEDIA_FAST_FORWARD
                    else -> PlayerControls.Key.OTHER
                }
                when (val action = PlayerControls.handleKey(key, controlsVisible)) {
                    is PlayerControls.Action.TogglePlay -> {
                        if (action.showControls) showControls()
                        togglePlay()
                        true
                    }
                    is PlayerControls.Action.Seek -> {
                        seekBy(action.deltaMs, action.showControls)
                        true
                    }
                    PlayerControls.Action.ShowControls -> {
                        showControls()
                        true
                    }
                    PlayerControls.Action.PassThrough -> false
                }
            },
    ) {
        AndroidView(
            factory = { playerView },
            modifier = Modifier.fillMaxSize(),
        )

        if (controlsVisible) {
            // Top and bottom scrims keep the white text readable over video.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.75f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f),
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (trailer != null) trf("تیزر — {0}", title) else title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    if (trailer == null && subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    when {
                        trailer != null -> InfoBadge(text = tr("در حال پخش تیزر"), color = DelfanPalette.Good)
                        source is StreamSource.Remote -> InfoBadge(
                            text = trf("پخش از سرور دلفان — {0}", tr(source.label)),
                            color = DelfanPalette.Good,
                        )
                        source is StreamSource.DemoAsset -> InfoBadge(
                            text = tr("پخش آزمایشی — ویدیوی نمونه"),
                            color = Color(0xFFFFB74D),
                        )
                        else -> InfoBadge(text = tr("در حال آماده‌سازی پخش"), color = Color(0xFFFFB74D))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (playbackError != null) {
                        Text(
                            text = tr(playbackError!!),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFF8A80),
                        )
                    }
                    if (ended) {
                        Text(
                            text = if (source is StreamSource.DemoAsset) {
                                tr("پخش ویدیوی نمونه به پایان رسید.")
                            } else {
                                tr("پخش به پایان رسید.")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                    // Focusable seek bar: D-pad left/right seeks by 10s.
                    // The bar is forced LTR so it always fills left-to-right
                    // regardless of the app's RTL interface language.
                    val fraction = if (durationMs > 0) {
                        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    } else 0f
                    val seekFocus = remember { FocusRequester() }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .focusRequester(seekFocus)
                                .focusable()
                                .onPreviewKeyEvent { ev ->
                                    if (ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                                    when (ev.nativeKeyEvent.keyCode) {
                                        KeyEvent.KEYCODE_DPAD_LEFT -> { seekBy(-10_000L); true }
                                        KeyEvent.KEYCODE_DPAD_RIGHT -> { seekBy(10_000L); true }
                                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> { togglePlay(); true }
                                        else -> false
                                    }
                                }
                                .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(50)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(16.dp)
                                    .background(Color(0xFF4BC6FD), RoundedCornerShape(50)),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatMillis(positionMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                            Text(
                                text = formatMillis(durationMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvButton(
                            text = if (isPlaying) tr("توقف") else tr("پخش"),
                            onClick = { togglePlay() },
                            style = TvButtonStyle.Primary,
                            icon = Icons.Filled.PlayArrow,
                            focusRequester = playFocus,
                        )
                        TvButton(text = tr("− ۱۰ ثانیه"), onClick = { seekBy(-10_000L) })
                        TvButton(text = tr("+ ۱۰ ثانیه"), onClick = { seekBy(10_000L) })
                        TvButton(
                            text = tr("زیرنویس"),
                            onClick = { panel = TrackPanel.SUBTITLES },
                        )
                        TvButton(
                            text = tr("صدا"),
                            onClick = { panel = TrackPanel.AUDIO },
                        )
                        if (trailer == null) {
                            TvButton(
                                text = tr("کیفیت"),
                                onClick = { qualityPanel = true },
                            )
                        }
                        if (trailer == null && currentEpisodeIndex > 0) {
                            TvButton(
                                text = tr("قسمت قبلی"),
                                onClick = {
                                    persistProgress()
                                    selectedQualityId = null
                                    currentEpisodeId = episodes[currentEpisodeIndex - 1].id
                                },
                            )
                        }
                        if (trailer == null && currentEpisodeIndex >= 0 && currentEpisodeIndex < episodes.lastIndex) {
                            TvButton(
                                text = tr("قسمت بعدی"),
                                onClick = {
                                    persistProgress()
                                    selectedQualityId = null
                                    currentEpisodeId = episodes[currentEpisodeIndex + 1].id
                                },
                            )
                        }
                        TvButton(
                            text = tr("بازگشت"),
                            onClick = { leavePlayer() },
                            style = TvButtonStyle.Ghost,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                        )
                    }
                }
            }
        }

        if (panel != TrackPanel.NONE) {
            TrackOverlay(
                panel = panel,
                tracks = tracks ?: player.currentTracks,
                isSample = mode == DataMode.SAMPLE,
                onDismiss = { panel = TrackPanel.NONE },
                onSelect = { group, index ->
                    val builder = player.trackSelectionParameters.buildUpon()
                    if (group == null) {
                        builder.setTrackTypeDisabled(
                            if (panel == TrackPanel.SUBTITLES) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO,
                            true,
                        )
                    } else if (index != null) {
                        builder.setOverrideForType(TrackSelectionOverride(group, index))
                    }
                    player.trackSelectionParameters = builder.build()
                    panel = TrackPanel.NONE
                    showControls()
                },
            )
        }

        if (qualityPanel && trailer == null) {
            QualityOverlay(
                qualities = qualities,
                selectedQualityId = selectedQualityId,
                onDismiss = { qualityPanel = false },
                onSelect = { stream ->
                    pendingSeekMs = player.currentPosition
                    selectedQualityId = stream.id
                    qualityPanel = false
                    showControls()
                },
            )
        }
    }
}

@Composable
private fun TrackOverlay(
    panel: TrackPanel,
    tracks: Tracks,
    isSample: Boolean,
    onDismiss: () -> Unit,
    onSelect: (androidx.media3.common.TrackGroup?, Int?) -> Unit,
) {
    val trackType = if (panel == TrackPanel.SUBTITLES) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
    val groups = tracks.groups.filter { it.type == trackType && it.length > 0 }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 48.dp, vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131C2B), RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (panel == TrackPanel.SUBTITLES) tr("انتخاب زیرنویس") else tr("انتخاب صدا"),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            if (groups.isEmpty()) {
                Text(
                    text = if (isSample) {
                        tr("برای این ویدیوی نمونه گزینه دیگری موجود نیست.")
                    } else {
                        tr("این رسانه مسیر صوتی یا زیرنویس جداگانه‌ای گزارش نکرده است.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFA9B6C9),
                )
            } else {
                groups.forEach { group ->
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val label = format.label ?: format.language ?: trf("گزینه {0}", (i + 1).toLocalizedDigits())
                        val selected = group.isTrackSelected(i)
                        TvButton(
                            text = (if (selected) "✓ " else "") + label,
                            onClick = { onSelect(group.mediaTrackGroup, i) },
                            style = if (selected) TvButtonStyle.Primary else TvButtonStyle.Secondary,
                        )
                    }
                }
                TvButton(text = tr("خاموش"), onClick = { onSelect(null, null) })
            }
            Spacer(Modifier.height(4.dp))
            TvButton(text = tr("بستن"), onClick = onDismiss, style = TvButtonStyle.Ghost)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun QualityOverlay(
    qualities: List<com.delfan.tv.domain.model.StreamOption>,
    selectedQualityId: String?,
    onDismiss: () -> Unit,
    onSelect: (com.delfan.tv.domain.model.StreamOption) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 48.dp, vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131C2B), RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = tr("انتخاب کیفیت"),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            if (qualities.isEmpty()) {
                Text(
                    text = tr("کیفیتی برای این عنوان گزارش نشده است."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFA9B6C9),
                )
            } else {
                qualities.forEach { stream ->
                    val selected = stream.id == selectedQualityId || (!stream.playAllowed.not() && selectedQualityId == null && stream.playAllowed)
                    TvButton(
                        text = (if (selected) "✓ " else "") + stream.name +
                            (stream.videoSize?.let { " — $it" } ?: ""),
                        onClick = { if (stream.playAllowed) onSelect(stream) },
                        style = if (selected) TvButtonStyle.Primary else TvButtonStyle.Secondary,
                        enabled = stream.playAllowed,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            TvButton(text = tr("بستن"), onClick = onDismiss, style = TvButtonStyle.Ghost)
        }
    }
}

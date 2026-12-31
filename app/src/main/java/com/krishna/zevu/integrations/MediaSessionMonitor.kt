package com.krishna.zevu.integrations

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.AppIconCache
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.MediaCustomControl
import com.krishna.zevu.core.PaletteExtractor
import com.krishna.zevu.permissions.PermissionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaDiagnostics(
    val permissionGranted: Boolean = false,
    val listenerRegistered: Boolean = false,
    val activeSessionCount: Int = 0,
    val tokenFallbackCount: Int = 0,
    val boundPackage: String = "None",
    val boundAppName: String = "None",
    val sourceMethod: String = "None",
    val playbackStateLabel: String = "Idle",
    val trackTitle: String = "—",
    val artistName: String = "—",
    val hasArtwork: Boolean = false,
    val canSeek: Boolean = false,
    val customActionCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
    val lastError: String = "None"
)

private data class SessionFallback(
    val title: String? = null,
    val artist: String? = null,
    val artwork: Bitmap? = null
)

/**
 * Monitors active Android MediaSessions across Spotify, YouTube Music, browsers,
 * and any compatible player.
 *
 * v1.2.0 reliability fixes (preserving working playback detection & controls):
 * - Session-scoped fallback map (`sessionFallbacks[pkg]`) so switching players never leaks stale data.
 * - Clean stale event removal when a media notification is removed or session disconnects.
 * - Dominant artwork color extraction via `PaletteExtractor` for ambient music glow.
 * - Real app icon attached via `AppIconCache`.
 */
object MediaSessionMonitor {
    private const val TAG = "ZevuMediaMonitor"
    const val MEDIA_EVENT_ID = "zevu_active_media"

    private var appContext: Context? = null
    private var sessionManager: MediaSessionManager? = null
    private var audioManager: AudioManager? = null
    private var activeController: MediaController? = null
    private var audioCallbackRegistered = false
    private val sessionFallbacks = HashMap<String, SessionFallback>()
    private const val AUDIO_FALLBACK_ID = "zevu_audio_playback_fallback"
    private var lastSourceMethod: String = "None"
    private var tokenFallbackHits: Int = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val artworkCache = LruCache<String, Bitmap>(10)
    private val paletteCache = LruCache<String, Long>(10)
    private var isStarted = false

    private val _diagnostics = MutableStateFlow(MediaDiagnostics())
    val diagnostics: StateFlow<MediaDiagnostics> = _diagnostics.asStateFlow()

    private val progressRunnable = object : Runnable {
        override fun run() {
            val ctrl = activeController ?: return
            val ps = ctrl.playbackState ?: return
            if (!isActivelyMoving(ps.state)) return
            val elapsed = SystemClock.elapsedRealtime() - ps.lastPositionUpdateTime
            val pos = (ps.position + (elapsed * ps.playbackSpeed).toLong()).coerceAtLeast(0L)
            val dur = ctrl.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            val progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else null
            EventHub.updateInPlace(MEDIA_EVENT_ID) {
                it.copy(positionMs = pos, durationMs = dur, progress = progress, isPlaying = true)
            }
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        val list = controllers.orEmpty()
        Log.d(TAG, "onActiveSessionsChanged: ${list.size} sessions")
        updateDiagnostics { copy(activeSessionCount = list.size, lastError = "None") }
        if (list.isNotEmpty()) {
            pickActiveController(list, source = "MediaSessionManager")
        } else {
            detachController()
            EventHub.setMediaActive(false)
            EventHub.remove(MEDIA_EVENT_ID)
            updateDiagnostics {
                copy(boundPackage = "None", boundAppName = "None", playbackStateLabel = "Idle")
            }
        }
    }

    private val audioPlaybackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val activeMediaAudio = configs.orEmpty().any {
                it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA
            }
            if (activeMediaAudio) {
                // Immediately check for newly created sessions without polling or manual buttons
                if (activeController == null) {
                    rebind()
                }
                // Honest limited fallback indicator ONLY when no controllable MediaSession exists
                if (activeController == null && ZevuApp.instance.preferences.current().enableMusic) {
                    EventHub.post(
                        IslandEvent(
                            id = AUDIO_FALLBACK_ID,
                            dedupKey = AUDIO_FALLBACK_ID,
                            type = EventType.MEDIA,
                            title = "Audio Playing",
                            subtitle = "No session controls exposed",
                            appName = "Audio",
                            accentHex = 0xFF9164FF,
                            isPlaying = true,
                            ttlMs = 30_000L
                        ),
                        prioritizeMediaOverNotifications = ZevuApp.instance.preferences.current().prioritizeMediaOverNotifications
                    )
                }
            } else {
                EventHub.remove(AUDIO_FALLBACK_ID)
            }
        }
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishFromController()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishFromController()
        override fun onSessionDestroyed() {
            val deadPkg = activeController?.packageName
            if (deadPkg != null) sessionFallbacks.remove(deadPkg)
            Log.d(TAG, "Active MediaController destroyed ($deadPkg)")
            detachController()
            EventHub.setMediaActive(false)
            EventHub.remove(MEDIA_EVENT_ID)
            rebind()
        }
    }

    fun start(context: Context) {
        appContext = context.applicationContext
        registerAudioPlaybackCallback(context)
        val granted = PermissionManager.isNotificationListenerEnabled(context)
        updateDiagnostics { copy(permissionGranted = granted) }
        if (!granted) {
            updateDiagnostics {
                copy(listenerRegistered = false, lastError = "Notification & Media Access not granted")
            }
            return
        }
        if (isStarted) {
            rebind()
            return
        }
        sessionManager = context.getSystemService(MediaSessionManager::class.java)
        val listenerComponent = ComponentName(context, ZevuNotificationListener::class.java)
        try {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, mainHandler)
            isStarted = true
            val list = sessionManager?.getActiveSessions(listenerComponent).orEmpty()
            updateDiagnostics {
                copy(listenerRegistered = true, activeSessionCount = list.size, lastError = "None")
            }
            if (list.isNotEmpty()) {
                pickActiveController(list, source = "MediaSessionManager")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to bind MediaSessionManager: ${t.message}")
            updateDiagnostics {
                copy(
                    listenerRegistered = false,
                    lastError = "${t.javaClass.simpleName}: ${t.message ?: "Unknown error"}"
                )
            }
        }
    }

    fun rebind() {
        val ctx = appContext ?: return
        val granted = PermissionManager.isNotificationListenerEnabled(ctx)
        updateDiagnostics { copy(permissionGranted = granted) }
        if (!granted) return
        val sm = sessionManager ?: ctx.getSystemService(MediaSessionManager::class.java).also { sessionManager = it }
        val cn = ComponentName(ctx, ZevuNotificationListener::class.java)
        try {
            if (!isStarted) {
                sm?.addOnActiveSessionsChangedListener(sessionsListener, cn, mainHandler)
                isStarted = true
            }
            val list = sm?.getActiveSessions(cn).orEmpty()
            updateDiagnostics {
                copy(
                    listenerRegistered = true,
                    activeSessionCount = list.size,
                    lastError = if (list.isEmpty() && activeController == null) "No active media sessions reported" else "None"
                )
            }
            if (list.isNotEmpty()) {
                pickActiveController(list, source = "MediaSessionManager")
            } else if (activeController != null) {
                publishFromController()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "rebind failed: ${t.message}")
            updateDiagnostics {
                copy(lastError = "${t.javaClass.simpleName}: ${t.message ?: "Rebind error"}")
            }
        }
    }

    /**
     * Attaches a `MediaController` directly from a `MediaStyle` notification token
     * and stores fallback metadata **per package** (never leaking stale data across players).
     */
    fun attachFromNotificationToken(
        context: Context,
        sourcePackage: String,
        token: MediaSession.Token?,
        notifTitle: String?,
        notifArtist: String?,
        notifArt: Bitmap?
    ) {
        appContext = context.applicationContext
        if (sourcePackage.isNotBlank()) {
            val prev = sessionFallbacks[sourcePackage]
            sessionFallbacks[sourcePackage] = SessionFallback(
                title = notifTitle?.takeIf { it.isNotBlank() } ?: prev?.title,
                artist = notifArtist?.takeIf { it.isNotBlank() } ?: prev?.artist,
                artwork = notifArt ?: prev?.artwork
            )
        }

        if (token == null) {
            rebind()
            return
        }

        try {
            val ctrl = MediaController(context.applicationContext, token)
            tokenFallbackHits++
            lastSourceMethod = "EXTRA_MEDIA_SESSION Token"
            updateDiagnostics { copy(tokenFallbackCount = tokenFallbackHits, lastError = "None") }
            if (activeController?.sessionToken == ctrl.sessionToken) {
                publishFromController()
                return
            }
            val currentPlaying = isPlayableActive(activeController?.playbackState?.state)
            val newPlaying = isPlayableActive(ctrl.playbackState?.state)
            if (currentPlaying && !newPlaying) return

            detachController()
            activeController = ctrl
            ctrl.registerCallback(controllerCallback, mainHandler)
            publishFromController()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed attaching MediaController from token: ${t.message}")
            updateDiagnostics {
                copy(lastError = "Token bind failed: ${t.message ?: t.javaClass.simpleName}")
            }
            rebind()
        }
    }

    /** Called when a media notification is removed from Android's shade. */
    fun onMediaNotificationRemoved(pkg: String) {
        sessionFallbacks.remove(pkg)
        if (activeController?.packageName == pkg) {
            val state = activeController?.playbackState?.state
            if (!isActivelyMoving(state)) {
                detachController()
                EventHub.setMediaActive(false)
                EventHub.remove(MEDIA_EVENT_ID)
                updateDiagnostics {
                    copy(boundPackage = "None", boundAppName = "None", playbackStateLabel = "Idle")
                }
            }
        }
    }

    private fun registerAudioPlaybackCallback(context: Context) {
        if (audioCallbackRegistered) return
        runCatching {
            audioManager = context.getSystemService(AudioManager::class.java)
            audioManager?.registerAudioPlaybackCallback(audioPlaybackCallback, mainHandler)
            audioCallbackRegistered = true
        }
    }

    fun stop() {
        mainHandler.removeCallbacks(progressRunnable)
        detachController()
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        if (audioCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioPlaybackCallback(audioPlaybackCallback) }
            audioCallbackRegistered = false
        }
        isStarted = false
        sessionFallbacks.clear()
        EventHub.setMediaActive(false)
        EventHub.remove(MEDIA_EVENT_ID)
        EventHub.remove(AUDIO_FALLBACK_ID)
        updateDiagnostics {
            copy(
                listenerRegistered = false,
                activeSessionCount = 0,
                boundPackage = "None",
                boundAppName = "None",
                playbackStateLabel = "Stopped"
            )
        }
    }

    fun playPause() {
        val ctrl = activeController ?: return
        val state = ctrl.playbackState?.state
        runCatching {
            if (isActivelyMoving(state)) ctrl.transportControls.pause()
            else ctrl.transportControls.play()
        }
    }

    fun skipNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun seekTo(positionMs: Long) {
        runCatching { activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    fun sendCustomAction(actionKey: String) {
        runCatching { activeController?.transportControls?.sendCustomAction(actionKey, null) }
    }

    fun openActiveMediaApp(context: Context): Boolean {
        val pkg = activeController?.packageName ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    private fun pickActiveController(controllers: List<MediaController>, source: String) {
        if (controllers.isEmpty()) {
            detachController()
            EventHub.setMediaActive(false)
            EventHub.remove(MEDIA_EVENT_ID)
            return
        }
        val preferred = controllers.firstOrNull { isActivelyMoving(it.playbackState?.state) }
            ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_BUFFERING }
            ?: controllers.first()

        lastSourceMethod = source
        if (activeController?.sessionToken == preferred.sessionToken) {
            publishFromController()
            return
        }
        detachController()
        activeController = preferred
        preferred.registerCallback(controllerCallback, mainHandler)
        publishFromController()
    }

    private fun detachController() {
        mainHandler.removeCallbacks(progressRunnable)
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
    }

    private fun publishFromController() {
        val ctx = appContext ?: return
        val ctrl = activeController ?: return
        val cfg = ZevuApp.instance.preferences.current()
        if (!cfg.enableMusic) {
            mainHandler.removeCallbacks(progressRunnable)
            EventHub.setMediaActive(false)
            EventHub.remove(MEDIA_EVENT_ID)
            updateDiagnostics { copy(playbackStateLabel = "Disabled in Features") }
            return
        }

        val state = ctrl.playbackState
        val stateCode = state?.state ?: PlaybackState.STATE_NONE
        val playing = isActivelyMoving(stateCode)
        val paused = stateCode == PlaybackState.STATE_PAUSED
        val buffering = stateCode == PlaybackState.STATE_BUFFERING || stateCode == PlaybackState.STATE_CONNECTING
        val stateLabel = playbackStateName(stateCode)

        val pkg = ctrl.packageName
        val fb = sessionFallbacks[pkg]
        val meta = ctrl.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: fb?.title?.takeIf { it.isNotBlank() }
            ?: "Playing Media"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?.takeIf { it.isNotBlank() }
            ?: fb?.artist?.takeIf { it.isNotBlank() }
            ?: resolveAppName(ctx, pkg)

        val appName = resolveAppName(ctx, pkg)
        val actionsMask = state?.actions ?: 0L
        val canSeek = (actionsMask and PlaybackState.ACTION_SEEK_TO) != 0L
        val customActions = state?.customActions.orEmpty()
        val shuffleCtrl = customActions.firstOrNull {
            val a = "${it.action} ${it.name}".lowercase()
            a.contains("shuffle")
        }?.let { MediaCustomControl(it.name.toString(), it.action, isShuffle = true) }
        val repeatCtrl = customActions.firstOrNull {
            val a = "${it.action} ${it.name}".lowercase()
            a.contains("repeat") || a.contains("loop")
        }?.let { MediaCustomControl(it.name.toString(), it.action, isRepeat = true) }

        val durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val posMs = state?.position?.coerceAtLeast(0L) ?: 0L
        val progress = if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else null

        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: fb?.artwork
        val artKey = "$pkg:$title:$artist"
        val cachedArt = artworkCache.get(artKey) ?: rawArt?.let { bmp ->
            scaleDown(bmp, 256).also { artworkCache.put(artKey, it) }
        }
        val dominantAccent = paletteCache.get(artKey) ?: PaletteExtractor.extractAccentHex(cachedArt, 0xFFA78BFAL).also {
            paletteCache.put(artKey, it)
        }
        val appIcon = AppIconCache.getAppIcon(ctx, pkg, 72)

        updateDiagnostics {
            copy(
                boundPackage = pkg,
                boundAppName = appName,
                sourceMethod = lastSourceMethod,
                playbackStateLabel = stateLabel,
                trackTitle = title,
                artistName = artist,
                hasArtwork = cachedArt != null,
                canSeek = canSeek || durationMs > 0L,
                customActionCount = customActions.size,
                lastUpdatedMs = System.currentTimeMillis(),
                lastError = "None"
            )
        }

        if (stateCode == PlaybackState.STATE_STOPPED || stateCode == PlaybackState.STATE_NONE) {
            mainHandler.removeCallbacks(progressRunnable)
            if (stateCode == PlaybackState.STATE_STOPPED) {
                EventHub.setMediaActive(false)
                EventHub.remove(MEDIA_EVENT_ID)
            }
            return
        }
        if (!playing && !paused && !buffering) {
            mainHandler.removeCallbacks(progressRunnable)
            return
        }

        EventHub.remove(AUDIO_FALLBACK_ID)
        EventHub.setMediaActive(playing || paused || buffering)
        EventHub.post(
            IslandEvent(
                id = MEDIA_EVENT_ID,
                dedupKey = MEDIA_EVENT_ID,
                type = EventType.MEDIA,
                title = title,
                subtitle = artist,
                appName = appName,
                packageName = pkg,
                accentHex = dominantAccent,
                dominantColorHex = dominantAccent,
                progress = progress,
                isPlaying = playing,
                positionMs = posMs,
                durationMs = durationMs,
                canSeek = canSeek || durationMs > 0L,
                shuffleAction = shuffleCtrl,
                repeatAction = repeatCtrl,
                artwork = cachedArt,
                appIcon = appIcon,
                contentIntent = ctrl.sessionActivity,
                ttlMs = if (paused) 180_000L else 0L
            ),
            prioritizeMediaOverNotifications = cfg.prioritizeMediaOverNotifications
        )

        mainHandler.removeCallbacks(progressRunnable)
        if (playing) {
            mainHandler.postDelayed(progressRunnable, 1000L)
        }
    }

    private fun isActivelyMoving(state: Int?): Boolean =
        state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_FAST_FORWARDING ||
            state == PlaybackState.STATE_REWINDING

    private fun isPlayableActive(state: Int?): Boolean =
        isActivelyMoving(state) || state == PlaybackState.STATE_BUFFERING

    private fun playbackStateName(state: Int): String = when (state) {
        PlaybackState.STATE_PLAYING -> "Playing"
        PlaybackState.STATE_PAUSED -> "Paused"
        PlaybackState.STATE_BUFFERING -> "Buffering"
        PlaybackState.STATE_CONNECTING -> "Connecting"
        PlaybackState.STATE_STOPPED -> "Stopped"
        PlaybackState.STATE_SKIPPING_TO_NEXT -> "Skipping Next"
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> "Skipping Previous"
        PlaybackState.STATE_FAST_FORWARDING -> "Fast Forward"
        PlaybackState.STATE_REWINDING -> "Rewinding"
        PlaybackState.STATE_ERROR -> "Error"
        else -> "Idle ($state)"
    }

    private fun updateDiagnostics(block: MediaDiagnostics.() -> MediaDiagnostics) {
        _diagnostics.value = _diagnostics.value.block()
    }

    private fun scaleDown(src: Bitmap, maxPx: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxPx || maxSide <= 0) return src
        val ratio = maxPx.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun resolveAppName(context: Context, pkg: String): String {
        return runCatching {
            val ai = context.packageManager.getApplicationInfo(pkg, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }
}

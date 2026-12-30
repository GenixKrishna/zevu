package com.krishna.zevu.integrations

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.permissions.PermissionManager

/**
 * Monitors active Android MediaSessions (Spotify, YouTube Music, and any compatible player).
 * Uses strictly real session metadata and artwork with LRU caching scaled down for low RAM usage.
 */
object MediaSessionMonitor {
    const val MEDIA_EVENT_ID = "zevu_active_media"

    private var appContext: Context? = null
    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val artworkCache = LruCache<String, Bitmap>(6)
    private var isStarted = false

    private val progressRunnable = object : Runnable {
        override fun run() {
            val ctrl = activeController ?: return
            val ps = ctrl.playbackState ?: return
            if (ps.state != PlaybackState.STATE_PLAYING) return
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
        pickActiveController(controllers.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishFromController()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishFromController()
        override fun onSessionDestroyed() {
            detachController()
            rebind()
        }
    }

    fun start(context: Context) {
        appContext = context.applicationContext
        if (!PermissionManager.isNotificationListenerEnabled(context)) return
        if (isStarted) {
            rebind()
            return
        }
        sessionManager = context.getSystemService(MediaSessionManager::class.java)
        val listenerComponent = ComponentName(context, ZevuNotificationListener::class.java)
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, mainHandler)
            isStarted = true
            val list = sessionManager?.getActiveSessions(listenerComponent).orEmpty()
            pickActiveController(list)
        }
    }

    fun rebind() {
        val ctx = appContext ?: return
        if (!PermissionManager.isNotificationListenerEnabled(ctx)) return
        val sm = sessionManager ?: ctx.getSystemService(MediaSessionManager::class.java).also { sessionManager = it }
        val cn = ComponentName(ctx, ZevuNotificationListener::class.java)
        runCatching {
            val list = sm?.getActiveSessions(cn).orEmpty()
            pickActiveController(list)
        }
    }

    fun stop() {
        mainHandler.removeCallbacks(progressRunnable)
        detachController()
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        isStarted = false
        EventHub.setMediaActive(false)
        EventHub.remove(MEDIA_EVENT_ID)
    }

    fun playPause() {
        val ctrl = activeController ?: return
        val state = ctrl.playbackState?.state
        if (state == PlaybackState.STATE_PLAYING) {
            ctrl.transportControls.pause()
        } else {
            ctrl.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun openActiveMediaApp(context: Context): Boolean {
        val pkg = activeController?.packageName ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    private fun pickActiveController(controllers: List<MediaController>) {
        if (controllers.isEmpty()) {
            detachController()
            EventHub.setMediaActive(false)
            EventHub.remove(MEDIA_EVENT_ID)
            return
        }
        val preferred = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED
        } ?: controllers.first()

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
        activeController?.unregisterCallback(controllerCallback)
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
            return
        }

        val state = ctrl.playbackState
        val playing = state?.state == PlaybackState.STATE_PLAYING
        val paused = state?.state == PlaybackState.STATE_PAUSED
        val buffering = state?.state == PlaybackState.STATE_BUFFERING
        if (!playing && !paused && !buffering) {
            mainHandler.removeCallbacks(progressRunnable)
            EventHub.setMediaActive(false)
            EventHub.remove(MEDIA_EVENT_ID)
            return
        }

        val meta = ctrl.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: "Playing Media"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: resolveAppName(ctx, ctrl.packageName)
        val durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val posMs = state?.position?.coerceAtLeast(0L) ?: 0L
        val progress = if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else null

        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artKey = "${ctrl.packageName}:$title:$artist"
        val cachedArt = artworkCache.get(artKey) ?: rawArt?.let { bmp ->
            scaleDown(bmp, 192).also { artworkCache.put(artKey, it) }
        }

        EventHub.setMediaActive(playing || paused)
        EventHub.post(
            IslandEvent(
                id = MEDIA_EVENT_ID,
                dedupKey = MEDIA_EVENT_ID,
                type = EventType.MEDIA,
                title = title,
                subtitle = artist,
                appName = resolveAppName(ctx, ctrl.packageName),
                packageName = ctrl.packageName,
                accentHex = 0xFFA78BFA,
                progress = progress,
                isPlaying = playing,
                positionMs = posMs,
                durationMs = durationMs,
                artwork = cachedArt,
                contentIntent = ctrl.sessionActivity,
                ttlMs = if (paused) 120_000L else 0L
            ),
            prioritizeMediaOverNotifications = cfg.prioritizeMediaOverNotifications
        )

        mainHandler.removeCallbacks(progressRunnable)
        if (playing) {
            mainHandler.postDelayed(progressRunnable, 1000L)
        }
    }

    private fun scaleDown(src: Bitmap, maxPx: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxPx || maxSide <= 0) return src
        val ratio = maxPx.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun resolveAppName(context: Context, pkg: String): String {
        return runCatching {
            val ai = context.packageManager.getApplicationInfo(pkg, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }
}

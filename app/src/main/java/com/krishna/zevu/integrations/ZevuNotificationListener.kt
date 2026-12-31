package com.krishna.zevu.integrations

import android.app.Notification
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandAction
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.NotificationHistoryItem
import com.krishna.zevu.overlay.IslandOverlayService

/**
 * NotificationListenerService powering ZEVU's Notification, Message, Call,
 * Download, Alarm, and Screenshot island events.
 * Respects per-app allowlist/blocklist, privacy mode, and never silently sends replies.
 */
class ZevuNotificationListener : NotificationListenerService() {

    private val messagingPackages = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.vivo.message",
        "org.thoughtcrime.securesms",
        "com.facebook.orca",
        "com.instagram.android",
        "com.discord"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        EventHub.setListenerConnected(true)
        MediaSessionMonitor.start(applicationContext)
        // Re-check overlay start if user already enabled it
        val cfg = ZevuApp.instance.preferences.current()
        if (cfg.enabled && android.provider.Settings.canDrawOverlays(this)) {
            IslandOverlayService.start(this)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        EventHub.setListenerConnected(false)
        MediaSessionMonitor.stop()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val prefs = ZevuApp.instance.preferences
        val cfg = prefs.current()
        if (!cfg.enabled || !prefs.isPackagePermitted(pkg)) return

        val notif = sbn.notification ?: return
        // Skip pure group summaries so we don't duplicate child alerts
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notif.extras ?: Bundle.EMPTY
        val category = notif.category ?: ""
        val template = extras.getString(Notification.EXTRA_TEMPLATE) ?: ""

        // Extract MediaSession.Token directly for rock-solid live media detection across OEM skins
        val mediaToken: MediaSession.Token? = extractMediaToken(extras)
        val isMediaNotification = mediaToken != null ||
            category == Notification.CATEGORY_TRANSPORT ||
            template.contains("MediaStyle", ignoreCase = true)
        if (isMediaNotification) {
            val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            val rawArtist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            val art = extractLargeIcon(notif)
            MediaSessionMonitor.attachFromNotificationToken(
                context = applicationContext,
                token = mediaToken,
                notifTitle = rawTitle,
                notifArtist = rawArtist,
                notifArt = art
            )
            return
        }

        val appName = resolveAppName(pkg)
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bodyText = if (bigText.isNotEmpty()) bigText else rawText

        val isCall = category == Notification.CATEGORY_CALL
        val isAlarm = category == Notification.CATEGORY_ALARM
        val isMissedCall = category == Notification.CATEGORY_MISSED_CALL ||
            (rawTitle.contains("missed call", ignoreCase = true) || rawText.contains("missed call", ignoreCase = true))
        val isMessage = category == Notification.CATEGORY_MESSAGE ||
            template.contains("MessagingStyle", ignoreCase = true) ||
            pkg in messagingPackages
        val maxProg = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val curProg = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val isIndet = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val hasProgress = (maxProg > 0 && curProg in 0..maxProg) || isIndet
        val isScreenshot = rawTitle.contains("screenshot", ignoreCase = true) ||
            bodyText.contains("screenshot", ignoreCase = true)

        val type = when {
            isCall -> EventType.CALL
            isAlarm -> EventType.ALARM_URGENT
            isMissedCall -> EventType.CALL
            isMessage -> EventType.MESSAGE
            hasProgress || isScreenshot -> EventType.TIMER_ACTIVITY
            else -> EventType.NOTIFICATION
        }

        // Respect per-feature toggles
        when (type) {
            EventType.CALL -> if (!cfg.enableCalls) return
            EventType.MESSAGE -> if (!cfg.enableMessages) return
            EventType.NOTIFICATION -> if (!cfg.enableNotifications) return
            EventType.TIMER_ACTIVITY -> if (!cfg.enableTimers && !cfg.enableNotifications) return
            EventType.ALARM_URGENT -> if (!cfg.enableTimers && !cfg.enableNotifications) return
            else -> {}
        }

        // Privacy checks
        val isSensitive = cfg.privacyMode ||
            (cfg.hideSensitiveContent && notif.visibility == Notification.VISIBILITY_PRIVATE)
        val displayTitle = when {
            isSensitive && type == EventType.MESSAGE -> appName
            rawTitle.isNotBlank() -> rawTitle
            else -> appName
        }
        val displayBody = when {
            isSensitive -> "Hidden by ZEVU Privacy Mode"
            bodyText.isNotBlank() -> bodyText
            subText.isNotBlank() -> subText
            else -> "New notification"
        }

        val actions = extractActions(notif)
        val largeBitmap = extractLargeIcon(notif)
        val progressFloat = if (maxProg > 0) (curProg.toFloat() / maxProg.toFloat()).coerceIn(0f, 1f) else null

        val accentHex = when {
            isMissedCall -> 0xFFFF5578
            isCall -> 0xFF35E6A5
            isAlarm -> 0xFFFFAD42
            isMessage -> 0xFF4F8CFF
            hasProgress -> 0xFF36D9FF
            else -> 0xFF36D9FF
        }

        val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val ttlMs = when {
            isCall && isOngoing -> 0L
            isAlarm -> 20_000L
            hasProgress -> 0L
            else -> cfg.notificationTimeoutSec.coerceIn(3, 30) * 1000L
        }

        val count = notif.number.coerceAtLeast(1)
        val dedupKey = if (type == EventType.MESSAGE) "msg:$pkg:$rawTitle" else sbn.key

        val isDownload = hasProgress && (
            rawTitle.contains("download", ignoreCase = true) ||
                bodyText.contains("download", ignoreCase = true) ||
                category == Notification.CATEGORY_PROGRESS
            )
        val event = IslandEvent(
            id = sbn.key,
            dedupKey = dedupKey,
            type = type,
            title = displayTitle,
            subtitle = if (subText.isNotBlank()) subText else appName,
            body = displayBody,
            appName = appName,
            packageName = pkg,
            accentHex = accentHex,
            timestampMs = System.currentTimeMillis(),
            ttlMs = ttlMs,
            urgent = isCall || isAlarm,
            sensitive = isSensitive,
            count = count,
            progress = progressFloat,
            isIndeterminate = isIndet,
            isMissedCall = isMissedCall,
            isOngoingCall = isCall && isOngoing,
            isDownload = isDownload,
            extraBadge = if (isMissedCall) "Missed" else if (count > 1) "$count" else "",
            artwork = largeBitmap,
            contentIntent = notif.contentIntent,
            actions = actions
        )

        EventHub.post(event, prioritizeMediaOverNotifications = cfg.prioritizeMediaOverNotifications)

        // Store non-sensitive preview in local-only history if enabled
        if (cfg.keepHistory && !hasProgress) {
            prefs.addHistory(
                NotificationHistoryItem(
                    id = "${sbn.key}_${sbn.postTime}",
                    appName = appName,
                    packageName = pkg,
                    title = if (isSensitive) appName else displayTitle,
                    preview = if (isSensitive) "Protected notification" else displayBody.take(140),
                    timestampMs = System.currentTimeMillis(),
                    type = type
                )
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        EventHub.remove(sbn.key)
    }

    @Suppress("DEPRECATION")
    private fun extractMediaToken(extras: Bundle): MediaSession.Token? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            } else {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
            }
        }.getOrNull()
    }

    private fun extractActions(notif: Notification): List<IslandAction> {
        val raw = notif.actions ?: return emptyList()
        return raw.take(3).map { action ->
            val label = action.title?.toString().orEmpty().ifBlank { "Open" }
            val destructive = label.contains("decline", true) ||
                label.contains("reject", true) ||
                label.contains("dismiss", true) ||
                label.contains("end", true) ||
                label.contains("hang up", true)
            val replyInput = action.remoteInputs?.firstOrNull()
            IslandAction(
                label = label,
                pendingIntent = action.actionIntent,
                remoteInput = replyInput,
                isDestructive = destructive
            )
        }
    }

    private fun extractLargeIcon(notif: Notification): Bitmap? {
        return runCatching {
            val icon: Icon? = notif.getLargeIcon()
            val drawable = icon?.loadDrawable(this) ?: return null
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                scaleDown(drawable.bitmap, 128)
            } else {
                val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
        }.getOrNull()
    }

    private fun scaleDown(src: Bitmap, maxPx: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxPx || maxSide <= 0) return src
        val r = maxPx.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * r).toInt().coerceAtLeast(1),
            (src.height * r).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun resolveAppName(pkg: String): String {
        return runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }
}

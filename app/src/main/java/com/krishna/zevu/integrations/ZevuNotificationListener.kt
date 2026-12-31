package com.krishna.zevu.integrations

import android.app.Notification
import android.app.Person
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.AppIconCache
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandAction
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.NotificationHistoryItem
import com.krishna.zevu.overlay.IslandOverlayService

/**
 * ZEVU v1.2.0 Smart Notification Listener Service.
 *
 * Features:
 * - Scans `activeNotifications` immediately on `onListenerConnected()` so already-playing media
 *   and existing notifications are picked up right away.
 * - Extracts real PackageManager app icons (`AppIconCache`).
 * - Detects real sender/username via MessagingStyle, EXTRA_CONVERSATION_TITLE, and app-specific hints
 *   (WhatsApp, Instagram, Snapchat, Telegram, Messages) without ever fabricating identities.
 * - Safely extracts attachment thumbnails (`EXTRA_PICTURE`) preserving aspect ratio.
 * - Ignores ZEVU's own notifications to prevent loops.
 * - Passes session package name cleanly to `MediaSessionMonitor` for session-scoped fallback metadata.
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
        "com.snapchat.android",
        "com.discord"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        EventHub.setListenerConnected(true)
        MediaSessionMonitor.start(applicationContext)
        scanActiveNotifications()
        val cfg = ZevuApp.instance.preferences.current()
        if (cfg.enabled && Settings.canDrawOverlays(this)) {
            IslandOverlayService.start(this)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        EventHub.setListenerConnected(false)
        MediaSessionMonitor.stop()
    }

    private fun scanActiveNotifications() {
        runCatching {
            val active = activeNotifications ?: return
            for (sbn in active) {
                if (sbn.packageName == packageName) continue
                val notif = sbn.notification ?: continue
                val extras = notif.extras ?: Bundle.EMPTY
                val token = extractMediaToken(extras)
                val cat = notif.category ?: ""
                val tpl = extras.getString(Notification.EXTRA_TEMPLATE) ?: ""
                if (token != null || cat == Notification.CATEGORY_TRANSPORT || tpl.contains("MediaStyle", true)) {
                    MediaSessionMonitor.attachFromNotificationToken(
                        context = applicationContext,
                        sourcePackage = sbn.packageName ?: "",
                        token = token,
                        notifTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim(),
                        notifArtist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim(),
                        notifArt = extractLargeIcon(notif)
                    )
                }
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return // Never create notification loops

        val notif = sbn.notification ?: return
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notif.extras ?: Bundle.EMPTY
        val category = notif.category ?: ""
        val template = extras.getString(Notification.EXTRA_TEMPLATE) ?: ""

        // Media sessions are handled regardless of notification allowlist if music feature is enabled
        val mediaToken = extractMediaToken(extras)
        val isMediaNotification = mediaToken != null ||
            category == Notification.CATEGORY_TRANSPORT ||
            template.contains("MediaStyle", ignoreCase = true)
        if (isMediaNotification) {
            MediaSessionMonitor.attachFromNotificationToken(
                context = applicationContext,
                sourcePackage = pkg,
                token = mediaToken,
                notifTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim(),
                notifArtist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim(),
                notifArt = extractLargeIcon(notif)
            )
            return
        }

        val prefs = ZevuApp.instance.preferences
        val cfg = prefs.current()
        if (!cfg.enabled || !prefs.isPackagePermitted(pkg)) return

        val appName = resolveAppName(pkg)
        val appIcon = AppIconCache.getAppIcon(applicationContext, pkg, 96)
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val senderFromMsg = extractMessagingSender(extras)
        val latestMsgText = extractLatestMessagingText(extras)
        val inboxLines = extractInboxPreview(extras)
        val bodyText = when {
            latestMsgText.isNotEmpty() -> latestMsgText
            bigText.isNotEmpty() -> bigText
            rawText.isNotEmpty() -> rawText
            inboxLines.isNotEmpty() -> inboxLines
            else -> subText
        }

        val isCall = category == Notification.CATEGORY_CALL
        val isAlarm = category == Notification.CATEGORY_ALARM
        val isMissedCall = category == Notification.CATEGORY_MISSED_CALL ||
            rawTitle.contains("missed call", ignoreCase = true) ||
            rawText.contains("missed call", ignoreCase = true)
        val isMessage = category == Notification.CATEGORY_MESSAGE ||
            template.contains("MessagingStyle", ignoreCase = true) ||
            pkg in messagingPackages
        val maxProg = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val curProg = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val isIndet = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val hasProgress = (maxProg > 0 && curProg in 0..maxProg) || isIndet
        val isDownload = hasProgress && (
            rawTitle.contains("download", true) ||
                bodyText.contains("download", true) ||
                category == Notification.CATEGORY_PROGRESS
            )
        val isRecording = rawTitle.contains("screen record", true) ||
            bodyText.contains("recording screen", true) ||
            rawTitle.contains("recording", true) && (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isScreenshot = rawTitle.contains("screenshot", true) || bodyText.contains("screenshot", true)

        val type = when {
            isCall || isMissedCall -> EventType.CALL
            isAlarm -> EventType.ALARM_URGENT
            isMessage -> EventType.MESSAGE
            isRecording || hasProgress || isScreenshot -> EventType.TIMER_ACTIVITY
            else -> EventType.NOTIFICATION
        }

        when (type) {
            EventType.CALL -> if (!cfg.enableCalls) return
            EventType.MESSAGE -> if (!cfg.enableMessages) return
            EventType.NOTIFICATION -> if (!cfg.enableNotifications) return
            EventType.TIMER_ACTIVITY, EventType.ALARM_URGENT ->
                if (!cfg.enableTimers && !cfg.enableNotifications) return
            else -> {}
        }

        val senderName = when {
            senderFromMsg.isNotBlank() -> senderFromMsg
            convTitle.isNotBlank() -> convTitle
            rawTitle.isNotBlank() && rawTitle != appName -> rawTitle
            else -> ""
        }

        // Only redact when user EXPLICITLY enabled ZEVU Privacy Mode or Hide Sensitive Alerts.
        // Never silently strip WhatsApp/Instagram/Telegram/SMS previews just because visibility == VISIBILITY_PRIVATE!
        val isSensitive = cfg.privacyMode ||
            (cfg.hideSensitiveContent && notif.visibility == Notification.VISIBILITY_PRIVATE)
        val displayTitle = when {
            cfg.hideSenders -> appName
            isSensitive && type == EventType.MESSAGE -> appName
            senderName.isNotBlank() && type == EventType.MESSAGE -> senderName
            rawTitle.isNotBlank() -> rawTitle
            else -> appName
        }
        val displayBody = when {
            isSensitive -> "Hidden by ZEVU Privacy Mode"
            bodyText.isNotBlank() -> bodyText
            else -> "New notification"
        }

        val actions = extractActions(notif)
        val largeBitmap = extractLargeIcon(notif)
        val attachmentBitmap = if (!isSensitive) extractPicturePreview(extras) else null
        val progressFloat = if (maxProg > 0) (curProg.toFloat() / maxProg.toFloat()).coerceIn(0f, 1f) else null

        val accentHex = when {
            isMissedCall -> 0xFFFF5578
            isCall -> 0xFF35E6A5
            isAlarm -> 0xFFFFAD42
            pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b" -> 0xFF35E6A5
            pkg == "com.instagram.android" -> 0xFFFF5578
            pkg == "com.snapchat.android" -> 0xFFFFD84D
            pkg.startsWith("org.telegram") -> 0xFF36D9FF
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
        val dedupKey = if (type == EventType.MESSAGE) "msg:$pkg:${senderName.ifBlank { rawTitle }}" else sbn.key

        val event = IslandEvent(
            id = sbn.key,
            dedupKey = dedupKey,
            type = type,
            title = displayTitle,
            subtitle = if (subText.isNotBlank()) subText else appName,
            body = displayBody,
            senderName = senderName,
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
            extraBadge = if (isRecording) "REC" else if (isMissedCall) "Missed" else if (count > 1) "$count" else "",
            artwork = largeBitmap,
            appIcon = appIcon,
            attachmentBitmap = attachmentBitmap,
            contentIntent = notif.contentIntent,
            actions = actions
        )

        EventHub.post(event, prioritizeMediaOverNotifications = cfg.prioritizeMediaOverNotifications)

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
        sbn.packageName?.let { pkg ->
            MediaSessionMonitor.onMediaNotificationRemoved(pkg)
        }
        EventHub.remove(sbn.key)
    }

    private fun extractLatestMessagingText(extras: Bundle): String {
        return runCatching {
            @Suppress("DEPRECATION")
            val arr: Array<out Parcelable>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
            } else {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            }
            if (arr.isNullOrEmpty()) return ""
            // Join up to the last 2 messages for richer preview context
            arr.takeLast(2).mapNotNull { item ->
                val b = item as? Bundle ?: return@mapNotNull null
                b.getCharSequence("text")?.toString()?.trim()?.takeIf { it.isNotBlank() }
            }.joinToString("\n")
        }.getOrDefault("")
    }

    private fun extractInboxPreview(extras: Bundle): String {
        return runCatching {
            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES) ?: return ""
            lines.takeLast(2).mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }.joinToString("\n")
        }.getOrDefault("")
    }

    private fun extractMessagingSender(extras: Bundle): String {
        return runCatching {
            @Suppress("DEPRECATION")
            val arr: Array<out Parcelable>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
            } else {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            }
            val lastBundle = arr?.lastOrNull() as? Bundle ?: return ""
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val person: Person? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lastBundle.getParcelable("sender_person", Person::class.java)
                } else {
                    lastBundle.getParcelable("sender_person")
                }
                person?.name?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
            }
            lastBundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
        }.getOrDefault("")
    }

    @Suppress("DEPRECATION")
    private fun extractPicturePreview(extras: Bundle): Bitmap? {
        return runCatching {
            val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                extras.getParcelable(Notification.EXTRA_PICTURE)
            } ?: return null
            scaleDown(bmp, 320)
        }.getOrNull()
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
            IslandAction(
                label = label,
                pendingIntent = action.actionIntent,
                remoteInput = action.remoteInputs?.firstOrNull(),
                isDestructive = destructive
            )
        }
    }

    private fun extractLargeIcon(notif: Notification): Bitmap? {
        return runCatching {
            val icon: Icon? = notif.getLargeIcon()
            val drawable = icon?.loadDrawable(this) ?: return null
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                scaleDown(drawable.bitmap, 160)
            } else {
                val bmp = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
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

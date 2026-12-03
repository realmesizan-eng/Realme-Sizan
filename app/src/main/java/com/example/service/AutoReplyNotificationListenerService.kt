package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.graphics.Bitmap
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.example.data.local.SupportedApps
import com.example.data.remote.MediaPayload
import com.example.domain.AutoReplyEngine
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@AndroidEntryPoint
class AutoReplyNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var autoReplyEngine: AutoReplyEngine

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentMessageHashes = ConcurrentHashMap<String, Long>()
    private val pendingBatches = ConcurrentHashMap<String, PendingBatch>()

    private data class PendingBatch(
        val senderName: String,
        val packageName: String,
        val messages: MutableList<String>,
        var mediaType: String,
        var mediaPayload: MediaPayload?,
        var job: Job? = null
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        AutoReplyForegroundService.start(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg !in SupportedApps.ALL) return

        // Ignore summary, ongoing, and silent system notifications
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val isGroup = extras.getBoolean(NotificationCompat.EXTRA_IS_GROUP_CONVERSATION, false)
        val conversationTitle = extras.getCharSequence(NotificationCompat.EXTRA_CONVERSATION_TITLE)?.toString()
        if (isGroup || !conversationTitle.isNullOrBlank()) return

        val sender = extras.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(NotificationCompat.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(NotificationCompat.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        if (sender.isBlank() || text.isBlank()) return
        if (isSystemOrOwnNotification(sender, text)) return

        // Find RemoteInput reply action
        val replyPair = findReplyAction(notification) ?: return
        val chatId = "${pkg}_${sbn.key}_${sender}".take(120)

        if (NotificationActionCache.isRecentlySentByUs(chatId, text)) return

        // Deduplicate rapid repeated notification updates (within 10 seconds)
        val dedupKey = "$chatId|$text"
        val now = System.currentTimeMillis()
        val prev = recentMessageHashes[dedupKey]
        if (prev != null && now - prev < 10_000L) return
        recentMessageHashes[dedupKey] = now
        if (recentMessageHashes.size > 200) {
            recentMessageHashes.entries.removeIf { now - it.value > 60_000L }
        }

        // Cache RemoteInput target for reply sending
        NotificationActionCache.putTarget(
            CachedReplyTarget(
                chatId = chatId,
                packageName = pkg,
                senderName = sender,
                action = replyPair.first,
                remoteInput = replyPair.second,
                updatedAt = now
            )
        )

        val mediaType = detectMediaType(text)
        val mediaPayload = if (mediaType == "IMAGE") extractPicturePayload(notification) else null

        // Batch consecutive messages from same person for 6.5 seconds (5–8s window)
        synchronized(pendingBatches) {
            val batch = pendingBatches[chatId]
            if (batch == null) {
                val created = PendingBatch(
                    senderName = sender,
                    packageName = pkg,
                    messages = mutableListOf(text),
                    mediaType = mediaType,
                    mediaPayload = mediaPayload
                )
                created.job = scheduleBatchFlush(chatId)
                pendingBatches[chatId] = created
            } else {
                batch.messages.add(text)
                if (mediaType != "TEXT") batch.mediaType = mediaType
                if (mediaPayload != null) batch.mediaPayload = mediaPayload
                batch.job?.cancel()
                batch.job = scheduleBatchFlush(chatId)
            }
        }
    }

    private fun scheduleBatchFlush(chatId: String): Job {
        return scope.launch {
            delay(6500L)
            val batch = synchronized(pendingBatches) { pendingBatches.remove(chatId) } ?: return@launch
            val combinedText = batch.messages.distinct().joinToString("\n")
            autoReplyEngine.processIncomingMessage(
                chatId = chatId,
                senderName = batch.senderName,
                packageName = batch.packageName,
                rawText = combinedText,
                mediaType = batch.mediaType,
                mediaPayload = batch.mediaPayload
            )
        }
    }

    private fun findReplyAction(notification: Notification): Pair<Notification.Action, RemoteInput>? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val inputs = action.remoteInputs ?: continue
            val textInput = inputs.firstOrNull { it.allowFreeFormInput } ?: inputs.firstOrNull()
            if (textInput != null && action.actionIntent != null) {
                return action to textInput
            }
        }
        return null
    }

    private fun isSystemOrOwnNotification(sender: String, text: String): Boolean {
        val lowerText = text.lowercase()
        val lowerSender = sender.lowercase()
        val systemSnippets = listOf(
            "checking for new messages",
            "whatsapp web is currently active",
            "backup in progress",
            "missed voice call",
            "missed video call",
            "incoming voice call",
            "নতুন মেসেজ দেখা হচ্ছে",
            "মিসড কল"
        )
        if (systemSnippets.any { lowerText.contains(it) }) return true
        if (lowerText.startsWith("you:") || lowerText.startsWith("আপনি:")) return true
        if (lowerSender == "whatsapp" || lowerSender == "whatsapp business" || lowerSender == "tiktok") {
            if (lowerText.contains("messages from") || lowerText.contains("নতুন মেসেজ")) return true
        }
        return false
    }

    private fun detectMediaType(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("voice") || lower.contains("audio") || lower.contains("🎤") || lower.contains("ভয়েস") -> "VOICE"
            lower.contains("sticker") || lower.contains("স্টিকার") -> "STICKER"
            lower.contains("photo") || lower.contains("image") || lower.contains("📷") || lower.contains("ছবি") -> "IMAGE"
            else -> "TEXT"
        }
    }

    @Suppress("DEPRECATION")
    private fun extractPicturePayload(notification: Notification): MediaPayload? {
        val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notification.extras.getParcelable(NotificationCompat.EXTRA_PICTURE, Bitmap::class.java)
        } else {
            notification.extras.getParcelable(NotificationCompat.EXTRA_PICTURE)
        }
        if (bitmap == null) return null
        return runCatching {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 75, stream)
            MediaPayload("image/jpeg", stream.toByteArray())
        }.getOrNull()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

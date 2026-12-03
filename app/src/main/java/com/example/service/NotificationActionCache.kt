package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.util.concurrent.ConcurrentHashMap

data class CachedReplyTarget(
    val chatId: String,
    val packageName: String,
    val senderName: String,
    val action: Notification.Action,
    val remoteInput: RemoteInput,
    val updatedAt: Long = System.currentTimeMillis()
)

object NotificationActionCache {
    private val targets = ConcurrentHashMap<String, CachedReplyTarget>()
    private val recentSentReplies = ConcurrentHashMap<String, Pair<String, Long>>()

    fun putTarget(target: CachedReplyTarget) {
        targets[target.chatId] = target
    }

    fun getTarget(chatId: String): CachedReplyTarget? = targets[chatId]

    fun recordSentReply(chatId: String, replyText: String) {
        recentSentReplies[chatId] = replyText.trim() to System.currentTimeMillis()
    }

    fun isRecentlySentByUs(chatId: String, incomingText: String): Boolean {
        val entry = recentSentReplies[chatId] ?: return false
        val age = System.currentTimeMillis() - entry.second
        if (age > 20_000L) {
            recentSentReplies.remove(chatId)
            return false
        }
        return entry.first == incomingText.trim()
    }

    fun sendReply(context: Context, chatId: String, replyText: String): Boolean {
        val target = targets[chatId] ?: return false
        return try {
            val fillIntent = Intent()
            val results = Bundle().apply {
                putCharSequence(target.remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(target.remoteInput), fillIntent, results)
            recordSentReply(chatId, replyText)
            target.action.actionIntent.send(context, 0, fillIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}

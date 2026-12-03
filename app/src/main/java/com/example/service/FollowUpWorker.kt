package com.example.service

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.*
import com.example.data.repository.AutoReplyRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class FollowUpWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val appPreferences: AppPreferences,
    private val contactMemoryDao: ContactMemoryDao,
    private val leadDao: LeadDao,
    private val repository: AutoReplyRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = appPreferences.getSnapshot()
        if (!settings.followUpEnabled || settings.emergencyStop) return Result.success()

        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        val candidates = contactMemoryDao.getFollowUpCandidates(cutoff)

        for (contact in candidates) {
            val lead = leadDao.getByChatId(contact.chatId) ?: continue
            if (lead.status == LeadStatus.CONVERTED.name || lead.status == LeadStatus.CLOSED.name) continue

            val followUpText = "আসসালামু আলাইকুম ${contact.senderName}, গতকাল ${lead.interestSummary} সম্পর্কে জানতে চেয়েছিলেন। কোনো সাহায্য বা অর্ডার কনফার্ম করতে চাইলে জানাবেন!"
            val sent = NotificationActionCache.sendReply(applicationContext, contact.chatId, followUpText)
            if (sent) {
                contactMemoryDao.upsert(contact.copy(followUpSent = true))
                repository.saveChatMessage(
                    ChatMessageEntity(
                        chatId = contact.chatId,
                        senderName = contact.senderName,
                        packageName = contact.packageName,
                        incomingText = "[২৪ ঘণ্টা অটো ফলো-আপ]",
                        replyText = followUpText,
                        status = MessageStatus.REPLIED.name,
                        isFollowUp = true
                    )
                )
            }
        }
        return Result.success()
    }
}

package com.example.service

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.MessageStatus
import com.example.data.repository.AutoReplyRepository
import com.example.domain.AutoReplyEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class OfflineQueueWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: AutoReplyRepository,
    private val autoReplyEngine: AutoReplyEngine
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!autoReplyEngine.isNetworkAvailable()) return Result.retry()
        val queued = repository.getQueuedOfflineMessages()
        for (msg in queued) {
            repository.updateChatMessage(msg.copy(status = MessageStatus.REJECTED.name))
            autoReplyEngine.processIncomingMessage(
                chatId = msg.chatId,
                senderName = msg.senderName,
                packageName = msg.packageName,
                rawText = msg.incomingText,
                mediaType = msg.mediaType,
                skipDelay = true
            )
        }
        return Result.success()
    }
}

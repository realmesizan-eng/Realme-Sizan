package com.example.domain

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.*
import com.example.data.local.*
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiCallOutcome
import com.example.data.remote.MediaPayload
import com.example.data.repository.AutoReplyRepository
import com.example.service.AutoReplyForegroundService
import com.example.service.NotificationActionCache
import com.example.service.OfflineQueueWorker
import com.example.widget.AutoReplyWidgetProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class AutoReplyEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AutoReplyRepository,
    private val geminiApiClient: GeminiApiClient,
    private val promptBuilder: PromptBuilder,
    private val safetyGuard: SafetyGuard,
    private val appPreferences: AppPreferences,
    private val knowledgeDao: KnowledgeDao,
    private val exampleReplyDao: ExampleReplyDao,
    private val learnedReplyDao: LearnedReplyDao,
    private val contactMemoryDao: ContactMemoryDao,
    private val chatMessageDao: ChatMessageDao,
    private val quickTemplateDao: QuickTemplateDao,
    private val contactRuleDao: ContactRuleDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun processIncomingMessage(
        chatId: String,
        senderName: String,
        packageName: String,
        rawText: String,
        mediaType: String = "TEXT",
        mediaPayload: MediaPayload? = null,
        skipDelay: Boolean = false
    ) {
        val startTime = System.currentTimeMillis()
        repository.ensureDefaultsSeeded()
        val settings = appPreferences.getSnapshot()
        if (settings.emergencyStop) return

        val appMode = repository.getAppMode(packageName)
        if (appMode == AppMode.OFF) return

        repository.recordDailyStats(tokensDelta = 0, replied = false, received = true)

        // Check Contact Memory & Handover pause state
        val memory = contactMemoryDao.getByChatId(chatId)
        if (memory?.isHandoverPaused == true) {
            repository.saveChatMessage(
                ChatMessageEntity(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = safetyGuard.scrubSensitiveInfo(rawText),
                    status = MessageStatus.HANDOVER.name,
                    mediaType = mediaType
                )
            )
            return
        }

        // Safety evaluation (Blacklist/Whitelist, Spam, Profanity, PII scrubbing, Injection detection)
        val rules = contactRuleDao.getAllOnce()
        val safety = safetyGuard.evaluateIncoming(senderName, chatId, rawText, settings, rules)
        if (safety is SafetyDecision.Block) {
            repository.saveChatMessage(
                ChatMessageEntity(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = safetyGuard.scrubSensitiveInfo(rawText),
                    replyText = safety.reasonBn,
                    status = MessageStatus.IGNORED_SPAM.name,
                    mediaType = mediaType
                )
            )
            return
        }
        val allow = safety as SafetyDecision.Allow
        val cleanText = allow.sanitizedText

        // Explicit Human Handover keywords
        if (safetyGuard.isExplicitHandoverTrigger(cleanText)) {
            updateContactMemory(chatId, senderName, packageName, cleanText, null, handoverPaused = true)
            repository.saveChatMessage(
                ChatMessageEntity(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = cleanText,
                    replyText = "গ্রাহক মানুষের সহায়তা চেয়েছেন বা অভিযোগ করেছেন।",
                    status = MessageStatus.HANDOVER.name,
                    mediaType = mediaType
                )
            )
            AutoReplyForegroundService.postAlertNotification(
                context,
                chatId.hashCode(),
                "জরুরি হ্যান্ডওভার: $senderName",
                "মেসেজ: $cleanText — অনুগ্রহ করে নিজে রিপ্লাই দিন।"
            )
            return
        }

        // Rate limits & Daily Token limit
        val oneHourAgo = System.currentTimeMillis() - 3_600_000L
        val hourlyReplies = chatMessageDao.countRepliesSince(oneHourAgo)
        val todayUsage = repository.getTodayUsage()
        if (hourlyReplies >= settings.hourlyReplyLimit ||
            todayUsage.repliesSent >= settings.dailyReplyLimit ||
            todayUsage.tokensUsed >= settings.dailyTokenLimit
        ) {
            return
        }

        val profile = repository.getProfileOrDefault()

        // Schedule check -> Away message
        if (!safetyGuard.isWithinSchedule(settings)) {
            if (settings.sendAwayOutsideSchedule && profile.awayMessage.isNotBlank()) {
                dispatchOrQueueReply(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = cleanText,
                    replyText = profile.awayMessage,
                    appMode = appMode,
                    mediaType = mediaType,
                    statusOnSend = MessageStatus.REPLIED,
                    tokensUsed = 0,
                    startTimeMs = startTime,
                    skipDelay = skipDelay
                )
            }
            return
        }

        // Quick Template check (saves Gemini API cost!)
        val matchedTemplate = quickTemplateDao.getEnabledOnce().firstOrNull { tpl ->
            tpl.keywords.split(",").map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .any { cleanText.lowercase().contains(it) }
        }
        if (matchedTemplate != null) {
            val replyWithGreeting = prependGreetingIfFirst(memory, settings, profile, matchedTemplate.replyText)
            dispatchOrQueueReply(
                chatId = chatId,
                senderName = senderName,
                packageName = packageName,
                incomingText = cleanText,
                replyText = replyWithGreeting,
                appMode = appMode,
                mediaType = mediaType,
                statusOnSend = MessageStatus.REPLIED,
                tokensUsed = 0,
                startTimeMs = startTime,
                skipDelay = skipDelay
            )
            return
        }

        // If offline -> queue for WorkManager
        if (!isNetworkAvailable()) {
            repository.saveChatMessage(
                ChatMessageEntity(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = cleanText,
                    status = MessageStatus.QUEUED_OFFLINE.name,
                    mediaType = mediaType
                )
            )
            enqueueOfflineWorker()
            return
        }

        // Call Gemini API
        val systemPrompt = promptBuilder.buildSystemPrompt(
            profile = profile,
            knowledge = knowledgeDao.getAllOnce(),
            examples = exampleReplyDao.getAllOnce(),
            learned = learnedReplyDao.getRecent(),
            customerMessage = cleanText,
            hasInjectionAttempt = allow.hasInjectionAttempt
        )
        val userPrompt = promptBuilder.buildUserPrompt(senderName, memory, cleanText, mediaType)

        when (val outcome = geminiApiClient.generateReply(systemPrompt, userPrompt, mediaPayload)) {
            is GeminiCallOutcome.NetworkError -> {
                repository.saveChatMessage(
                    ChatMessageEntity(
                        chatId = chatId,
                        senderName = senderName,
                        packageName = packageName,
                        incomingText = cleanText,
                        status = MessageStatus.QUEUED_OFFLINE.name,
                        mediaType = mediaType
                    )
                )
                enqueueOfflineWorker()
            }
            is GeminiCallOutcome.NoApiKey, is GeminiCallOutcome.ApiFailure -> {
                val err = if (outcome is GeminiCallOutcome.NoApiKey) outcome.message else (outcome as GeminiCallOutcome.ApiFailure).message
                repository.saveChatMessage(
                    ChatMessageEntity(
                        chatId = chatId,
                        senderName = senderName,
                        packageName = packageName,
                        incomingText = cleanText,
                        replyText = err,
                        status = MessageStatus.FAILED.name,
                        mediaType = mediaType
                    )
                )
            }
            is GeminiCallOutcome.Success -> {
                val res = outcome.result
                var finalStatus = MessageStatus.REPLIED
                var handoverPause = false

                when (res.intent.uppercase()) {
                    "ORDER_CONFIRMED" -> {
                        val ord = res.order
                        if (ord != null && ord.product.isNotBlank()) {
                            repository.insertOrder(
                                OrderEntity(
                                    chatId = chatId,
                                    customerName = ord.name.ifBlank { senderName },
                                    phone = ord.phone,
                                    address = ord.address,
                                    product = ord.product,
                                    quantity = ord.quantity.ifBlank { "1" },
                                    note = ord.note
                                )
                            )
                            repository.upsertLead(chatId, senderName, packageName, ord.product, ord.phone)
                            AutoReplyForegroundService.postAlertNotification(
                                context,
                                (chatId + "_order").hashCode(),
                                "নতুন অর্ডার: ${ord.name.ifBlank { senderName }}",
                                "${ord.product} (${ord.quantity}) • ${ord.phone}"
                            )
                        }
                    }
                    "ORDER_IN_PROGRESS", "LEAD_INTERESTED" -> {
                        val interest = res.leadInterest.ifBlank { res.order?.product.orEmpty() }
                        repository.upsertLead(chatId, senderName, packageName, interest, res.order?.phone.orEmpty())
                    }
                    "HANDOVER_URGENT" -> {
                        handoverPause = true
                        finalStatus = MessageStatus.HANDOVER
                        AutoReplyForegroundService.postAlertNotification(
                            context,
                            (chatId + "_handover").hashCode(),
                            "জরুরি হ্যান্ডওভার: $senderName",
                            "${res.handoverReason.ifBlank { "গ্রাহক সরাসরি কথা বলতে চান" }} — $cleanText"
                        )
                    }
                    "UNKNOWN_ESCALATE" -> {
                        finalStatus = MessageStatus.UNKNOWN_ESCALATED
                        AutoReplyForegroundService.postAlertNotification(
                            context,
                            (chatId + "_unknown").hashCode(),
                            "অজানা প্রশ্ন ($senderName)",
                            "গ্রাহক জিজ্ঞাসা করেছেন: $cleanText"
                        )
                    }
                }

                val safeReply = safetyGuard.sanitizeOutgoingReply(
                    prependGreetingIfFirst(memory, settings, profile, res.reply)
                )

                dispatchOrQueueReply(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = cleanText,
                    replyText = safeReply,
                    appMode = appMode,
                    mediaType = mediaType,
                    statusOnSend = finalStatus,
                    tokensUsed = res.tokensUsed,
                    startTimeMs = startTime,
                    handoverPaused = handoverPause,
                    lastInterest = res.leadInterest.ifBlank { res.order?.product.orEmpty() },
                    skipDelay = skipDelay
                )
            }
        }
    }

    private fun prependGreetingIfFirst(
        memory: ContactMemoryEntity?,
        settings: AppSettings,
        profile: BusinessProfileEntity,
        reply: String
    ): String {
        val isFirst = memory == null || memory.greetedAt == 0L
        return if (isFirst && settings.greetingEnabled && profile.greetingMessage.isNotBlank() && !reply.contains(profile.greetingMessage.take(15))) {
            "${profile.greetingMessage}\n\n$reply"
        } else {
            reply
        }
    }

    private suspend fun dispatchOrQueueReply(
        chatId: String,
        senderName: String,
        packageName: String,
        incomingText: String,
        replyText: String,
        appMode: AppMode,
        mediaType: String,
        statusOnSend: MessageStatus,
        tokensUsed: Int,
        startTimeMs: Long,
        handoverPaused: Boolean = false,
        lastInterest: String = "",
        skipDelay: Boolean = false
    ) {
        if (appMode == AppMode.APPROVE_FIRST) {
            updateContactMemory(chatId, senderName, packageName, incomingText, null, handoverPaused, lastInterest)
            repository.recordDailyStats(tokensDelta = tokensUsed, replied = false, received = false)
            repository.saveChatMessage(
                ChatMessageEntity(
                    chatId = chatId,
                    senderName = senderName,
                    packageName = packageName,
                    incomingText = incomingText,
                    replyText = replyText,
                    status = MessageStatus.PENDING_APPROVAL.name,
                    mediaType = mediaType,
                    responseTimeMs = System.currentTimeMillis() - startTimeMs,
                    tokensUsed = tokensUsed
                )
            )
            AutoReplyForegroundService.postAlertNotification(
                context,
                (chatId + "_approve").hashCode(),
                "রিপ্লাই অনুমোদন প্রয়োজন: $senderName",
                replyText
            )
            return
        }

        // Human-like 3–10 second random delay
        if (!skipDelay) {
            delay(Random.nextLong(3000L, 10001L))
        }
        // Re-check emergency stop after delay
        if (appPreferences.getSnapshot().emergencyStop) return

        val sent = NotificationActionCache.sendReply(context, chatId, replyText)
        val elapsed = System.currentTimeMillis() - startTimeMs
        val finalStatus = if (sent) statusOnSend else MessageStatus.FAILED

        updateContactMemory(
            chatId = chatId,
            senderName = senderName,
            packageName = packageName,
            incomingText = incomingText,
            replyText = if (sent) replyText else null,
            handoverPaused = handoverPaused,
            lastInterest = lastInterest
        )
        repository.recordDailyStats(tokensDelta = tokensUsed, replied = sent, received = false)
        repository.saveChatMessage(
            ChatMessageEntity(
                chatId = chatId,
                senderName = senderName,
                packageName = packageName,
                incomingText = incomingText,
                replyText = replyText,
                status = finalStatus.name,
                mediaType = mediaType,
                responseTimeMs = elapsed,
                tokensUsed = tokensUsed
            )
        )
        AutoReplyWidgetProvider.requestRefresh(context)
    }

    private suspend fun updateContactMemory(
        chatId: String,
        senderName: String,
        packageName: String,
        incomingText: String,
        replyText: String?,
        handoverPaused: Boolean = false,
        lastInterest: String = ""
    ) {
        val existing = contactMemoryDao.getByChatId(chatId)
        val now = System.currentTimeMillis()
        val turns = runCatching {
            json.decodeFromString<List<MemoryTurn>>(existing?.recentMessagesJson ?: "[]")
        }.getOrDefault(emptyList()).toMutableList()

        turns.add(MemoryTurn("USER", incomingText, now))
        if (!replyText.isNullOrBlank()) {
            turns.add(MemoryTurn("AI", replyText, now))
        }
        val trimmed = turns.takeLast(20)

        contactMemoryDao.upsert(
            ContactMemoryEntity(
                chatId = chatId,
                senderName = senderName,
                packageName = packageName,
                recentMessagesJson = json.encodeToString(trimmed),
                lastInterest = lastInterest.ifBlank { existing?.lastInterest.orEmpty() },
                lastMessageAt = now,
                lastRepliedAt = if (!replyText.isNullOrBlank()) now else (existing?.lastRepliedAt ?: 0L),
                greetedAt = existing?.greetedAt?.takeIf { it > 0L } ?: now,
                followUpSent = false,
                isHandoverPaused = handoverPaused || (existing?.isHandoverPaused ?: false)
            )
        )
    }

    suspend fun approveAndSendPending(messageId: Long, editedReply: String): Boolean {
        val msg = repository.getChatMessage(messageId) ?: return false
        val finalReply = safetyGuard.sanitizeOutgoingReply(editedReply)
        val sent = NotificationActionCache.sendReply(context, msg.chatId, finalReply)
        if (finalReply.trim() != msg.replyText.trim()) {
            repository.recordLearnedReply(
                query = msg.incomingText,
                aiOriginal = msg.replyText,
                editedReply = finalReply,
                source = "EDITED"
            )
        }
        repository.updateChatMessage(
            msg.copy(
                replyText = finalReply,
                status = if (sent) MessageStatus.REPLIED.name else MessageStatus.FAILED.name
            )
        )
        if (sent) {
            updateContactMemory(msg.chatId, msg.senderName, msg.packageName, msg.incomingText, finalReply)
            repository.recordDailyStats(tokensDelta = 0, replied = true, received = false)
            AutoReplyWidgetProvider.requestRefresh(context)
        }
        return sent
    }

    suspend fun rejectPending(messageId: Long) {
        val msg = repository.getChatMessage(messageId) ?: return
        repository.updateChatMessage(msg.copy(status = MessageStatus.REJECTED.name))
    }

    suspend fun sendManualReplyAndLearn(chatMessage: ChatMessageEntity, manualReply: String): Boolean {
        val finalReply = safetyGuard.sanitizeOutgoingReply(manualReply)
        val sent = NotificationActionCache.sendReply(context, chatMessage.chatId, finalReply)
        repository.recordLearnedReply(
            query = chatMessage.incomingText,
            aiOriginal = chatMessage.replyText,
            editedReply = finalReply,
            source = if (chatMessage.replyText.isBlank()) "MANUAL" else "EDITED"
        )
        repository.updateChatMessage(
            chatMessage.copy(
                replyText = finalReply,
                status = if (sent) MessageStatus.REPLIED.name else chatMessage.status
            )
        )
        if (sent) {
            updateContactMemory(chatMessage.chatId, chatMessage.senderName, chatMessage.packageName, chatMessage.incomingText, finalReply)
        }
        return sent
    }

    suspend fun testInPlayground(
        senderName: String,
        incomingText: String,
        history: List<MemoryTurn>
    ): Pair<String, String> {
        repository.ensureDefaultsSeeded()
        val settings = appPreferences.getSnapshot()
        val safety = safetyGuard.evaluateIncoming(senderName, "playground", incomingText, settings, contactRuleDao.getAllOnce())
        if (safety is SafetyDecision.Block) {
            return "ব্লকড (${safety.reasonBn})" to "ফিল্টারের কারণে কোনো উত্তর পাঠানো হয়নি।"
        }
        val allow = safety as SafetyDecision.Allow
        if (safetyGuard.isExplicitHandoverTrigger(allow.sanitizedText)) {
            return "HANDOVER" to "গ্রাহক মানুষের সহায়তা চেয়েছেন — আপনার কাছে জরুরি নোটিফিকেশন পাঠানো হবে।"
        }

        val tpl = quickTemplateDao.getEnabledOnce().firstOrNull { t ->
            t.keywords.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
                .any { allow.sanitizedText.lowercase().contains(it) }
        }
        if (tpl != null) {
            return "TEMPLATE" to tpl.replyText
        }

        val profile = repository.getProfileOrDefault()
        val systemPrompt = promptBuilder.buildSystemPrompt(
            profile = profile,
            knowledge = knowledgeDao.getAllOnce(),
            examples = exampleReplyDao.getAllOnce(),
            learned = learnedReplyDao.getRecent(),
            customerMessage = allow.sanitizedText,
            hasInjectionAttempt = allow.hasInjectionAttempt
        )
        val mem = ContactMemoryEntity(
            chatId = "playground",
            senderName = senderName,
            packageName = SupportedApps.WHATSAPP,
            recentMessagesJson = json.encodeToString(history.takeLast(20))
        )
        val userPrompt = promptBuilder.buildUserPrompt(senderName, mem, allow.sanitizedText, "TEXT")

        return when (val out = geminiApiClient.generateReply(systemPrompt, userPrompt)) {
            is GeminiCallOutcome.Success -> out.result.intent to safetyGuard.sanitizeOutgoingReply(out.result.reply)
            is GeminiCallOutcome.NoApiKey -> "NO_KEY" to out.message
            is GeminiCallOutcome.NetworkError -> "OFFLINE" to out.message
            is GeminiCallOutcome.ApiFailure -> "ERROR" to "Gemini ত্রুটি: ${out.message}"
        }
    }

    private fun enqueueOfflineWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<OfflineQueueWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "offline_queue_work",
            ExistingWorkPolicy.KEEP,
            req
        )
    }
}

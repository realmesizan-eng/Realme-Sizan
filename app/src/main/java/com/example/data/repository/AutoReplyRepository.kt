package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class FullBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val profile: BusinessProfileEntity? = null,
    val knowledge: List<KnowledgeItemEntity> = emptyList(),
    val examples: List<ExampleReplyEntity> = emptyList(),
    val learned: List<LearnedReplyEntity> = emptyList(),
    val templates: List<QuickTemplateEntity> = emptyList(),
    val rules: List<ContactRuleEntity> = emptyList(),
    val orders: List<OrderEntity> = emptyList(),
    val leads: List<LeadEntity> = emptyList(),
    val appModes: List<AppModeConfigEntity> = emptyList()
)

@Singleton
class AutoReplyRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val businessProfileDao: BusinessProfileDao,
    private val knowledgeDao: KnowledgeDao,
    private val exampleReplyDao: ExampleReplyDao,
    private val learnedReplyDao: LearnedReplyDao,
    private val contactMemoryDao: ContactMemoryDao,
    private val chatMessageDao: ChatMessageDao,
    private val orderDao: OrderDao,
    private val leadDao: LeadDao,
    private val quickTemplateDao: QuickTemplateDao,
    private val contactRuleDao: ContactRuleDao,
    private val appModeConfigDao: AppModeConfigDao,
    private val dailyTokenUsageDao: DailyTokenUsageDao,
    private val crashLogDao: CrashLogDao,
    private val appPreferences: AppPreferences,
    private val secureKeyStore: SecureKeyStore
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    val businessProfile: Flow<BusinessProfileEntity?> = businessProfileDao.observeProfile()
    val knowledgeItems: Flow<List<KnowledgeItemEntity>> = knowledgeDao.observeAll()
    val exampleReplies: Flow<List<ExampleReplyEntity>> = exampleReplyDao.observeAll()
    val learnedReplies: Flow<List<LearnedReplyEntity>> = learnedReplyDao.observeAll()
    val contactMemories: Flow<List<ContactMemoryEntity>> = contactMemoryDao.observeAll()
    val chatMessages: Flow<List<ChatMessageEntity>> = chatMessageDao.observeAll()
    val pendingApprovals: Flow<List<ChatMessageEntity>> = chatMessageDao.observePendingApprovals()
    val orders: Flow<List<OrderEntity>> = orderDao.observeAll()
    val leads: Flow<List<LeadEntity>> = leadDao.observeAll()
    val quickTemplates: Flow<List<QuickTemplateEntity>> = quickTemplateDao.observeAll()
    val contactRules: Flow<List<ContactRuleEntity>> = contactRuleDao.observeAll()
    val appModes: Flow<List<AppModeConfigEntity>> = appModeConfigDao.observeAll()
    val recentTokenUsage: Flow<List<DailyTokenUsageEntity>> = dailyTokenUsageDao.observeRecent()
    val crashLogs: Flow<List<CrashLogEntity>> = crashLogDao.observeAll()

    suspend fun ensureDefaultsSeeded() {
        if (businessProfileDao.getProfile() == null) {
            businessProfileDao.upsert(BusinessProfileEntity())
        }
        val existingModes = listOf(
            SupportedApps.WHATSAPP,
            SupportedApps.WHATSAPP_BUSINESS,
            SupportedApps.TIKTOK
        ).mapNotNull { appModeConfigDao.getForPackage(it) }
        if (existingModes.size < 3) {
            val defaults = listOf(
                AppModeConfigEntity(SupportedApps.WHATSAPP, "WhatsApp", AppMode.AUTO.name),
                AppModeConfigEntity(SupportedApps.WHATSAPP_BUSINESS, "WhatsApp Business", AppMode.AUTO.name),
                AppModeConfigEntity(SupportedApps.TIKTOK, "TikTok", AppMode.AUTO.name)
            )
            defaults.forEach { def ->
                if (appModeConfigDao.getForPackage(def.packageName) == null) {
                    appModeConfigDao.upsert(def)
                }
            }
        }
        // Seed 2 starter templates if empty
        if (quickTemplateDao.getEnabledOnce().isEmpty()) {
            quickTemplateDao.insert(
                QuickTemplateEntity(
                    keywords = "দাম,price,কত টাকা,রেট",
                    replyText = "আমাদের পণ্যের দাম জানতে অনুগ্রহ করে পণ্যের নাম বলুন অথবা ক্যাটালগ দেখুন।"
                )
            )
            quickTemplateDao.insert(
                QuickTemplateEntity(
                    keywords = "ডেলিভারি,delivery,চার্জ,কুরিয়ার",
                    replyText = "ঢাকার ভেতরে ডেলিভারি চার্জ ৬০ টাকা এবং ঢাকার বাইরে ১২০ টাকা। ২৪-৭২ ঘণ্টার মধ্যে ডেলিভারি।"
                )
            )
        }
    }

    suspend fun getProfileOrDefault(): BusinessProfileEntity =
        businessProfileDao.getProfile() ?: BusinessProfileEntity().also { businessProfileDao.upsert(it) }

    suspend fun saveBusinessProfile(profile: BusinessProfileEntity) = businessProfileDao.upsert(profile)

    suspend fun addKnowledge(title: String, category: String, content: String, source: String = "টেক্সট") {
        knowledgeDao.insert(KnowledgeItemEntity(title = title, category = category, content = content, sourceType = source))
    }

    suspend fun updateKnowledge(item: KnowledgeItemEntity) = knowledgeDao.update(item)
    suspend fun deleteKnowledge(id: Long) = knowledgeDao.deleteById(id)

    suspend fun importKnowledgeFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val name = uri.lastPathSegment ?: "ফাইল"
            if (mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", ignoreCase = true)) {
                PDFBoxResourceLoader.init(context)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    PDDocument.load(stream).use { doc ->
                        val text = PDFTextStripper().getText(doc).trim()
                        if (text.isNotBlank()) {
                            val chunks = text.chunked(1200)
                            val items = chunks.mapIndexed { idx, chunk ->
                                KnowledgeItemEntity(
                                    title = "$name (অংশ ${idx + 1})",
                                    category = "FAQ",
                                    content = chunk,
                                    sourceType = "PDF"
                                )
                            }
                            knowledgeDao.insertAll(items)
                            return@runCatching items.size
                        }
                    }
                }
                0
            } else {
                val lines = mutableListOf<String>()
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream)).use { reader ->
                        reader.forEachLine { if (it.isNotBlank()) lines.add(it) }
                    }
                }
                if (name.endsWith(".csv", ignoreCase = true) || mime.contains("csv", ignoreCase = true)) {
                    val items = lines.drop(if (lines.size > 1) 1 else 0).mapIndexed { idx, line ->
                        val cols = line.split(",").map { it.trim().trim('"') }
                        val title = cols.getOrNull(0).orEmpty().ifBlank { "CSV আইটেম ${idx + 1}" }
                        val category = cols.getOrNull(1).orEmpty().ifBlank { "পণ্য ও দাম" }
                        val content = cols.drop(2).joinToString(" | ").ifBlank { line }
                        KnowledgeItemEntity(
                            title = title,
                            category = category,
                            content = content,
                            sourceType = "CSV"
                        )
                    }
                    knowledgeDao.insertAll(items)
                    items.size
                } else {
                    val text = lines.joinToString("\n").trim()
                    if (text.isNotBlank()) {
                        val chunks = text.chunked(1200)
                        val items = chunks.mapIndexed { idx, chunk ->
                            KnowledgeItemEntity(
                                title = "$name (${idx + 1})",
                                category = "FAQ",
                                content = chunk,
                                sourceType = "TXT"
                            )
                        }
                        knowledgeDao.insertAll(items)
                        items.size
                    } else 0
                }
            }
        }
    }

    suspend fun addExample(question: String, reply: String) {
        exampleReplyDao.insert(ExampleReplyEntity(customerQuestion = question, idealReply = reply))
    }

    suspend fun deleteExample(id: Long) = exampleReplyDao.deleteById(id)

    suspend fun recordLearnedReply(query: String, aiOriginal: String, editedReply: String, source: String = "EDITED") {
        if (editedReply.isBlank()) return
        learnedReplyDao.insert(
            LearnedReplyEntity(
                customerQuery = query,
                aiOriginalReply = aiOriginal,
                ownerEditedReply = editedReply,
                source = source
            )
        )
    }

    suspend fun updateLearnedReply(item: LearnedReplyEntity) = learnedReplyDao.update(item)
    suspend fun deleteLearnedReply(id: Long) = learnedReplyDao.deleteById(id)

    suspend fun clearContactMemory(chatId: String) = contactMemoryDao.deleteByChatId(chatId)
    suspend fun resumeContactHandover(chatId: String) {
        val mem = contactMemoryDao.getByChatId(chatId) ?: return
        contactMemoryDao.upsert(mem.copy(isHandoverPaused = false))
    }

    suspend fun saveChatMessage(msg: ChatMessageEntity): Long = chatMessageDao.insert(msg)
    suspend fun updateChatMessage(msg: ChatMessageEntity) = chatMessageDao.update(msg)
    suspend fun getChatMessage(id: Long): ChatMessageEntity? = chatMessageDao.getById(id)
    suspend fun getQueuedOfflineMessages(): List<ChatMessageEntity> = chatMessageDao.getQueuedOffline()

    suspend fun insertOrder(order: OrderEntity): Long = orderDao.insert(order)
    suspend fun updateOrderStatus(order: OrderEntity, newStatus: OrderStatus) =
        orderDao.update(order.copy(status = newStatus.name))
    suspend fun deleteOrder(id: Long) = orderDao.deleteById(id)

    suspend fun upsertLead(chatId: String, senderName: String, pkg: String, interest: String, phone: String = "") {
        val existing = leadDao.getByChatId(chatId)
        if (existing != null) {
            leadDao.update(
                existing.copy(
                    interestSummary = interest.ifBlank { existing.interestSummary },
                    phone = phone.ifBlank { existing.phone }
                )
            )
        } else {
            leadDao.insert(
                LeadEntity(
                    chatId = chatId,
                    customerName = senderName,
                    packageName = pkg,
                    interestSummary = interest.ifBlank { "পণ্যে আগ্রহী" },
                    phone = phone
                )
            )
        }
    }

    suspend fun updateLeadStatus(lead: LeadEntity, newStatus: LeadStatus) =
        leadDao.update(lead.copy(status = newStatus.name))
    suspend fun deleteLead(id: Long) = leadDao.deleteById(id)

    suspend fun addTemplate(keywords: String, reply: String) {
        quickTemplateDao.insert(QuickTemplateEntity(keywords = keywords, replyText = reply))
    }

    suspend fun toggleTemplate(template: QuickTemplateEntity) =
        quickTemplateDao.update(template.copy(isEnabled = !template.isEnabled))

    suspend fun deleteTemplate(id: Long) = quickTemplateDao.deleteById(id)

    suspend fun addContactRule(nameOrId: String, type: RuleType) {
        contactRuleDao.insert(ContactRuleEntity(nameOrId = nameOrId.trim(), ruleType = type.name))
    }

    suspend fun deleteContactRule(id: Long) = contactRuleDao.deleteById(id)

    suspend fun setAppMode(packageName: String, mode: AppMode) {
        appModeConfigDao.upsert(
            AppModeConfigEntity(
                packageName = packageName,
                displayName = SupportedApps.displayName(packageName),
                mode = mode.name
            )
        )
    }

    suspend fun getAppMode(packageName: String): AppMode {
        val cfg = appModeConfigDao.getForPackage(packageName) ?: return AppMode.AUTO
        return runCatching { AppMode.valueOf(cfg.mode) }.getOrDefault(AppMode.AUTO)
    }

    suspend fun recordDailyStats(tokensDelta: Int, replied: Boolean, received: Boolean) {
        val today = LocalDate.now().toString()
        val current = dailyTokenUsageDao.getForDate(today) ?: DailyTokenUsageEntity(dateKey = today)
        dailyTokenUsageDao.upsert(
            current.copy(
                tokensUsed = current.tokensUsed + tokensDelta,
                repliesSent = current.repliesSent + if (replied) 1 else 0,
                messagesReceived = current.messagesReceived + if (received) 1 else 0
            )
        )
    }

    suspend fun getTodayUsage(): DailyTokenUsageEntity {
        val today = LocalDate.now().toString()
        return dailyTokenUsageDao.getForDate(today) ?: DailyTokenUsageEntity(dateKey = today)
    }

    suspend fun logCrash(threadName: String, message: String, stackTrace: String) {
        crashLogDao.insert(
            CrashLogEntity(
                threadName = threadName,
                message = message,
                stackTrace = stackTrace.take(3000)
            )
        )
    }

    suspend fun clearCrashLogs() = crashLogDao.clearAll()

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val payload = FullBackupPayload(
            profile = businessProfileDao.getProfile(),
            knowledge = knowledgeDao.getAllOnce(),
            examples = exampleReplyDao.getAllOnce(),
            learned = learnedReplyDao.getRecent(),
            templates = quickTemplateDao.getEnabledOnce(),
            rules = contactRuleDao.getAllOnce(),
            orders = orderDao.getAllOnce(),
            leads = leadDao.getAllOnce(),
            appModes = listOf(
                SupportedApps.WHATSAPP,
                SupportedApps.WHATSAPP_BUSINESS,
                SupportedApps.TIKTOK
            ).mapNotNull { appModeConfigDao.getForPackage(it) }
        )
        json.encodeToString(payload)
    }

    suspend fun restoreBackupJson(rawJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<FullBackupPayload>(rawJson)
            payload.profile?.let { businessProfileDao.upsert(it) }
            if (payload.knowledge.isNotEmpty()) knowledgeDao.insertAll(payload.knowledge)
            payload.examples.forEach { exampleReplyDao.insert(it) }
            payload.learned.forEach { learnedReplyDao.insert(it) }
            payload.templates.forEach { quickTemplateDao.insert(it) }
            payload.rules.forEach { contactRuleDao.insert(it) }
            payload.orders.forEach { orderDao.insert(it) }
            payload.leads.forEach { leadDao.insert(it) }
            if (payload.appModes.isNotEmpty()) appModeConfigDao.upsertAll(payload.appModes)
        }
    }

    suspend fun buildOrdersCsv(): String = withContext(Dispatchers.IO) {
        val all = orderDao.getAllOnce()
        val sb = StringBuilder("ID,CustomerName,Phone,Address,Product,Quantity,Note,Status,CreatedAt\n")
        all.forEach { o ->
            sb.append("${o.id},\"${o.customerName}\",\"${o.phone}\",\"${o.address}\",\"${o.product}\",\"${o.quantity}\",\"${o.note}\",${o.status},${o.createdAt}\n")
        }
        sb.toString()
    }

    suspend fun buildLeadsCsv(): String = withContext(Dispatchers.IO) {
        val all = leadDao.getAllOnce()
        val sb = StringBuilder("ID,CustomerName,Platform,Phone,Interest,Status,CreatedAt\n")
        all.forEach { l ->
            sb.append("${l.id},\"${l.customerName}\",${SupportedApps.displayName(l.packageName)},\"${l.phone}\",\"${l.interestSummary}\",${l.status},${l.createdAt}\n")
        }
        sb.toString()
    }

    suspend fun clearAllAppData() {
        knowledgeDao.clearAll()
        exampleReplyDao.clearAll()
        learnedReplyDao.clearAll()
        contactMemoryDao.clearAll()
        chatMessageDao.clearAll()
        orderDao.clearAll()
        leadDao.clearAll()
        quickTemplateDao.clearAll()
        contactRuleDao.clearAll()
        dailyTokenUsageDao.clearAll()
        crashLogDao.clearAll()
        secureKeyStore.clearAll()
        appPreferences.clearAll()
        ensureDefaultsSeeded()
    }
}

package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object SupportedApps {
    const val WHATSAPP = "com.whatsapp"
    const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val TIKTOK = "com.zhiliaoapp.musically"

    val ALL = setOf(WHATSAPP, WHATSAPP_BUSINESS, TIKTOK)

    fun displayName(pkg: String): String = when (pkg) {
        WHATSAPP -> "WhatsApp"
        WHATSAPP_BUSINESS -> "WhatsApp Business"
        TIKTOK -> "TikTok"
        else -> pkg
    }
}

enum class AppMode(val labelBn: String) {
    AUTO("অটো রিপ্লাই"),
    APPROVE_FIRST("অনুমোদন সাপেক্ষে"),
    OFF("বন্ধ")
}

enum class MessageStatus(val labelBn: String) {
    REPLIED("রিপ্লাই সম্পন্ন"),
    PENDING_APPROVAL("অনুমোদনের অপেক্ষায়"),
    QUEUED_OFFLINE("অফলাইন কিউ"),
    IGNORED_SPAM("স্প্যাম/ফিল্টার"),
    HANDOVER("হ্যান্ডওভার (মানুষ)"),
    UNKNOWN_ESCALATED("অজানা প্রশ্ন"),
    REJECTED("বাতিল"),
    FAILED("ব্যর্থ")
}

enum class OrderStatus(val labelBn: String) {
    NEW("নতুন"),
    CONFIRMED("কনফার্মড"),
    SHIPPED("ডেলিভারি চলছে"),
    DELIVERED("সম্পন্ন"),
    CANCELLED("বাতিল")
}

enum class LeadStatus(val labelBn: String) {
    NEW("নতুন"),
    CONTACTED("যোগাযোগ হয়েছে"),
    CONVERTED("অর্ডার করেছে"),
    CLOSED("বন্ধ")
}

enum class RuleType(val labelBn: String) {
    BLACKLIST("ব্ল্যাকলিস্ট"),
    WHITELIST("হোয়াইটলিস্ট")
}

@Serializable
@Entity(tableName = "business_profile")
data class BusinessProfileEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "আমার অনলাইন শপ",
    val businessType: String = "ই-কমার্স ও অনলাইন ব্যবসা",
    val tone: String = "বন্ধুত্বপূর্ণ ও ভদ্র",
    val languageMode: String = "গ্রাহকের ভাষা অনুযায়ী অটো",
    val emojiLevel: String = "কম",
    val customInstructions: String = "সর্বদা বিনয়ী থাকবেন এবং অযথা দীর্ঘ উত্তর দেবেন না।",
    val greetingMessage: String = "আসসালামু আলাইকুম! আমাদের পেজে স্বাগতম। কীভাবে সাহায্য করতে পারি?",
    val awayMessage: String = "এখন আমাদের অফিস সময় শেষ। সকাল ১০টার পর দ্রুত উত্তর দেওয়া হবে।"
)

@Serializable
@Entity(tableName = "knowledge_items")
data class KnowledgeItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val content: String,
    val sourceType: String = "টেক্সট",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "example_replies")
data class ExampleReplyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerQuestion: String,
    val idealReply: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "learned_replies")
data class LearnedReplyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerQuery: String,
    val aiOriginalReply: String,
    val ownerEditedReply: String,
    val source: String = "EDITED",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class MemoryTurn(
    val role: String,
    val text: String,
    val time: Long
)

@Serializable
@Entity(tableName = "contact_memories")
data class ContactMemoryEntity(
    @PrimaryKey val chatId: String,
    val senderName: String,
    val packageName: String,
    val recentMessagesJson: String = "[]",
    val lastInterest: String = "",
    val lastMessageAt: Long = 0L,
    val lastRepliedAt: Long = 0L,
    val greetedAt: Long = 0L,
    val followUpSent: Boolean = false,
    val isHandoverPaused: Boolean = false
)

@Serializable
@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: String,
    val senderName: String,
    val packageName: String,
    val incomingText: String,
    val replyText: String = "",
    val status: String = MessageStatus.REPLIED.name,
    val mediaType: String = "TEXT",
    val responseTimeMs: Long = 0L,
    val tokensUsed: Int = 0,
    val isFollowUp: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: String,
    val customerName: String,
    val phone: String,
    val address: String,
    val product: String,
    val quantity: String,
    val note: String = "",
    val status: String = OrderStatus.NEW.name,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "leads")
data class LeadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: String,
    val customerName: String,
    val packageName: String,
    val interestSummary: String,
    val phone: String = "",
    val status: String = LeadStatus.NEW.name,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "quick_templates")
data class QuickTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keywords: String,
    val replyText: String,
    val isEnabled: Boolean = true
)

@Serializable
@Entity(tableName = "contact_rules")
data class ContactRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameOrId: String,
    val ruleType: String = RuleType.BLACKLIST.name,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "app_mode_configs")
data class AppModeConfigEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val mode: String = AppMode.AUTO.name
)

@Serializable
@Entity(tableName = "daily_token_usage")
data class DailyTokenUsageEntity(
    @PrimaryKey val dateKey: String,
    val tokensUsed: Int = 0,
    val repliesSent: Int = 0,
    val messagesReceived: Int = 0
)

@Serializable
@Entity(tableName = "crash_logs")
data class CrashLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val threadName: String,
    val message: String,
    val stackTrace: String
)

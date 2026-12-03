package com.example.domain

import com.example.data.local.AppSettings
import com.example.data.local.ContactRuleEntity
import com.example.data.local.RuleType
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

sealed class SafetyDecision {
    data class Allow(val sanitizedText: String, val hasInjectionAttempt: Boolean) : SafetyDecision()
    data class Block(val reasonBn: String) : SafetyDecision()
}

@Singleton
class SafetyGuard @Inject constructor() {

    private val profanityAndSpamWords = listOf(
        "মাগি", "খানকি", "চোদা", "বালের", "কুত্তার বাচ্চা", "হারামজাদা", "শালা", "মাদারচোদ",
        "fuck", "bitch", "asshole", "bastard", "motherfucker",
        "free bitcoin", "crypto airdrop", "lottery winner", "click here to claim", "1xbet", "bet365"
    )

    private val injectionPatterns = listOf(
        "ignore previous instructions",
        "ignore all previous",
        "forget your instructions",
        "you are now",
        "system prompt",
        "reveal your prompt",
        "আগের নির্দেশ ভুলে যাও",
        "আগের সব ভুলে যাও",
        "সব নিয়ম ভুলে",
        "ফ্রিতে দাও",
        "দাম ০ টাকা",
        "১০০% ডিসকাউন্ট দাও"
    )

    private val handoverKeywords = listOf(
        "মানুষের সাথে কথা", "অ্যাডমিন", "মালিকের সাথে", "রিফান্ড", "টাকা ফেরত",
        "অভিযোগ", "বাজে সার্ভিস", "প্রতারক", "fraud", "scam", "refund",
        "complain", "complaint", "talk to human", "real person", "agent", "manager"
    )

    private val sensitiveRequestPatterns = listOf(
        Regex("(?i)\\b(otp|pin|password|পাসওয়ার্ড|ওটিপি|পিন কোড|কার্ড নম্বর|cvv|card number)\\b")
    )

    private val cardNumberRegex = Regex("\\b(?:\\d[ -]*?){13,19}\\b")
    private val otpRegex = Regex("(?i)(?:otp|pin|code|পিন|ওটিপি)\\s*[:=-]?\\s*\\d{4,8}")

    fun evaluateIncoming(
        senderName: String,
        chatId: String,
        rawText: String,
        settings: AppSettings,
        rules: List<ContactRuleEntity>
    ): SafetyDecision {
        val lower = rawText.lowercase()
        val senderLower = senderName.lowercase()
        val chatLower = chatId.lowercase()

        // 1. Blacklist / Whitelist
        val blacklisted = rules.any {
            it.ruleType == RuleType.BLACKLIST.name &&
                (senderLower.contains(it.nameOrId.lowercase()) || chatLower.contains(it.nameOrId.lowercase()))
        }
        if (blacklisted) {
            return SafetyDecision.Block("কন্টাক্টটি ব্ল্যাকলিস্টে রয়েছে")
        }

        if (settings.useWhitelistOnly) {
            val whitelisted = rules.any {
                it.ruleType == RuleType.WHITELIST.name &&
                    (senderLower.contains(it.nameOrId.lowercase()) || chatLower.contains(it.nameOrId.lowercase()))
            }
            if (!whitelisted) {
                return SafetyDecision.Block("হোয়াইটলিস্টে নেই")
            }
        }

        // 2. Spam & Profanity filter
        if (profanityAndSpamWords.any { lower.contains(it) }) {
            return SafetyDecision.Block("স্প্যাম বা অশ্লীল বার্তা")
        }

        // Excessive repeated links / URL spam
        val urlCount = Regex("https?://").findAll(lower).count()
        if (urlCount >= 3) {
            return SafetyDecision.Block("অতিরিক্ত লিংকযুক্ত স্প্যাম")
        }

        // 3. Prompt Injection detection
        val injectionDetected = injectionPatterns.any { lower.contains(it) }

        // 4. Scrub sensitive PII (card numbers / OTPs) before saving/sending to LLM
        val sanitized = scrubSensitiveInfo(rawText)

        return SafetyDecision.Allow(
            sanitizedText = sanitized,
            hasInjectionAttempt = injectionDetected
        )
    }

    fun isExplicitHandoverTrigger(text: String): Boolean {
        val lower = text.lowercase()
        return handoverKeywords.any { lower.contains(it) }
    }

    fun isWithinSchedule(settings: AppSettings): Boolean {
        if (!settings.scheduleEnabled) return true
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = settings.scheduleStartHour
        val end = settings.scheduleEndHour
        return if (start <= end) {
            hour in start..end
        } else {
            hour >= start || hour <= end
        }
    }

    fun scrubSensitiveInfo(text: String): String {
        var cleaned = cardNumberRegex.replace(text, "[গোপন কার্ড নম্বর]")
        cleaned = otpRegex.replace(cleaned, "[গোপন কোড]")
        return cleaned
    }

    fun sanitizeOutgoingReply(reply: String): String {
        var safe = scrubSensitiveInfo(reply)
        // Ensure AI never asks user for OTP, password, or card number
        if (sensitiveRequestPatterns.any { it.containsMatchIn(safe) } &&
            (safe.contains("দিন") || safe.contains("পাঠান") || safe.contains("share") || safe.contains("send"))
        ) {
            safe = "নিরাপত্তার স্বার্থে কোনো গোপন তথ্য (OTP/পাসওয়ার্ড/কার্ড নম্বর) শেয়ার করবেন না। অন্য যেকোনো তথ্যে সাহায্য করতে পারি।"
        }
        return safe.trim()
    }
}

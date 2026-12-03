package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessProfileDao {
    @Query("SELECT * FROM business_profile WHERE id = 1")
    fun observeProfile(): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profile WHERE id = 1")
    suspend fun getProfile(): BusinessProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: BusinessProfileEntity)
}

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM knowledge_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<KnowledgeItemEntity>>

    @Query("SELECT * FROM knowledge_items ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<KnowledgeItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: KnowledgeItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<KnowledgeItemEntity>)

    @Update
    suspend fun update(item: KnowledgeItemEntity)

    @Query("DELETE FROM knowledge_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM knowledge_items")
    suspend fun clearAll()
}

@Dao
interface ExampleReplyDao {
    @Query("SELECT * FROM example_replies ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ExampleReplyEntity>>

    @Query("SELECT * FROM example_replies ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<ExampleReplyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ExampleReplyEntity): Long

    @Query("DELETE FROM example_replies WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM example_replies")
    suspend fun clearAll()
}

@Dao
interface LearnedReplyDao {
    @Query("SELECT * FROM learned_replies ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LearnedReplyEntity>>

    @Query("SELECT * FROM learned_replies ORDER BY createdAt DESC LIMIT 25")
    suspend fun getRecent(): List<LearnedReplyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LearnedReplyEntity): Long

    @Update
    suspend fun update(item: LearnedReplyEntity)

    @Query("DELETE FROM learned_replies WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM learned_replies")
    suspend fun clearAll()
}

@Dao
interface ContactMemoryDao {
    @Query("SELECT * FROM contact_memories ORDER BY lastMessageAt DESC")
    fun observeAll(): Flow<List<ContactMemoryEntity>>

    @Query("SELECT * FROM contact_memories WHERE chatId = :chatId")
    suspend fun getByChatId(chatId: String): ContactMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: ContactMemoryEntity)

    @Query("SELECT * FROM contact_memories WHERE followUpSent = 0 AND isHandoverPaused = 0 AND lastRepliedAt > 0 AND lastRepliedAt < :cutoffMs")
    suspend fun getFollowUpCandidates(cutoffMs: Long): List<ContactMemoryEntity>

    @Query("DELETE FROM contact_memories WHERE chatId = :chatId")
    suspend fun deleteByChatId(chatId: String)

    @Query("DELETE FROM contact_memories")
    suspend fun clearAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE status = 'PENDING_APPROVAL' ORDER BY timestamp DESC")
    fun observePendingApprovals(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE status = 'QUEUED_OFFLINE' ORDER BY timestamp ASC")
    suspend fun getQueuedOffline(): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE id = :id")
    suspend fun getById(id: Long): ChatMessageEntity?

    @Query("SELECT * FROM chat_messages WHERE timestamp >= :sinceMs ORDER BY timestamp DESC")
    fun observeSince(sinceMs: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE status = 'REPLIED' AND timestamp >= :sinceMs")
    suspend fun countRepliesSince(sinceMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Update
    suspend fun update(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE createdAt >= :sinceMs")
    fun observeSince(sinceMs: Long): Flow<List<OrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(order: OrderEntity): Long

    @Update
    suspend fun update(order: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM orders")
    suspend fun clearAll()
}

@Dao
interface LeadDao {
    @Query("SELECT * FROM leads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LeadEntity>>

    @Query("SELECT * FROM leads ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<LeadEntity>

    @Query("SELECT * FROM leads WHERE chatId = :chatId LIMIT 1")
    suspend fun getByChatId(chatId: String): LeadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(lead: LeadEntity): Long

    @Update
    suspend fun update(lead: LeadEntity)

    @Query("DELETE FROM leads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM leads")
    suspend fun clearAll()
}

@Dao
interface QuickTemplateDao {
    @Query("SELECT * FROM quick_templates ORDER BY id DESC")
    fun observeAll(): Flow<List<QuickTemplateEntity>>

    @Query("SELECT * FROM quick_templates WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<QuickTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: QuickTemplateEntity): Long

    @Update
    suspend fun update(template: QuickTemplateEntity)

    @Query("DELETE FROM quick_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM quick_templates")
    suspend fun clearAll()
}

@Dao
interface ContactRuleDao {
    @Query("SELECT * FROM contact_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ContactRuleEntity>>

    @Query("SELECT * FROM contact_rules")
    suspend fun getAllOnce(): List<ContactRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: ContactRuleEntity): Long

    @Query("DELETE FROM contact_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM contact_rules")
    suspend fun clearAll()
}

@Dao
interface AppModeConfigDao {
    @Query("SELECT * FROM app_mode_configs")
    fun observeAll(): Flow<List<AppModeConfigEntity>>

    @Query("SELECT * FROM app_mode_configs WHERE packageName = :pkg")
    suspend fun getForPackage(pkg: String): AppModeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: AppModeConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(configs: List<AppModeConfigEntity>)
}

@Dao
interface DailyTokenUsageDao {
    @Query("SELECT * FROM daily_token_usage ORDER BY dateKey DESC LIMIT 14")
    fun observeRecent(): Flow<List<DailyTokenUsageEntity>>

    @Query("SELECT * FROM daily_token_usage WHERE dateKey = :dateKey")
    fun observeForDate(dateKey: String): Flow<DailyTokenUsageEntity?>

    @Query("SELECT * FROM daily_token_usage WHERE dateKey = :dateKey")
    suspend fun getForDate(dateKey: String): DailyTokenUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(usage: DailyTokenUsageEntity)

    @Query("DELETE FROM daily_token_usage")
    suspend fun clearAll()
}

@Dao
interface CrashLogDao {
    @Query("SELECT * FROM crash_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeAll(): Flow<List<CrashLogEntity>>

    @Insert
    suspend fun insert(log: CrashLogEntity)

    @Query("DELETE FROM crash_logs")
    suspend fun clearAll()
}

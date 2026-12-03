package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        BusinessProfileEntity::class,
        KnowledgeItemEntity::class,
        ExampleReplyEntity::class,
        LearnedReplyEntity::class,
        ContactMemoryEntity::class,
        ChatMessageEntity::class,
        OrderEntity::class,
        LeadEntity::class,
        QuickTemplateEntity::class,
        ContactRuleEntity::class,
        AppModeConfigEntity::class,
        DailyTokenUsageEntity::class,
        CrashLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AutoReplyDatabase : RoomDatabase() {
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun exampleReplyDao(): ExampleReplyDao
    abstract fun learnedReplyDao(): LearnedReplyDao
    abstract fun contactMemoryDao(): ContactMemoryDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun orderDao(): OrderDao
    abstract fun leadDao(): LeadDao
    abstract fun quickTemplateDao(): QuickTemplateDao
    abstract fun contactRuleDao(): ContactRuleDao
    abstract fun appModeConfigDao(): AppModeConfigDao
    abstract fun dailyTokenUsageDao(): DailyTokenUsageDao
    abstract fun crashLogDao(): CrashLogDao
}

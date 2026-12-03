package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AutoReplyDatabase {
        return Room.databaseBuilder(
            context,
            AutoReplyDatabase::class.java,
            "autoreply_ai.db"
        ).fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides fun provideBusinessProfileDao(db: AutoReplyDatabase): BusinessProfileDao = db.businessProfileDao()
    @Provides fun provideKnowledgeDao(db: AutoReplyDatabase): KnowledgeDao = db.knowledgeDao()
    @Provides fun provideExampleReplyDao(db: AutoReplyDatabase): ExampleReplyDao = db.exampleReplyDao()
    @Provides fun provideLearnedReplyDao(db: AutoReplyDatabase): LearnedReplyDao = db.learnedReplyDao()
    @Provides fun provideContactMemoryDao(db: AutoReplyDatabase): ContactMemoryDao = db.contactMemoryDao()
    @Provides fun provideChatMessageDao(db: AutoReplyDatabase): ChatMessageDao = db.chatMessageDao()
    @Provides fun provideOrderDao(db: AutoReplyDatabase): OrderDao = db.orderDao()
    @Provides fun provideLeadDao(db: AutoReplyDatabase): LeadDao = db.leadDao()
    @Provides fun provideQuickTemplateDao(db: AutoReplyDatabase): QuickTemplateDao = db.quickTemplateDao()
    @Provides fun provideContactRuleDao(db: AutoReplyDatabase): ContactRuleDao = db.contactRuleDao()
    @Provides fun provideAppModeConfigDao(db: AutoReplyDatabase): AppModeConfigDao = db.appModeConfigDao()
    @Provides fun provideDailyTokenUsageDao(db: AutoReplyDatabase): DailyTokenUsageDao = db.dailyTokenUsageDao()
    @Provides fun provideCrashLogDao(db: AutoReplyDatabase): CrashLogDao = db.crashLogDao()

    @Provides
    @Singleton
    fun provideSecureKeyStore(@ApplicationContext context: Context): SecureKeyStore =
        SecureKeyStore(context)

    @Provides
    @Singleton
    fun provideAppPreferences(@ApplicationContext context: Context): AppPreferences =
        AppPreferences(context)

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

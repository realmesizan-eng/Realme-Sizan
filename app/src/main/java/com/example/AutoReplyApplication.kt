package com.example

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.repository.AutoReplyRepository
import com.example.service.FollowUpWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class AutoReplyApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var repository: AutoReplyRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        appScope.launch {
            repository.ensureDefaultsSeeded()
        }
        val followUpReq = PeriodicWorkRequestBuilder<FollowUpWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "followup_periodic_work",
            ExistingPeriodicWorkPolicy.KEEP,
            followUpReq
        )
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            runCatching {
                runBlocking(Dispatchers.IO) {
                    repository.logCrash(
                        threadName = thread.name,
                        message = throwable.message ?: throwable.javaClass.simpleName,
                        stackTrace = sw.toString()
                    )
                }
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}

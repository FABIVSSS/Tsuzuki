package com.tsuzuki.app.data

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

class ChapterRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repo = MangaRepository.getInstance(applicationContext)
        val currentState = repo.state.value
        val freq = currentState.autoRefreshFrequency
        if (freq == AutoRefreshFrequency.OFF || !currentState.weeklyAutoRefreshEnabled) {
            return Result.success()
        }

        val muApi = MangaUpdatesApi()
        // Only refresh READING entries that are not already marked finished/cancelled on MangaUpdates
        val targets = currentState.library.filter { item ->
            item.status == ReadingStatus.READING &&
                item.externalPublicationStatus != "FINISHED" &&
                item.externalPublicationStatus != "CANCELLED"
        }
        if (targets.isEmpty()) {
            repo.markWeeklyRefreshDone()
            return Result.success()
        }

        for (item in targets) {
            try {
                val info = muApi.findLatestChaptersFor(
                    title = item.title,
                    nativeTitle = item.nativeTitle,
                    knownMuId = item.mangaUpdatesId
                )
                if (info != null) {
                    repo.updateExternalChapters(
                        mangaId = item.id,
                        muId = info.seriesId,
                        chapters = info.latestChapters,
                        publicationStatus = info.publicationStatus
                    )
                }
            } catch (_: Exception) {
            }
            delay(300)
        }

        repo.markWeeklyRefreshDone()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "tsuzuki_weekly_mu_refresh"

        fun schedule(context: Context, frequency: AutoRefreshFrequency) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (frequency == AutoRefreshFrequency.OFF || frequency.intervalDays <= 0L) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<ChapterRefreshWorker>(
                frequency.intervalDays,
                TimeUnit.DAYS
            )
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }

        fun shouldRunCatchUpNow(lastRefreshAt: Long, frequency: AutoRefreshFrequency): Boolean {
            if (frequency == AutoRefreshFrequency.OFF || lastRefreshAt <= 0L) return false
            val intervalMs = frequency.intervalDays * 24L * 60L * 60L * 1000L
            return (System.currentTimeMillis() - lastRefreshAt) >= intervalMs
        }
    }
}

package com.tsuzuki.app.data

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

class ChapterRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repo = MangaRepository.getInstance(applicationContext)
        val currentState = repo.state.value
        if (!currentState.weeklyAutoRefreshEnabled) {
            return Result.success()
        }

        val muApi = MangaUpdatesApi()
        val targets = currentState.library.filter { item ->
            item.status == ReadingStatus.READING && item.customTotalChapters == null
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
                    repo.updateExternalChapters(item.id, info.seriesId, info.latestChapters, info.publicationStatus)
                }
            } catch (_: Exception) {
            }
            delay(350)
        }

        repo.markWeeklyRefreshDone()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "tsuzuki_weekly_mu_refresh"

        fun scheduleWeeklyMonday(context: Context) {
            val delayMs = millisUntilNextMondayMorning()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ChapterRefreshWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }

        fun millisUntilNextMondayMorning(): Long {
            val now = ZonedDateTime.now()
            var nextMonday = now
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
                .withHour(9)
                .withMinute(0)
                .withSecond(0)
                .withNano(0)
            if (!nextMonday.isAfter(now)) {
                nextMonday = nextMonday.plusWeeks(1)
            }
            return Duration.between(now, nextMonday).toMillis().coerceAtLeast(60_000L)
        }

        fun shouldRunCatchUpNow(lastRefreshAt: Long): Boolean {
            if (lastRefreshAt <= 0L) return false
            val now = ZonedDateTime.now()
            val thisMondayMorning = now
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .withHour(9)
                .withMinute(0)
                .withSecond(0)
                .withNano(0)
            val reference = if (now.isBefore(thisMondayMorning)) {
                thisMondayMorning.minusWeeks(1)
            } else {
                thisMondayMorning
            }
            return lastRefreshAt < reference.toInstant().toEpochMilli()
        }
    }
}

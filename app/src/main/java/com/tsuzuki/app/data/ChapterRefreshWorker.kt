package com.tsuzuki.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.tsuzuki.app.MainActivity
import com.tsuzuki.app.R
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
        val targets = currentState.library.filter { item ->
            val activeReading = item.status == ReadingStatus.READING &&
                item.externalPublicationStatus != "FINISHED" &&
                item.externalPublicationStatus != "CANCELLED"
            val missingTotal = item.status != ReadingStatus.DROPPED &&
                item.effectiveTotalChapters == null &&
                item.customTotalChapters == null
            activeReading || missingTotal
        }
        if (targets.isEmpty()) {
            repo.markWeeklyRefreshDone()
            return Result.success()
        }

        val newChapterUpdates = mutableListOf<Triple<String, Int, Int>>()

        for (item in targets) {
            try {
                val info = muApi.findLatestChaptersFor(
                    title = item.title,
                    romajiTitle = item.romajiTitle,
                    nativeTitle = item.nativeTitle,
                    synonyms = item.synonyms,
                    expectedOrigin = item.origin,
                    isNovel = item.mediaFormat.equals("NOVEL", ignoreCase = true),
                    knownMuId = item.mangaUpdatesId,
                    reSearchIfMissing = item.externalChapters == null
                )
                if (info != null) {
                    val prevTotal = item.effectiveTotalChapters
                    val newTotal = info.latestChapters
                    if (item.status == ReadingStatus.READING && prevTotal != null && newTotal != null && newTotal > prevTotal) {
                        newChapterUpdates.add(Triple(item.title, prevTotal, newTotal))
                    }
                    repo.updateExternalChapters(
                        mangaId = item.id,
                        muId = info.seriesId,
                        chapters = info.latestChapters,
                        publicationStatus = info.publicationStatus
                    )
                }
            } catch (_: Exception) {
            }
            delay(450)
        }

        repo.markWeeklyRefreshDone()
        if (currentState.notificationsEnabled && newChapterUpdates.isNotEmpty()) {
            postNewChaptersNotification(applicationContext, newChapterUpdates)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "tsuzuki_weekly_mu_refresh"
        private const val CHANNEL_ID = "tsuzuki_new_chapters"
        private const val NOTIFICATION_ID = 4102

        private fun postNewChaptersNotification(
            context: Context,
            updates: List<Triple<String, Int, Int>>
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Nuovi capitoli",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Avvisi quando escono nuovi capitoli delle serie che stai leggendo"
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val totalNew = updates.sumOf { (it.third - it.second).coerceAtLeast(1) }
            val title = if (updates.size == 1) {
                val (name, old, new) = updates.first()
                val diff = new - old
                if (diff == 1) "Nuovo capitolo: $name" else "+$diff capitoli: $name"
            } else {
                "$totalNew nuovi capitoli (${updates.size} serie)"
            }

            val summaryText = if (updates.size == 1) {
                val (_, old, new) = updates.first()
                "Disponibile fino al cap. $new (prima $old)"
            } else {
                updates.take(3).joinToString(", ") { it.first } +
                    if (updates.size > 3) " e altri ${updates.size - 3}" else ""
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(summaryText)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (updates.size > 1) {
                val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
                updates.take(6).forEach { (name, old, new) ->
                    val diff = new - old
                    inbox.addLine("$name: +$diff (cap. $new)")
                }
                if (updates.size > 6) {
                    inbox.setSummaryText("+${updates.size - 6} altre serie")
                }
                builder.setStyle(inbox)
            }

            runCatching {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
            }
        }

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

package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.MangaOrigin
import com.tsuzuki.app.data.MangaRepository
import com.tsuzuki.app.data.ReadLogEntry
import com.tsuzuki.app.data.ReadingStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryStatsScreen(
    library: List<MangaEntry>,
    logs: List<ReadLogEntry>,
    listState: LazyListState = rememberLazyListState(),
    onOpenDetail: (MangaEntry) -> Unit = {}
) {
    val streak = remember(logs) { MangaRepository.computeStreakDays(logs) }
    val todayChapters = remember(logs) { MangaRepository.chaptersReadToday(logs) }
    val weekChapters = remember(logs) { MangaRepository.chaptersReadThisWeek(logs) }
    val totalChapters = remember(library) { library.sumOf { it.progress } }
    val completedCount = remember(library) { library.count { it.status == ReadingStatus.COMPLETED } }
    val ratedEntries = remember(library) { library.filter { it.score > 0.0 } }
    val avgScore = remember(ratedEntries) {
        if (ratedEntries.isEmpty()) null else ratedEntries.map { it.score }.average()
    }

    var chartDays by remember { mutableIntStateOf(7) }
    val dailySeries = remember(logs, chartDays) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val countsByDay = HashMap<LocalDate, Int>()
        for (log in logs) {
            val d = Instant.ofEpochMilli(log.timestamp).atZone(zone).toLocalDate()
            countsByDay[d] = (countsByDay[d] ?: 0) + log.delta
        }
        (chartDays - 1 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            d to (countsByDay[d] ?: 0)
        }
    }

    val topGenres = remember(library) {
        val map = HashMap<String, Int>()
        for (item in library) {
            for (g in item.genres) {
                map[g] = (map[g] ?: 0) + 1
            }
        }
        map.entries.sortedByDescending { it.value }.take(6)
    }

    val recentlyUpdated = remember(library) {
        val cutoff = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        library.filter { it.lastNewChapterAt >= cutoff }
            .sortedByDescending { it.lastNewChapterAt }
            .take(8)
    }

    val originCounts = remember(library) {
        MangaOrigin.entries.map { origin ->
            origin to library.count { it.origin == origin }
        }.filter { it.second > 0 }
    }

    val formatter = remember {
        DateTimeFormatter.ofPattern("dd MMM · HH:mm").withZone(ZoneId.systemDefault())
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            Text(
                text = "Cronologia & Statistiche",
                style = MaterialTheme.typography.displaySmall
            )
        }

        // Top Metric Cards Row 1
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatCard(
                    title = "Streak",
                    value = "$streak gg",
                    icon = Icons.Rounded.LocalFireDepartment,
                    tint = Color(0xFFFF6D3B),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Oggi / Settimana",
                    value = "$todayChapters / $weekChapters",
                    icon = Icons.Rounded.Bolt,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Top Metric Cards Row 2
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatCard(
                    title = "Capitoli totali",
                    value = totalChapters.toString(),
                    icon = Icons.Rounded.AutoStories,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Serie / Completate",
                    value = "${library.size} / $completedCount",
                    icon = Icons.Rounded.CheckCircle,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Top Metric Cards Row 3 (Media voti)
        if (avgScore != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFB74D),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Media voti personale", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ratedEntries.size} titoli valutati",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            String.format(Locale.getDefault(), "%.1f / 10", avgScore),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Reading bar chart (7 / 30 days)
        item {
            val totalPeriod = dailySeries.sumOf { it.second }
            val maxVal = (dailySeries.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
            val dayFmt = remember { DateTimeFormatter.ofPattern("EE", Locale.ITALIAN) }
            val numFmt = remember { DateTimeFormatter.ofPattern("d/M", Locale.ITALIAN) }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Capitoli letti", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$totalPeriod negli ultimi $chartDays giorni",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = chartDays == 7,
                                onClick = { chartDays = 7 },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                icon = {}
                            ) { Text("7 gg") }
                            SegmentedButton(
                                selected = chartDays == 30,
                                onClick = { chartDays = 30 },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                icon = {}
                            ) { Text("30 gg") }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (chartDays == 7) 8.dp else 3.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        dailySeries.forEach { (date, count) ->
                            val frac = if (count == 0) 0.04f else (count.toFloat() / maxVal.toFloat()).coerceIn(0.10f, 1f)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                if (chartDays == 7 && count > 0) {
                                    Text(
                                        count.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(if (chartDays == 7) 0.72f else 0.9f)
                                            .fillMaxHeight(frac)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(
                                                if (count > 0) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                    )
                                }
                                if (chartDays == 7) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        dayFmt.format(date).take(3).replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (chartDays == 30 && dailySeries.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                numFmt.format(dailySeries.first().first),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                numFmt.format(dailySeries[dailySeries.size / 2].first),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Oggi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Recently updated series (last 7 days)
        if (recentlyUpdated.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.NewReleases,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Aggiornati di recente (7 gg)", style = MaterialTheme.typography.titleMedium)
                        }
                        recentlyUpdated.forEach { manga ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenDetail(manga) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                            ) {
                                AsyncImage(
                                    model = manga.coverUrl,
                                    contentDescription = manga.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 36.dp, height = 50.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        manga.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Fino al cap. ${manga.effectiveTotalChapters ?: "?"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val rem = manga.remainingChapters
                                if (rem != null && rem > 0) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            "+$rem",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Origin distribution
        if (originCounts.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Distribuzione libreria", style = MaterialTheme.typography.titleMedium)
                        val total = library.size.coerceAtLeast(1).toFloat()
                        originCounts.forEach { (origin, count) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(origin.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text("$count", style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(
                                    progress = { count / total },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top genres
        if (topGenres.isNotEmpty()) {
            item {
                val maxGenre = topGenres.first().value.coerceAtLeast(1).toFloat()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Generi più letti", style = MaterialTheme.typography.titleMedium)
                        topGenres.forEach { (genre, count) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(genre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text("$count", style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(
                                    progress = { count / maxGenre },
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Attività recente",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (logs.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Nessuna lettura registrata ancora. Segna un capitolo da 'In lettura' per iniziare la tua streak!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(logs.take(60), key = { it.id }) { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        AsyncImage(
                            model = log.coverUrl,
                            contentDescription = log.mangaTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 44.dp, height = 62.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                log.mangaTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (log.delta == 1) "Letto Capitolo ${log.toChapter}"
                                else "Letti +${log.delta} capitoli (Cap. ${log.fromChapter + 1} → ${log.toChapter})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                formatter.format(Instant.ofEpochMilli(log.timestamp)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

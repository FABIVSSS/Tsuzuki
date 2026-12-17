package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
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
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryStatsScreen(
    library: List<MangaEntry>,
    logs: List<ReadLogEntry>,
    listState: LazyListState = rememberLazyListState()
) {
    val streak = remember(logs) { MangaRepository.computeStreakDays(logs) }
    val todayChapters = remember(logs) { MangaRepository.chaptersReadToday(logs) }
    val weekChapters = remember(logs) { MangaRepository.chaptersReadThisWeek(logs) }
    val totalChapters = remember(library) { library.sumOf { it.progress } }
    val completedCount = remember(library) { library.count { it.status == ReadingStatus.COMPLETED } }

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
                        "Nessuna lettura registrata ancora. Segna un capitolo da 'Da Leggere' per iniziare la tua streak!",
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

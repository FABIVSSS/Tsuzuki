package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.MangaRepository
import com.tsuzuki.app.data.ReadLogEntry
import com.tsuzuki.app.data.ReadingStatus

@Composable
fun ToReadScreen(
    library: List<MangaEntry>,
    logs: List<ReadLogEntry>,
    onIncrementOne: (MangaEntry) -> Unit,
    onOpenBinge: (MangaEntry) -> Unit,
    onOpenDetail: (MangaEntry) -> Unit,
    onOpenStats: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenAniList: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val readingList = remember(library) {
        library.filter { it.status == ReadingStatus.READING }
    }
    val activeQueue = remember(readingList) {
        readingList.filterNot { it.isCaughtUp }
    }
    val caughtUpList = remember(readingList) {
        readingList.filter { it.isCaughtUp }
    }
    var showCaughtUp by rememberSaveable { mutableStateOf(false) }
    val streak = remember(logs) { MangaRepository.computeStreakDays(logs) }
    val todayCount = remember(logs) { MangaRepository.chaptersReadToday(logs) }
    val weekCount = remember(logs) { MangaRepository.chaptersReadThisWeek(logs) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // MangaTime-inspired Expressive Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "In lettura",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f)
            )

            // Streak Pill (ðŸ”¥ N)
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenStats)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Streak",
                        tint = Color(0xFFFF6D3B),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = streak.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFF7A59),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Stats sub-header strip ("X capitoli oggi · Y questa settimana >")
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenStats)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "$todayCount capitoli oggi · $weekCount questa settimana",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (readingList.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        "Nessun manga in lettura",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "Collega il tuo account AniList per importare la tua lista o aggiungi un manga da Esplora.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenAniList,
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Collega AniList")
                        }
                        FilledTonalButton(
                            onClick = onOpenExplore,
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Esplora")
                        }
                    }
                }
            }
        } else {
            val caughtUpExpanded = showCaughtUp || activeQueue.isEmpty()
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 100.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (activeQueue.isEmpty() && caughtUpList.isNotEmpty()) {
                    item(key = "all_caught_up_banner") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DoneAll,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Sei in pari con tutte le serie in corso!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(activeQueue, key = { it.id }) { manga ->
                    SwipeableToReadRow(
                        manga = manga,
                        onIncrementOne = { onIncrementOne(manga) },
                        onOpenBinge = { onOpenBinge(manga) },
                        onOpenDetail = { onOpenDetail(manga) }
                    )
                }

                if (caughtUpList.isNotEmpty()) {
                    item(key = "caught_up_header") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = if (activeQueue.isNotEmpty()) 16.dp else 4.dp,
                                    bottom = 6.dp
                                )
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    if (activeQueue.isNotEmpty()) {
                                        showCaughtUp = !showCaughtUp
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DoneAll,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "In pari (${caughtUpList.size})",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        "In corso o in pausa · in attesa di nuovi capitoli",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (activeQueue.isNotEmpty()) {
                                    Icon(
                                        if (caughtUpExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (caughtUpExpanded) "Comprimi" else "Espandi",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (caughtUpExpanded) {
                        items(caughtUpList, key = { "cu_${it.id}" }) { manga ->
                            SwipeableToReadRow(
                                manga = manga,
                                onIncrementOne = { onIncrementOne(manga) },
                                onOpenBinge = { onOpenBinge(manga) },
                                onOpenDetail = { onOpenDetail(manga) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeableToReadRow(
    manga: MangaEntry,
    onIncrementOne: () -> Unit,
    onOpenBinge: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val currentManga by rememberUpdatedState(manga)
    val swipeHaptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    swipeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onIncrementOne()
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    swipeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenBinge()
                }
                SwipeToDismissBoxValue.Settled -> {}
            }
            false
        },
        positionalThreshold = { it * 0.28f }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.tertiaryContainer
                SwipeToDismissBoxValue.Settled -> Color.Transparent
            }
            val alignment = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                else -> Alignment.CenterEnd
            }
            Box(
                contentAlignment = alignment,
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 24.dp)
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "+1",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "+1 cap.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Binge",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = "Binge",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }
    ) {
        ToReadRow(
            manga = currentManga,
            onIncrementOne = onIncrementOne,
            onOpenBinge = onOpenBinge,
            onOpenDetail = onOpenDetail
        )
    }
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        thickness = 0.7.dp,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToReadRow(
    manga: MangaEntry,
    onIncrementOne: () -> Unit,
    onOpenBinge: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onOpenDetail)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Portrait Cover Art
        AsyncImage(
            model = manga.coverUrl,
            contentDescription = manga.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 68.dp, height = 96.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )

        Spacer(Modifier.width(14.dp))

        // Middle Column: Title Pill + "Capitolo N  +M"
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenDetail)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Capitolo ${manga.nextChapter}",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val rem = manga.remainingChapters
                if (rem != null && rem > 1) {
                    Text(
                        text = "+${rem - 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        // Binge button (⚡) — opens Binge Mode for bulk chapter updates!
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenBinge()
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Bolt,
                    contentDescription = "Binge Mode",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Circular Checkmark Button (1-tap = +1 chapter, long press = Binge Mode!)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIncrementOne()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenBinge()
                    }
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Segna capitolo letto",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

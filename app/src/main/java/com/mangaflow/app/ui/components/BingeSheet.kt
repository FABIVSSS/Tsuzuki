package com.mangaflow.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mangaflow.app.data.MangaEntry
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BingeReadingSheet(
    manga: MangaEntry,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var targetChapter by remember(manga.id) { mutableIntStateOf(manga.progress) }
    var textInput by remember(manga.id) { mutableStateOf(manga.progress.toString()) }

    val totalKnown = manga.effectiveTotalChapters
    val maxRange = remember(totalKnown, manga.progress, targetChapter) {
        val base = totalKnown ?: max(manga.progress + 100, 100)
        max(base, targetChapter + 25).coerceAtLeast(50)
    }

    val blockSize = 50
    val numBlocks = ((maxRange - 1) / blockSize) + 1
    var selectedBlock by remember(manga.id) {
        mutableIntStateOf((manga.progress / blockSize).coerceIn(0, numBlocks - 1))
    }

    fun setChapter(v: Int) {
        val clamped = v.coerceAtLeast(0).let { if (totalKnown != null && totalKnown > 0) it.coerceAtMost(totalKnown) else it }
        targetChapter = clamped
        textInput = clamped.toString()
        selectedBlock = (clamped / blockSize).coerceIn(0, max(0, ((max(maxRange, clamped + 25) - 1) / blockSize)))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header with cover + title + delta pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = manga.coverUrl,
                    contentDescription = manga.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 52.dp, height = 74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Binge Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        manga.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val delta = targetChapter - manga.progress
                    val summary = when {
                        delta > 0 -> "Cap. ${manga.progress} → $targetChapter (+$delta letti)"
                        delta < 0 -> "Cap. ${manga.progress} → $targetChapter ($delta)"
                        else -> "Attualmente al Capitolo ${manga.progress}"
                    }
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (delta > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Quick jump pills (+1, +5, +10, +25, +50, Ultimo)
            val jumps = listOf(1, 5, 10, 25, 50)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(jumps) { inc ->
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            setChapter(targetChapter + inc)
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("+$inc", fontWeight = FontWeight.Bold)
                    }
                }
                if (totalKnown != null && totalKnown > 0) {
                    item {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                setChapter(totalKnown)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Ultimo ($totalKnown)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Direct stepper + numeric field
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        setChapter(targetChapter - 1)
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "-1")
                }

                OutlinedTextField(
                    value = textInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(5)
                        textInput = digits
                        digits.toIntOrNull()?.let { targetChapter = it }
                    },
                    label = { Text("Fino al capitolo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )

                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        setChapter(targetChapter + 1)
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "+1")
                }
            }

            Spacer(Modifier.height(8.dp))

            // Smooth slider
            val sliderMax = (totalKnown ?: maxRange).toFloat().coerceAtLeast(10f)
            Slider(
                value = targetChapter.toFloat().coerceIn(0f, sliderMax),
                onValueChange = {
                    val next = it.roundToInt()
                    if (next != targetChapter) {
                        setChapter(next)
                    }
                },
                valueRange = 0f..sliderMax,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(6.dp))

            // Block selector for interactive chapter grid
            Text(
                "Tocca un capitolo per segnare tutti i precedenti come letti:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            val blockIndices = (0 until numBlocks).toList()
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(blockIndices) { idx ->
                    val start = idx * blockSize + 1
                    val end = minOf((idx + 1) * blockSize, totalKnown ?: maxRange)
                    FilterChip(
                        selected = selectedBlock == idx,
                        onClick = { selectedBlock = idx },
                        label = { Text("$start–$end") },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val gridStart = selectedBlock * blockSize + 1
            val gridEnd = minOf((selectedBlock + 1) * blockSize, totalKnown ?: maxRange)
            val chaptersInBlock = (gridStart..gridEnd).toList()

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                items(chaptersInBlock) { ch ->
                    val alreadyRead = ch <= manga.progress
                    val newlySelected = ch > manga.progress && ch <= targetChapter
                    val selectedAfterLower = ch <= targetChapter && targetChapter < manga.progress

                    val bg by animateColorAsState(
                        targetValue = when {
                            newlySelected -> MaterialTheme.colorScheme.primary
                            alreadyRead && targetChapter >= manga.progress -> MaterialTheme.colorScheme.secondaryContainer
                            selectedAfterLower -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        label = "chBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = when {
                            newlySelected -> MaterialTheme.colorScheme.onPrimary
                            alreadyRead && targetChapter >= manga.progress -> MaterialTheme.colorScheme.onSecondaryContainer
                            selectedAfterLower -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        label = "chFg"
                    )

                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(12.dp),
                        border = if (ch == targetChapter) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                setChapter(ch)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                ch.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = fg
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary Confirm Button
            val delta = targetChapter - manga.progress
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirm(targetChapter)
                },
                enabled = targetChapter != manga.progress,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.DoneAll, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        delta > 0 -> "Segna +$delta capitoli (fino al cap. $targetChapter)"
                        delta < 0 -> "Aggiorna al capitolo $targetChapter"
                        else -> "Seleziona un nuovo capitolo"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

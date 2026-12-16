package com.mangaflow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mangaflow.app.data.AniListAccount
import com.mangaflow.app.data.MangaEntry
import com.mangaflow.app.data.MangaOrigin
import com.mangaflow.app.data.ReadingStatus

@Composable
fun LibraryScreen(
    library: List<MangaEntry>,
    account: AniListAccount,
    onOpenDetail: (MangaEntry) -> Unit,
    onOpenBinge: (MangaEntry) -> Unit,
    onOpenAniList: () -> Unit
) {
    var selectedStatus by remember { mutableStateOf<ReadingStatus?>(null) }
    var selectedOrigin by remember { mutableStateOf<MangaOrigin?>(null) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(library, selectedStatus, selectedOrigin, search) {
        library.filter { item ->
            (selectedStatus == null || item.status == selectedStatus) &&
                (selectedOrigin == null || item.origin == selectedOrigin) &&
                (search.isBlank() || item.title.contains(search.trim(), ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Libreria",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onOpenAniList,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (account.hasUsername) "@${account.username}" else "AniList",
                    maxLines = 1
                )
            }
        }

        // Local search bar
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Filtra la tua libreria...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Pulisci")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(10.dp))

        // Status chips with counts
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedStatus == null,
                    onClick = { selectedStatus = null },
                    label = { Text("Tutti (${library.size})") },
                    shape = RoundedCornerShape(50)
                )
            }
            items(ReadingStatus.entries) { st ->
                val cnt = library.count { it.status == st }
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = if (selectedStatus == st) null else st },
                    label = { Text("${st.label} ($cnt)") },
                    shape = RoundedCornerShape(50)
                )
            }
        }

        // Origin chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(listOf(MangaOrigin.MANGA, MangaOrigin.MANHWA, MangaOrigin.MANHUA)) { orig ->
                AssistChip(
                    onClick = { selectedOrigin = if (selectedOrigin == orig) null else orig },
                    label = { Text(orig.label) },
                    shape = RoundedCornerShape(50),
                    colors = if (selectedOrigin == orig) {
                        AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        AssistChipDefaults.assistChipColors()
                    }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { manga ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenDetail(manga) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        AsyncImage(
                            model = manga.coverUrl,
                            contentDescription = manga.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 56.dp, height = 80.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                manga.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    manga.status.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "· ${manga.origin.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (manga.score > 0.0) {
                                    Text(
                                        "· ★ ${"%.1f".format(manga.score)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            val total = manga.effectiveTotalChapters
                            Text(
                                if (total != null && total > 0) "Cap. ${manga.progress} / $total"
                                else "Cap. ${manga.progress}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (total != null && total > 0) {
                                LinearProgressIndicator(
                                    progress = { (manga.progress.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        FilledTonalIconButton(onClick = { onOpenBinge(manga) }) {
                            Icon(
                                Icons.Rounded.Bolt,
                                contentDescription = "Binge",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

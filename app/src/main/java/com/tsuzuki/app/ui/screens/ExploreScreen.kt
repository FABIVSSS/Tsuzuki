package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.ExploreFilter
import com.tsuzuki.app.data.CatalogSource
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.ReadingStatus

private val QuickGenres = listOf("Action", "Fantasy", "Romance", "Adventure", "Drama", "Comedy", "Mystery", "Slice of Life", "Supernatural")

@Composable
fun ExploreScreen(
    results: List<MangaEntry>,
    libraryIds: Set<Int>,
    isLoading: Boolean,
    query: String,
    activeFilter: ExploreFilter,
    activeGenre: String?,
    hideNovels: Boolean = false,
    onQueryChange: (String) -> Unit,
    onFilterChange: (ExploreFilter) -> Unit,
    onGenreToggle: (String) -> Unit,
    onToggleHideNovels: () -> Unit = {},
    onAdd: (MangaEntry, ReadingStatus) -> Unit,
    onOpenDetail: (MangaEntry) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = "Esplora",
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        )

        // Material 3 Pill Search Field
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Cerca su AniList e MangaUpdates...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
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

        Spacer(Modifier.height(12.dp))

        // Category filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ExploreFilter.entries) { filter ->
                FilterChip(
                    selected = activeFilter == filter && query.isBlank(),
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(50)
                )
            }
            item {
                FilterChip(
                    selected = hideNovels,
                    onClick = onToggleHideNovels,
                    label = { Text("No Novel") },
                    leadingIcon = if (hideNovels) {
                        { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    shape = RoundedCornerShape(50)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Genre chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(QuickGenres) { genre ->
                AssistChip(
                    onClick = { onGenreToggle(genre) },
                    label = { Text(genre) },
                    shape = RoundedCornerShape(50),
                    colors = if (activeGenre == genre) {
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

        Spacer(Modifier.height(8.dp))

        if (isLoading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator()
            }
        } else {
            val displayedResults = remember(results, hideNovels) {
                if (hideNovels) results.filterNot { it.isNovel } else results
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp).let {
                    PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 100.dp)
                },
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayedResults, key = { it.id }) { item ->
                    val inLibrary = libraryIds.contains(item.id)
                    ExploreMangaCard(
                        manga = item,
                        inLibrary = inLibrary,
                        onAdd = { onAdd(item, ReadingStatus.PLANNING) },
                        onClick = { onOpenDetail(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreMangaCard(
    manga: MangaEntry,
    inLibrary: Boolean,
    onAdd: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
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
                    .size(width = 64.dp, height = 92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Spacer(Modifier.width(14.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    manga.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            manga.origin.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    manga.mediaFormatLabel?.let { fmt ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                fmt,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (manga.source == CatalogSource.MANGAUPDATES) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                "MangaUpdates",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    manga.meanScore?.let { sc ->
                        Text(
                            "★ ${sc / 10.0}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    manga.effectiveTotalChapters?.let { ch ->
                        Text(
                            "$ch cap.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (manga.genres.isNotEmpty()) {
                    Text(
                        manga.genres.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (inLibrary) {
                FilledTonalIconButton(onClick = onClick) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "In libreria",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                FilledIconButton(onClick = onAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = "Aggiungi")
                }
            }
        }
    }
}

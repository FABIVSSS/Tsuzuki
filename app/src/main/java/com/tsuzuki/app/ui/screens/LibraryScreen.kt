package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.tsuzuki.app.data.AniListAccount
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.MangaOrigin
import com.tsuzuki.app.data.ReadingStatus
import kotlin.math.roundToInt

enum class LibrarySortOption(val label: String, val defaultAscending: Boolean) {
    LAST_READ("Ultima lettura", false),
    PROGRESS_PCT("Progresso (%)", false),
    REMAINING_CHAPTERS("Capitoli mancanti", true),
    CHAPTERS_READ("Capitoli letti", false),
    TITLE("Titolo", true),
    USER_SCORE("Voto personale", false),
    COMMUNITY_SCORE("Media voti", false)
}

enum class PublicationFilter(val label: String, val rawKey: String?) {
    ALL("Tutti", null),
    RELEASING("In corso", "RELEASING"),
    FINISHED("Completato", "FINISHED"),
    HIATUS("In pausa", "HIATUS"),
    CANCELLED("Cancellato", "CANCELLED")
}

enum class BacklogFilter(val label: String) {
    ALL("Tutti"),
    HAS_UNREAD("Con capitoli da leggere"),
    CAUGHT_UP("In pari (0 mancanti)"),
    LOCAL_ONLY("Solo locali (MangaUpdates)")
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var selectedPubFilter by remember { mutableStateOf(PublicationFilter.ALL) }
    var selectedBacklog by remember { mutableStateOf(BacklogFilter.ALL) }
    var sortOption by remember { mutableStateOf(LibrarySortOption.LAST_READ) }
    var sortAscending by remember { mutableStateOf(LibrarySortOption.LAST_READ.defaultAscending) }
    var search by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }

    val activeExtraFiltersCount = remember(selectedOrigin, selectedPubFilter, selectedBacklog) {
        var c = 0
        if (selectedOrigin != null) c++
        if (selectedPubFilter != PublicationFilter.ALL) c++
        if (selectedBacklog != BacklogFilter.ALL) c++
        c
    }

    val filtered = remember(
        library,
        selectedStatus,
        selectedOrigin,
        selectedPubFilter,
        selectedBacklog,
        sortOption,
        sortAscending,
        search
    ) {
        val base = library.filter { item ->
            val matchStatus = selectedStatus == null || item.status == selectedStatus
            val matchOrigin = selectedOrigin == null || item.origin == selectedOrigin
            val matchPub = selectedPubFilter.rawKey == null ||
                item.effectivePublicationStatus.equals(selectedPubFilter.rawKey, ignoreCase = true)
            val matchBacklog = when (selectedBacklog) {
                BacklogFilter.ALL -> true
                BacklogFilter.HAS_UNREAD -> (item.remainingChapters ?: 0) > 0
                BacklogFilter.CAUGHT_UP -> item.remainingChapters == 0 && (item.effectiveTotalChapters ?: 0) > 0
                BacklogFilter.LOCAL_ONLY -> !item.isAniListBacked
            }
            val matchSearch = search.isBlank() || item.title.contains(search.trim(), ignoreCase = true)
            matchStatus && matchOrigin && matchPub && matchBacklog && matchSearch
        }

        when (sortOption) {
            LibrarySortOption.LAST_READ -> {
                if (sortAscending) base.sortedBy { it.updatedAt }
                else base.sortedByDescending { it.updatedAt }
            }

            LibrarySortOption.PROGRESS_PCT -> {
                val withTotal = base.filter { (it.effectiveTotalChapters ?: 0) > 0 }
                val withoutTotal = base.filter { (it.effectiveTotalChapters ?: 0) <= 0 }
                val sortedWith = if (sortAscending) {
                    withTotal.sortedBy { it.progress.toDouble() / (it.effectiveTotalChapters ?: 1) }
                } else {
                    withTotal.sortedByDescending { it.progress.toDouble() / (it.effectiveTotalChapters ?: 1) }
                }
                sortedWith + withoutTotal
            }

            LibrarySortOption.REMAINING_CHAPTERS -> {
                val withTotal = base.filter { it.remainingChapters != null && (it.effectiveTotalChapters ?: 0) > 0 }
                val withoutTotal = base.filter { it.remainingChapters == null || (it.effectiveTotalChapters ?: 0) <= 0 }
                val sortedWith = if (sortAscending) {
                    withTotal.sortedBy { it.remainingChapters ?: Int.MAX_VALUE }
                } else {
                    withTotal.sortedByDescending { it.remainingChapters ?: -1 }
                }
                sortedWith + withoutTotal
            }

            LibrarySortOption.CHAPTERS_READ -> {
                if (sortAscending) base.sortedBy { it.progress }
                else base.sortedByDescending { it.progress }
            }

            LibrarySortOption.TITLE -> {
                if (sortAscending) base.sortedBy { it.title.lowercase() }
                else base.sortedByDescending { it.title.lowercase() }
            }

            LibrarySortOption.USER_SCORE -> {
                if (sortAscending) base.sortedBy { it.score }
                else base.sortedByDescending { it.score }
            }

            LibrarySortOption.COMMUNITY_SCORE -> {
                val withScore = base.filter { it.meanScore != null }
                val withoutScore = base.filter { it.meanScore == null }
                val sortedWith = if (sortAscending) {
                    withScore.sortedBy { it.meanScore ?: 0 }
                } else {
                    withScore.sortedByDescending { it.meanScore ?: 0 }
                }
                sortedWith + withoutScore
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Libreria",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(
                onClick = { showFilterSheet = true },
                colors = if (activeExtraFiltersCount > 0 || sortOption != LibrarySortOption.LAST_READ) {
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    IconButtonDefaults.filledTonalIconButtonColors()
                }
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "Filtra e ordina")
            }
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

        // Quick Sort + Active Filters bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                AssistChip(
                    onClick = { showFilterSheet = true },
                    leadingIcon = {
                        Icon(
                            if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(sortOption.label, fontWeight = FontWeight.Medium) },
                    shape = RoundedCornerShape(50),
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }
            item {
                AssistChip(
                    onClick = { sortAscending = !sortAscending },
                    label = { Text(if (sortAscending) "Cresc." else "Decresc.") },
                    shape = RoundedCornerShape(50)
                )
            }
            if (selectedOrigin != null) {
                item {
                    InputChip(
                        selected = true,
                        onClick = { selectedOrigin = null },
                        label = { Text(selectedOrigin!!.label) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
            if (selectedPubFilter != PublicationFilter.ALL) {
                item {
                    InputChip(
                        selected = true,
                        onClick = { selectedPubFilter = PublicationFilter.ALL },
                        label = { Text(selectedPubFilter.label) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
            if (selectedBacklog != BacklogFilter.ALL) {
                item {
                    InputChip(
                        selected = true,
                        onClick = { selectedBacklog = BacklogFilter.ALL },
                        label = { Text(selectedBacklog.label) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
            item {
                Text(
                    "${filtered.size} risultati",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            val remaining = manga.remainingChapters
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (total != null && total > 0) {
                                    val pct = ((manga.progress.toFloat() / total.toFloat()).coerceIn(0f, 1f) * 100f).roundToInt()
                                    Text(
                                        "Cap. ${manga.progress} / $total ($pct%)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (remaining != null && remaining > 0) {
                                        Text(
                                            "+$remaining",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    Text(
                                        "Cap. ${manga.progress}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Filtra e ordina",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            selectedOrigin = null
                            selectedPubFilter = PublicationFilter.ALL
                            selectedBacklog = BacklogFilter.ALL
                            sortOption = LibrarySortOption.LAST_READ
                            sortAscending = LibrarySortOption.LAST_READ.defaultAscending
                        }
                    ) {
                        Text("Ripristina")
                    }
                }

                // Sort options
                Text("Ordina per", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LibrarySortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = {
                                if (sortOption == opt) {
                                    sortAscending = !sortAscending
                                } else {
                                    sortOption = opt
                                    sortAscending = opt.defaultAscending
                                }
                            },
                            label = { Text(opt.label) },
                            leadingIcon = if (sortOption == opt) {
                                {
                                    Icon(
                                        if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                // Direction toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !sortAscending,
                        onClick = { sortAscending = false },
                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Decrescente") },
                        shape = RoundedCornerShape(50)
                    )
                    FilterChip(
                        selected = sortAscending,
                        onClick = { sortAscending = true },
                        leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Crescente") },
                        shape = RoundedCornerShape(50)
                    )
                }

                HorizontalDivider()

                // Publication status filter
                Text("Stato pubblicazione", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PublicationFilter.entries.forEach { pf ->
                        FilterChip(
                            selected = selectedPubFilter == pf,
                            onClick = { selectedPubFilter = pf },
                            label = { Text(pf.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                // Origin filter
                Text("Origine", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedOrigin == null,
                        onClick = { selectedOrigin = null },
                        label = { Text("Tutte") },
                        shape = RoundedCornerShape(50)
                    )
                    MangaOrigin.entries.forEach { orig ->
                        FilterChip(
                            selected = selectedOrigin == orig,
                            onClick = { selectedOrigin = if (selectedOrigin == orig) null else orig },
                            label = { Text(orig.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                // Quick backlog / source filters
                Text("Filtri rapidi", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BacklogFilter.entries.forEach { bf ->
                        FilterChip(
                            selected = selectedBacklog == bf,
                            onClick = { selectedBacklog = bf },
                            label = { Text(bf.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                Button(
                    onClick = { showFilterSheet = false },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Mostra ${filtered.size} risultati", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

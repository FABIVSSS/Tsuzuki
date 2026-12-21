package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.tsuzuki.app.ExploreFilterState
import com.tsuzuki.app.ExploreSort
import com.tsuzuki.app.ExploreStatus
import com.tsuzuki.app.data.CatalogSource
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.MangaOrigin
import com.tsuzuki.app.data.ReadingStatus

private val AllExploreGenres = listOf(
    "Action",
    "Adventure",
    "Comedy",
    "Drama",
    "Ecchi",
    "Fantasy",
    "Hentai",
    "Horror",
    "Mahou Shoujo",
    "Mecha",
    "Music",
    "Mystery",
    "Psychological",
    "Romance",
    "Sci-Fi",
    "Slice of Life",
    "Sports",
    "Supernatural",
    "Thriller"
)

private val OriginOptions: List<MangaOrigin> = listOf(
    MangaOrigin.MANGA,
    MangaOrigin.MANHWA,
    MangaOrigin.MANHUA
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    results: List<MangaEntry>,
    libraryIds: Set<Int>,
    isLoading: Boolean,
    query: String,
    filterState: ExploreFilterState,
    availableTags: List<String> = emptyList(),
    hideNovels: Boolean = false,
    onQueryChange: (String) -> Unit,
    onFilterStateChange: (ExploreFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onLoadTags: () -> Unit = {},
    onToggleHideNovels: () -> Unit = {},
    onAdd: (MangaEntry, ReadingStatus) -> Unit,
    onOpenDetail: (MangaEntry) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    val totalActiveFilters = filterState.activeCount + (if (hideNovels) 1 else 0)

    val displayedResults = remember(results, hideNovels, filterState.hideInLibrary, libraryIds) {
        results.filter { item ->
            val okNovel = !hideNovels || !item.isNovel
            val okLib = !filterState.hideInLibrary || !libraryIds.contains(item.id)
            okNovel && okLib
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top header with Filter button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Esplora",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f)
            )
            BadgedBox(
                badge = {
                    if (totalActiveFilters > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(totalActiveFilters.toString())
                        }
                    }
                }
            ) {
                FilledTonalIconButton(
                    onClick = { showFilterSheet = true },
                    colors = if (totalActiveFilters > 0) {
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        IconButtonDefaults.filledTonalIconButtonColors()
                    }
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Filtri")
                }
            }
        }

        // Search Bar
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

        // Compact active filter summary (only shown when filters are active)
        if (totalActiveFilters > 0) {
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (filterState.sort != ExploreSort.TRENDING) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onFilterStateChange(filterState.copy(sort = ExploreSort.TRENDING)) },
                            label = { Text(filterState.sort.label) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
                items(filterState.includedOrigins.toList(), key = { "org_inc_${it.name}" }) { orig ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(includedOrigins = filterState.includedOrigins - orig)) },
                        label = { Text(orig.label) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
                items(filterState.excludedOrigins.toList(), key = { "org_exc_${it.name}" }) { orig ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(excludedOrigins = filterState.excludedOrigins - orig)) },
                        label = { Text("No ${orig.label}") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50),
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )
                }
                items(filterState.includedStatuses.toList(), key = { "st_${it.name}" }) { st ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(includedStatuses = filterState.includedStatuses - st)) },
                        label = { Text(st.label) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
                items(filterState.excludedStatuses.toList(), key = { "st_exc_${it.name}" }) { st ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(excludedStatuses = filterState.excludedStatuses - st)) },
                        label = { Text("No ${st.label}") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50),
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )
                }
                items(filterState.includedGenres.sorted(), key = { "inc_$it" }) { g ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(includedGenres = filterState.includedGenres - g)) },
                        label = { Text(g) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
                items(filterState.excludedGenres.sorted(), key = { "exc_$it" }) { g ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(excludedGenres = filterState.excludedGenres - g)) },
                        label = { Text("No $g") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50),
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )
                }
                items(filterState.includedTags.sorted(), key = { "tag_inc_$it" }) { t ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(includedTags = filterState.includedTags - t)) },
                        label = { Text("#$t") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50)
                    )
                }
                items(filterState.excludedTags.sorted(), key = { "tag_exc_$it" }) { t ->
                    InputChip(
                        selected = true,
                        onClick = { onFilterStateChange(filterState.copy(excludedTags = filterState.excludedTags - t)) },
                        label = { Text("No #$t") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(50),
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )
                }
                if (hideNovels) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = onToggleHideNovels,
                            label = { Text("No Novel") },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
                if (filterState.hideInLibrary) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onFilterStateChange(filterState.copy(hideInLibrary = false)) },
                            label = { Text("Non in libreria") },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
                item {
                    TextButton(
                        onClick = {
                            onResetFilters()
                            if (hideNovels) onToggleHideNovels()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Pulisci")
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator()
            }
        } else if (displayedResults.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Text("Nessun risultato", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Prova a cambiare o rimuovere qualche filtro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (totalActiveFilters > 0) {
                        FilledTonalButton(
                            onClick = {
                                onResetFilters()
                                if (hideNovels) onToggleHideNovels()
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Ripristina filtri")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 100.dp),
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

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draft by remember(showFilterSheet) { mutableStateOf(filterState) }
        var draftHideNovels by remember(showFilterSheet) { mutableStateOf(hideNovels) }
        var tagQuery by remember(showFilterSheet) { mutableStateOf("") }

        LaunchedEffect(Unit) {
            if (availableTags.isEmpty()) onLoadTags()
        }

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
                        "Filtra Esplora",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            draft = ExploreFilterState()
                            draftHideNovels = false
                        }
                    ) {
                        Text("Ripristina")
                    }
                }

                // Sort
                Text("Ordina per", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExploreSort.entries.forEach { opt ->
                        FilterChip(
                            selected = draft.sort == opt,
                            onClick = { draft = draft.copy(sort = opt) },
                            label = { Text(opt.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                HorizontalDivider()

                // Origin / Type (tri-state: include / exclude / neutral)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tipo / Origine", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "1 tap: includi · 2 tap: escludi · 3 tap: reset",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OriginOptions.forEach { orig ->
                        val isInc = orig in draft.includedOrigins
                        val isExc = orig in draft.excludedOrigins
                        FilterChip(
                            selected = isInc || isExc,
                            onClick = {
                                draft = when {
                                    !isInc && !isExc -> draft.copy(includedOrigins = draft.includedOrigins + orig)
                                    isInc -> draft.copy(
                                        includedOrigins = draft.includedOrigins - orig,
                                        excludedOrigins = draft.excludedOrigins + orig
                                    )
                                    else -> draft.copy(excludedOrigins = draft.excludedOrigins - orig)
                                }
                            },
                            label = { Text(orig.label) },
                            leadingIcon = when {
                                isInc -> {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Incluso", modifier = Modifier.size(16.dp)) }
                                }
                                isExc -> {
                                    { Icon(Icons.Rounded.Close, contentDescription = "Escluso", modifier = Modifier.size(16.dp)) }
                                }
                                else -> null
                            },
                            colors = if (isExc) {
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                FilterChipDefaults.filterChipColors()
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                HorizontalDivider()

                // Publication Status (tri-state: include / exclude / neutral)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Stato pubblicazione", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "1 tap: includi · 2 tap: escludi · 3 tap: reset",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExploreStatus.entries.forEach { st ->
                        val isInc = st in draft.includedStatuses
                        val isExc = st in draft.excludedStatuses
                        FilterChip(
                            selected = isInc || isExc,
                            onClick = {
                                draft = when {
                                    !isInc && !isExc -> draft.copy(includedStatuses = draft.includedStatuses + st)
                                    isInc -> draft.copy(
                                        includedStatuses = draft.includedStatuses - st,
                                        excludedStatuses = draft.excludedStatuses + st
                                    )
                                    else -> draft.copy(excludedStatuses = draft.excludedStatuses - st)
                                }
                            },
                            label = { Text(st.label) },
                            leadingIcon = when {
                                isInc -> {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Incluso", modifier = Modifier.size(16.dp)) }
                                }
                                isExc -> {
                                    { Icon(Icons.Rounded.Close, contentDescription = "Escluso", modifier = Modifier.size(16.dp)) }
                                }
                                else -> null
                            },
                            colors = if (isExc) {
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                FilterChipDefaults.filterChipColors()
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                HorizontalDivider()

                // Genres (tri-state: include / exclude / neutral)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Generi", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "1 tap: includi (tutti insieme) · 2 tap: escludi · 3 tap: reset",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AllExploreGenres.forEach { genre ->
                        val isInc = genre in draft.includedGenres
                        val isExc = genre in draft.excludedGenres
                        FilterChip(
                            selected = isInc || isExc,
                            onClick = {
                                draft = when {
                                    !isInc && !isExc -> draft.copy(includedGenres = draft.includedGenres + genre)
                                    isInc -> draft.copy(
                                        includedGenres = draft.includedGenres - genre,
                                        excludedGenres = draft.excludedGenres + genre
                                    )
                                    else -> draft.copy(excludedGenres = draft.excludedGenres - genre)
                                }
                            },
                            label = { Text(genre) },
                            leadingIcon = when {
                                isInc -> {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Incluso", modifier = Modifier.size(16.dp)) }
                                }
                                isExc -> {
                                    { Icon(Icons.Rounded.Close, contentDescription = "Escluso", modifier = Modifier.size(16.dp)) }
                                }
                                else -> null
                            },
                            colors = if (isExc) {
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                FilterChipDefaults.filterChipColors()
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                HorizontalDivider()

                // Tags (searchable, tri-state: include / exclude / neutral)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tag", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Cerca tra tutti i tag AniList · 1 tap: includi · 2 tap: escludi · 3 tap: reset",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = tagQuery,
                    onValueChange = { tagQuery = it },
                    placeholder = { Text("Es. Isekai, Seinen, Reincarnation, Murim...") },
                    leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null) },
                    trailingIcon = {
                        if (tagQuery.isNotEmpty()) {
                            IconButton(onClick = { tagQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Pulisci")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                )

                val selectedTags = remember(draft.includedTags, draft.excludedTags) {
                    draft.includedTags.sorted() + draft.excludedTags.sorted()
                }
                val matchingTags = remember(availableTags, tagQuery, draft.includedTags, draft.excludedTags) {
                    val q = tagQuery.trim().lowercase()
                    if (q.isEmpty()) emptyList()
                    else {
                        val active = draft.includedTags + draft.excludedTags
                        val starts = availableTags.filter { it !in active && it.lowercase().startsWith(q) }
                        val contains = availableTags.filter {
                            it !in active && !it.lowercase().startsWith(q) && it.lowercase().contains(q)
                        }
                        (starts + contains).take(20)
                    }
                }
                val visibleTags = selectedTags + matchingTags
                if (visibleTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visibleTags.forEach { tag ->
                            val isInc = tag in draft.includedTags
                            val isExc = tag in draft.excludedTags
                            FilterChip(
                                selected = isInc || isExc,
                                onClick = {
                                    draft = when {
                                        !isInc && !isExc -> draft.copy(includedTags = draft.includedTags + tag)
                                        isInc -> draft.copy(
                                            includedTags = draft.includedTags - tag,
                                            excludedTags = draft.excludedTags + tag
                                        )
                                        else -> draft.copy(excludedTags = draft.excludedTags - tag)
                                    }
                                },
                                label = { Text(tag) },
                                leadingIcon = when {
                                    isInc -> {
                                        { Icon(Icons.Rounded.Check, contentDescription = "Incluso", modifier = Modifier.size(16.dp)) }
                                    }
                                    isExc -> {
                                        { Icon(Icons.Rounded.Close, contentDescription = "Escluso", modifier = Modifier.size(16.dp)) }
                                    }
                                    else -> null
                                },
                                colors = if (isExc) {
                                    FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                } else {
                                    FilterChipDefaults.filterChipColors()
                                },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                } else if (tagQuery.isNotBlank()) {
                    Text(
                        if (availableTags.isEmpty()) "Caricamento tag in corso..."
                        else "Nessun tag trovato per \"${tagQuery.trim()}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                // Extra options
                Text("Opzioni", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = draftHideNovels,
                        onClick = { draftHideNovels = !draftHideNovels },
                        label = { Text("Nascondi Novel") },
                        leadingIcon = if (draftHideNovels) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        shape = RoundedCornerShape(50)
                    )
                    FilterChip(
                        selected = draft.hideInLibrary,
                        onClick = { draft = draft.copy(hideInLibrary = !draft.hideInLibrary) },
                        label = { Text("Nascondi già in libreria") },
                        leadingIcon = if (draft.hideInLibrary) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        shape = RoundedCornerShape(50)
                    )
                }

                val draftCount = draft.activeCount + (if (draftHideNovels) 1 else 0)
                Button(
                    onClick = {
                        showFilterSheet = false
                        if (draftHideNovels != hideNovels) {
                            onToggleHideNovels()
                        }
                        onFilterStateChange(draft)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        if (draftCount > 0) "Applica filtri ($draftCount)" else "Mostra tutto",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
            Spacer(Modifier.width(12.dp))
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            manga.origin.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false,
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
                                maxLines = 1,
                                softWrap = false,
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
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    manga.meanScore?.let { sc ->
                        Text(
                            "★ ${sc / 10.0}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    manga.effectiveTotalChapters?.let { ch ->
                        Text(
                            "$ch cap.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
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
                FilledTonalIconButton(onClick = onAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = "Aggiungi")
                }
            }
        }
    }
}

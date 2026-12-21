package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.tsuzuki.app.data.AniListAccount
import com.tsuzuki.app.data.MangaCollection
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.MangaOrigin
import com.tsuzuki.app.data.ReadingStatus
import com.tsuzuki.app.ui.components.CollectionEditorDialog
import com.tsuzuki.app.ui.components.ManageCollectionTitlesDialog
import com.tsuzuki.app.ui.components.collectionAccentByKey
import com.tsuzuki.app.ui.components.collectionIconByKey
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
    RECENTLY_UPDATED("Aggiornati di recente"),
    CAUGHT_UP("In pari (0 mancanti)"),
    LOCAL_ONLY("Solo locali (MangaUpdates)")
}

data class LibraryFilterState(
    val selectedStatus: ReadingStatus? = null,
    val onlyCaughtUp: Boolean = false,
    val selectedOrigin: MangaOrigin? = null,
    val selectedPubFilter: PublicationFilter = PublicationFilter.ALL,
    val selectedBacklog: BacklogFilter = BacklogFilter.ALL,
    val sortOption: LibrarySortOption = LibrarySortOption.LAST_READ,
    val sortAscending: Boolean = LibrarySortOption.LAST_READ.defaultAscending,
    val search: String = "",
    val showCollections: Boolean = false,
    val openCollectionId: String? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    library: List<MangaEntry>,
    collections: List<MangaCollection>,
    account: AniListAccount,
    filterState: LibraryFilterState,
    onFilterStateChange: (LibraryFilterState) -> Unit,
    hideNovels: Boolean = false,
    onToggleHideNovels: () -> Unit = {},
    titlesListState: LazyListState = rememberLazyListState(),
    collectionsListState: LazyListState = rememberLazyListState(),
    collectionDetailListState: LazyListState = rememberLazyListState(),
    onOpenDetail: (MangaEntry) -> Unit,
    onOpenBinge: (MangaEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onCreateCollection: (name: String, description: String, iconKey: String, colorKey: String) -> Unit,
    onUpdateCollection: (id: String, name: String, description: String, iconKey: String, colorKey: String) -> Unit,
    onDeleteCollection: (id: String) -> Unit,
    onToggleMangaInCollection: (collectionId: String, mangaId: Int) -> Unit,
    onSetCollectionMangaIds: (collectionId: String, mangaIds: List<Int>) -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<MangaCollection?>(null) }
    var deletingCollection by remember { mutableStateOf<MangaCollection?>(null) }
    var managingTitlesCollection by remember { mutableStateOf<MangaCollection?>(null) }

    val openCollection = remember(collections, filterState.openCollectionId) {
        filterState.openCollectionId?.let { id -> collections.firstOrNull { it.id == id } }
    }

    LaunchedEffect(filterState.openCollectionId, openCollection) {
        if (filterState.openCollectionId != null && openCollection == null) {
            onFilterStateChange(filterState.copy(openCollectionId = null))
        }
    }

    val libraryById = remember(library) { library.associateBy { it.id } }

    val activeExtraFiltersCount = remember(
        filterState.selectedOrigin,
        filterState.selectedPubFilter,
        filterState.selectedBacklog,
        hideNovels
    ) {
        var c = 0
        if (filterState.selectedOrigin != null) c++
        if (filterState.selectedPubFilter != PublicationFilter.ALL) c++
        if (filterState.selectedBacklog != BacklogFilter.ALL) c++
        if (hideNovels) c++
        c
    }

    val filtered = remember(library, filterState, hideNovels) {
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        val base = library.filter { item ->
            val matchStatus = when {
                filterState.onlyCaughtUp -> item.isCaughtUp
                filterState.selectedStatus == null -> true
                else -> item.status == filterState.selectedStatus
            }
            val matchOrigin = filterState.selectedOrigin == null || item.origin == filterState.selectedOrigin
            val matchPub = filterState.selectedPubFilter.rawKey == null ||
                item.effectivePublicationStatus.equals(filterState.selectedPubFilter.rawKey, ignoreCase = true)
            val matchBacklog = when (filterState.selectedBacklog) {
                BacklogFilter.ALL -> true
                BacklogFilter.HAS_UNREAD -> (item.remainingChapters ?: 0) > 0
                BacklogFilter.RECENTLY_UPDATED -> item.lastNewChapterAt >= sevenDaysAgo
                BacklogFilter.CAUGHT_UP -> item.remainingChapters == 0 && (item.effectiveTotalChapters ?: 0) > 0
                BacklogFilter.LOCAL_ONLY -> !item.isAniListBacked
            }
            val matchNovel = !hideNovels || !item.isNovel
            val matchSearch = item.matchesQuery(filterState.search)
            matchStatus && matchOrigin && matchPub && matchBacklog && matchNovel && matchSearch
        }

        when (filterState.sortOption) {
            LibrarySortOption.LAST_READ -> {
                if (filterState.sortAscending) base.sortedBy { it.updatedAt }
                else base.sortedByDescending { it.updatedAt }
            }

            LibrarySortOption.PROGRESS_PCT -> {
                val withTotal = base.filter { (it.effectiveTotalChapters ?: 0) > 0 }
                val withoutTotal = base.filter { (it.effectiveTotalChapters ?: 0) <= 0 }
                val sortedWith = if (filterState.sortAscending) {
                    withTotal.sortedBy { it.progress.toDouble() / (it.effectiveTotalChapters ?: 1) }
                } else {
                    withTotal.sortedByDescending { it.progress.toDouble() / (it.effectiveTotalChapters ?: 1) }
                }
                sortedWith + withoutTotal
            }

            LibrarySortOption.REMAINING_CHAPTERS -> {
                val withTotal = base.filter { it.remainingChapters != null && (it.effectiveTotalChapters ?: 0) > 0 }
                val withoutTotal = base.filter { it.remainingChapters == null || (it.effectiveTotalChapters ?: 0) <= 0 }
                val sortedWith = if (filterState.sortAscending) {
                    withTotal.sortedBy { it.remainingChapters ?: Int.MAX_VALUE }
                } else {
                    withTotal.sortedByDescending { it.remainingChapters ?: -1 }
                }
                sortedWith + withoutTotal
            }

            LibrarySortOption.CHAPTERS_READ -> {
                if (filterState.sortAscending) base.sortedBy { it.progress }
                else base.sortedByDescending { it.progress }
            }

            LibrarySortOption.TITLE -> {
                if (filterState.sortAscending) base.sortedBy { it.title.lowercase() }
                else base.sortedByDescending { it.title.lowercase() }
            }

            LibrarySortOption.USER_SCORE -> {
                if (filterState.sortAscending) base.sortedBy { it.score }
                else base.sortedByDescending { it.score }
            }

            LibrarySortOption.COMMUNITY_SCORE -> {
                val withScore = base.filter { it.meanScore != null }
                val withoutScore = base.filter { it.meanScore == null }
                val sortedWith = if (filterState.sortAscending) {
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
        if (openCollection != null) {
            CollectionDetailView(
                collection = openCollection,
                libraryById = libraryById,
                listState = collectionDetailListState,
                onBack = { onFilterStateChange(filterState.copy(openCollectionId = null)) },
                onEdit = { editingCollection = openCollection },
                onDelete = { deletingCollection = openCollection },
                onManageTitles = { managingTitlesCollection = openCollection },
                onOpenDetail = onOpenDetail,
                onOpenBinge = onOpenBinge,
                onRemoveFromCollection = { mangaId ->
                    onToggleMangaInCollection(openCollection.id, mangaId)
                }
            )
        } else {
            // Top bar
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
                if (!filterState.showCollections) {
                    FilledTonalIconButton(
                        onClick = { showFilterSheet = true },
                        colors = if (activeExtraFiltersCount > 0 || filterState.sortOption != LibrarySortOption.LAST_READ) {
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
                } else {
                    FilledTonalIconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Nuova raccolta")
                    }
                }
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (account.hasUsername) "@${account.username}" else "AniList",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Segmented pill selector: Titoli | Raccolte
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                SegmentedButton(
                    selected = !filterState.showCollections,
                    onClick = { onFilterStateChange(filterState.copy(showCollections = false)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {}
                ) {
                    Text("Titoli (${library.size})", maxLines = 1)
                }
                SegmentedButton(
                    selected = filterState.showCollections,
                    onClick = { onFilterStateChange(filterState.copy(showCollections = true)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {}
                ) {
                    Text("Raccolte (${collections.size})", maxLines = 1)
                }
            }

            Spacer(Modifier.height(12.dp))

            if (!filterState.showCollections) {
                // Local search bar
                OutlinedTextField(
                    value = filterState.search,
                    onValueChange = { onFilterStateChange(filterState.copy(search = it)) },
                    placeholder = { Text("Filtra la tua libreria...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filterState.search.isNotEmpty()) {
                            IconButton(onClick = { onFilterStateChange(filterState.copy(search = "")) }) {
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
                val caughtUpCount = remember(library) { library.count { it.isCaughtUp } }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = filterState.selectedStatus == null && !filterState.onlyCaughtUp,
                            onClick = { onFilterStateChange(filterState.copy(selectedStatus = null, onlyCaughtUp = false)) },
                            label = { Text("Tutti (${library.size})") },
                            shape = RoundedCornerShape(50)
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.onlyCaughtUp,
                            onClick = {
                                onFilterStateChange(
                                    filterState.copy(
                                        onlyCaughtUp = !filterState.onlyCaughtUp,
                                        selectedStatus = null
                                    )
                                )
                            },
                            label = { Text("In pari ($caughtUpCount)") },
                            leadingIcon = if (filterState.onlyCaughtUp) {
                                { Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            shape = RoundedCornerShape(50)
                        )
                    }
                    items(ReadingStatus.entries) { st ->
                        val cnt = library.count { it.status == st }
                        FilterChip(
                            selected = filterState.selectedStatus == st && !filterState.onlyCaughtUp,
                            onClick = {
                                val next = if (filterState.selectedStatus == st && !filterState.onlyCaughtUp) null else st
                                onFilterStateChange(filterState.copy(selectedStatus = next, onlyCaughtUp = false))
                            },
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
                                    if (filterState.sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(filterState.sortOption.label, fontWeight = FontWeight.Medium) },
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
                            onClick = {
                                onFilterStateChange(filterState.copy(sortAscending = !filterState.sortAscending))
                            },
                            label = { Text(if (filterState.sortAscending) "Cresc." else "Decresc.") },
                            shape = RoundedCornerShape(50)
                        )
                    }
                    if (filterState.selectedOrigin != null) {
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onFilterStateChange(filterState.copy(selectedOrigin = null)) },
                                label = { Text(filterState.selectedOrigin.label) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                    if (filterState.selectedPubFilter != PublicationFilter.ALL) {
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onFilterStateChange(filterState.copy(selectedPubFilter = PublicationFilter.ALL)) },
                                label = { Text(filterState.selectedPubFilter.label) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                    if (filterState.selectedBacklog != BacklogFilter.ALL) {
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onFilterStateChange(filterState.copy(selectedBacklog = BacklogFilter.ALL)) },
                                label = { Text(filterState.selectedBacklog.label) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                shape = RoundedCornerShape(50)
                            )
                        }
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
                    state = titlesListState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { manga ->
                        LibraryMangaCard(
                            manga = manga,
                            onOpenDetail = { onOpenDetail(manga) },
                            onOpenBinge = { onOpenBinge(manga) }
                        )
                    }
                }
            } else {
                // Collections list
                if (collections.isEmpty()) {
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
                                Icons.Rounded.CollectionsBookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp)
                            )
                            Text("Nessuna raccolta", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Crea raccolte personalizzate per organizzare i tuoi manga e manhwa (es. Preferiti, Da rileggere, Top azione).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Crea raccolta")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = collectionsListState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(collections, key = { it.id }) { col ->
                            val covers = remember(col.mangaIds, libraryById) {
                                col.mangaIds.mapNotNull { libraryById[it]?.coverUrl }.take(4)
                            }
                            CollectionCard(
                                collection = col,
                                covers = covers,
                                onClick = {
                                    onFilterStateChange(filterState.copy(openCollectionId = col.id))
                                },
                                onEdit = { editingCollection = col },
                                onDelete = { deletingCollection = col }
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
                            onFilterStateChange(
                                filterState.copy(
                                    selectedOrigin = null,
                                    selectedPubFilter = PublicationFilter.ALL,
                                    selectedBacklog = BacklogFilter.ALL,
                                    sortOption = LibrarySortOption.LAST_READ,
                                    sortAscending = LibrarySortOption.LAST_READ.defaultAscending
                                )
                            )
                        }
                    ) {
                        Text("Ripristina")
                    }
                }

                Text("Ordina per", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LibrarySortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = filterState.sortOption == opt,
                            onClick = {
                                val next = if (filterState.sortOption == opt) {
                                    filterState.copy(sortAscending = !filterState.sortAscending)
                                } else {
                                    filterState.copy(sortOption = opt, sortAscending = opt.defaultAscending)
                                }
                                onFilterStateChange(next)
                            },
                            label = { Text(opt.label) },
                            leadingIcon = if (filterState.sortOption == opt) {
                                {
                                    Icon(
                                        if (filterState.sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !filterState.sortAscending,
                        onClick = { onFilterStateChange(filterState.copy(sortAscending = false)) },
                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Decrescente") },
                        shape = RoundedCornerShape(50)
                    )
                    FilterChip(
                        selected = filterState.sortAscending,
                        onClick = { onFilterStateChange(filterState.copy(sortAscending = true)) },
                        leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Crescente") },
                        shape = RoundedCornerShape(50)
                    )
                }

                HorizontalDivider()

                Text("Stato pubblicazione", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PublicationFilter.entries.forEach { pf ->
                        FilterChip(
                            selected = filterState.selectedPubFilter == pf,
                            onClick = { onFilterStateChange(filterState.copy(selectedPubFilter = pf)) },
                            label = { Text(pf.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                Text("Origine", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterState.selectedOrigin == null,
                        onClick = { onFilterStateChange(filterState.copy(selectedOrigin = null)) },
                        label = { Text("Tutte") },
                        shape = RoundedCornerShape(50)
                    )
                    MangaOrigin.entries.forEach { orig ->
                        FilterChip(
                            selected = filterState.selectedOrigin == orig,
                            onClick = {
                                val next = if (filterState.selectedOrigin == orig) null else orig
                                onFilterStateChange(filterState.copy(selectedOrigin = next))
                            },
                            label = { Text(orig.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                Text("Filtri rapidi", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BacklogFilter.entries.forEach { bf ->
                        FilterChip(
                            selected = filterState.selectedBacklog == bf,
                            onClick = { onFilterStateChange(filterState.copy(selectedBacklog = bf)) },
                            label = { Text(bf.label) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                    FilterChip(
                        selected = hideNovels,
                        onClick = onToggleHideNovels,
                        label = { Text("Nascondi Novel") },
                        shape = RoundedCornerShape(50)
                    )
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

    if (showCreateDialog) {
        CollectionEditorDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc, iconKey, colorKey ->
                showCreateDialog = false
                onCreateCollection(name, desc, iconKey, colorKey)
            }
        )
    }

    editingCollection?.let { col ->
        CollectionEditorDialog(
            initial = col,
            onDismiss = { editingCollection = null },
            onConfirm = { name, desc, iconKey, colorKey ->
                editingCollection = null
                onUpdateCollection(col.id, name, desc, iconKey, colorKey)
            }
        )
    }

    deletingCollection?.let { col ->
        AlertDialog(
            onDismissRequest = { deletingCollection = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("Eliminare \"${col.name}\"?") },
            text = {
                Text("Verrà eliminata solo la raccolta. Tutti i titoli rimarranno nella tua libreria.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = col.id
                        deletingCollection = null
                        if (filterState.openCollectionId == id) {
                            onFilterStateChange(filterState.copy(openCollectionId = null))
                        }
                        onDeleteCollection(id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Elimina")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCollection = null }) {
                    Text("Annulla")
                }
            }
        )
    }

    managingTitlesCollection?.let { col ->
        ManageCollectionTitlesDialog(
            collection = col,
            library = library,
            onDismiss = { managingTitlesCollection = null },
            onSave = { ids ->
                managingTitlesCollection = null
                onSetCollectionMangaIds(col.id, ids)
            }
        )
    }
}

@Composable
private fun CollectionCard(
    collection: MangaCollection,
    covers: List<String>,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = collectionAccentByKey(collection.colorKey)
    val icon = collectionIconByKey(collection.iconKey)
    val count = collection.mangaIds.size
    val countLabel = if (count == 1) "1 titolo" else "$count titoli"
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    collection.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (collection.description.isNotBlank()) {
                    Text(
                        collection.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (covers.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .width((30 + (covers.size - 1) * 14).dp)
                ) {
                    covers.forEachIndexed { idx, url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .offset(x = (idx * 14).dp)
                                .size(width = 32.dp, height = 48.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .border(1.5.dp, MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Opzioni raccolta")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Modifica") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Elimina", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionDetailView(
    collection: MangaCollection,
    libraryById: Map<Int, MangaEntry>,
    listState: LazyListState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onManageTitles: () -> Unit,
    onOpenDetail: (MangaEntry) -> Unit,
    onOpenBinge: (MangaEntry) -> Unit,
    onRemoveFromCollection: (Int) -> Unit
) {
    val accent = collectionAccentByKey(collection.colorKey)
    val icon = collectionIconByKey(collection.iconKey)
    val items = remember(collection.mangaIds, libraryById) {
        collection.mangaIds.mapNotNull { libraryById[it] }
    }
    val countLabel = if (items.size == 1) "1 titolo" else "${items.size} titoli"

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            FilledTonalIconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Indietro")
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                collection.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Modifica raccolta")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Elimina raccolta")
            }
        }

        if (collection.description.isNotBlank()) {
            Text(
                collection.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                countLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onManageTitles,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Aggiungi titoli")
            }
        }

        if (items.isEmpty()) {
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
                    Text("Raccolta vuota", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tocca \"Aggiungi titoli\" oppure aggiungi un manga direttamente dalla sua scheda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { it.id }) { manga ->
                    LibraryMangaCard(
                        manga = manga,
                        onOpenDetail = { onOpenDetail(manga) },
                        onOpenBinge = { onOpenBinge(manga) },
                        onRemoveFromCollection = { onRemoveFromCollection(manga.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryMangaCard(
    manga: MangaEntry,
    onOpenDetail: () -> Unit,
    onOpenBinge: () -> Unit,
    onRemoveFromCollection: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail)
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
                    Text(
                        manga.status.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        "· ${manga.origin.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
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
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (manga.score > 0.0) {
                        Text(
                            "· ★ ${"%.1f".format(manga.score)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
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
            }
            if (onRemoveFromCollection != null) {
                IconButton(onClick = onRemoveFromCollection) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Rimuovi dalla raccolta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                FilledTonalIconButton(onClick = onOpenBinge) {
                    Icon(Icons.Rounded.Bolt, contentDescription = "Binge mode")
                }
            }
        }
    }
}

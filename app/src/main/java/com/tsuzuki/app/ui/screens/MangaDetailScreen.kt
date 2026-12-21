package com.tsuzuki.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.MangaCollection
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.ReadingStatus
import com.tsuzuki.app.ui.components.CollectionEditorDialog
import com.tsuzuki.app.ui.components.collectionAccentByKey
import com.tsuzuki.app.ui.components.collectionIconByKey
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MangaDetailScreen(
    manga: MangaEntry,
    inLibrary: Boolean,
    isRefreshingChapters: Boolean = false,
    collections: List<MangaCollection> = emptyList(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onAddToLibrary: (ReadingStatus) -> Unit,
    onUpdate: (MangaEntry) -> Unit,
    onRefreshChapters: (Boolean) -> Unit = {},
    onToggleCollection: (String) -> Unit = {},
    onCreateCollection: (name: String, description: String, iconKey: String, colorKey: String) -> Unit = { _, _, _, _ -> },
    onOpenBinge: () -> Unit,
    onRemove: () -> Unit
) {
    var score by remember(manga.id, manga.score) { mutableFloatStateOf(manga.score.toFloat()) }
    var customTotalText by remember(manga.id, manga.customTotalChapters) {
        mutableStateOf(manga.customTotalChapters?.toString().orEmpty())
    }
    var showCreateCollection by remember { mutableStateOf(false) }

    LaunchedEffect(manga.id, inLibrary) {
        val stale = (System.currentTimeMillis() - manga.externalChaptersUpdatedAt) > 24L * 60L * 60L * 1000L
        if (inLibrary && (manga.externalPublicationStatus == null || (manga.customTotalChapters == null && (manga.effectiveTotalChapters == null || stale)))) {
            onRefreshChapters(true)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    FilledTonalIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    if (inLibrary) {
                        IconButton(onClick = onRemove) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Rimuovi",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 36.dp)
        ) {
            // Banner + Cover header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
            ) {
                AsyncImage(
                    model = manga.bannerUrl ?: manga.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp)
                ) {
                    AsyncImage(
                        model = manga.coverUrl,
                        contentDescription = manga.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 104.dp, height = 148.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        val (pubBg, pubFg, pubDot) = when (manga.effectivePublicationStatus.uppercase()) {
                            "FINISHED" -> Triple(Color(0xFF1B3B2B), Color(0xFF7BE4A8), Color(0xFF3DDC84))
                            "HIATUS" -> Triple(Color(0xFF3E2E14), Color(0xFFFFD27D), Color(0xFFFFB74D))
                            "CANCELLED" -> Triple(Color(0xFF421C22), Color(0xFFFF9AA2), Color(0xFFFF5252))
                            "NOT_YET_RELEASED" -> Triple(
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                MaterialTheme.colorScheme.secondary
                            )
                            else -> Triple(Color(0xFF16324A), Color(0xFF8CCBFF), Color(0xFF42A5F5))
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    manga.origin.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = pubBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(pubDot)
                                    )
                                    Text(
                                        manga.publicationStatusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = pubFg,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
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
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (!manga.isAniListBacked) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        "Solo locale",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            manga.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 3
                        )
                        val metaParts = buildList {
                            manga.effectiveTotalChapters?.let { add("$it cap.") }
                            manga.meanScore?.let { add("★ ${it / 10.0}") }
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                metaParts.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                if (!inLibrary) {
                    Button(
                        onClick = { onAddToLibrary(ReadingStatus.PLANNING) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Aggiungi a 'Da iniziare'")
                    }
                } else {
                    // Big Binge Mode CTA
                    Button(
                        onClick = onOpenBinge,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        val total = manga.effectiveTotalChapters
                        Text(
                            if (total != null) "Binge Mode · Cap. ${manga.progress} / $total"
                            else "Binge Mode · Cap. ${manga.progress}",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Status selector pills
                    Text("Stato lettura", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReadingStatus.entries) { st ->
                            FilterChip(
                                selected = manga.status == st,
                                onClick = { onUpdate(manga.copy(status = st)) },
                                label = { Text(st.label) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }

                    // Rating slider
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Il tuo voto", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(
                                    if (score > 0f) "★ ${"%.1f".format(score)} / 10" else "Nessun voto",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Slider(
                                value = score,
                                onValueChange = { score = (it * 2f).roundToInt() / 2f },
                                onValueChangeFinished = { onUpdate(manga.copy(score = score.toDouble())) },
                                valueRange = 0f..10f,
                                steps = 19
                            )
                        }
                    }

                    // Custom & MangaUpdates total chapters
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Capitoli usciti (per calcolare il +N)", style = MaterialTheme.typography.titleMedium)
                                    val muText = when {
                                        manga.externalChapters != null -> "MangaUpdates: ${manga.externalChapters} cap. usciti"
                                        manga.totalChapters != null -> "AniList: ${manga.totalChapters} cap."
                                        else -> "Non disponibile su AniList · premi Aggiorna"
                                    }
                                    Text(
                                        muText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { onRefreshChapters(false) },
                                    enabled = !isRefreshingChapters
                                ) {
                                    if (isRefreshingChapters) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Aggiorna da MangaUpdates")
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customTotalText,
                                    onValueChange = { customTotalText = it.filter { c -> c.isDigit() }.take(5) },
                                    placeholder = { Text(manga.effectiveTotalChapters?.toString() ?: "Es. 120") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        onUpdate(manga.copy(customTotalChapters = customTotalText.toIntOrNull()))
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text("Salva")
                                }
                            }
                        }
                    }

                    // Personal Collections selector
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Raccolte",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { showCreateCollection = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Nuova")
                                }
                            }
                            if (collections.isEmpty()) {
                                Text(
                                    "Nessuna raccolta creata. Tocca \"Nuova\" per organizzarlo in una raccolta.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    collections.forEach { col ->
                                        val selected = col.mangaIds.contains(manga.id)
                                        val accent = collectionAccentByKey(col.colorKey)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onToggleCollection(col.id) },
                                            label = { Text(col.name) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (selected) Icons.Rounded.Check else collectionIconByKey(col.iconKey),
                                                    contentDescription = null,
                                                    tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Genres
                if (manga.genres.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(manga.genres) { g ->
                            SuggestionChip(
                                onClick = {},
                                label = { Text(g) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }

                // Description
                if (manga.description.isNotBlank()) {
                    Text("Trama", style = MaterialTheme.typography.titleMedium)
                    Text(
                        manga.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Alternative titles (other languages / romaji / native)
                val altTitles = remember(manga.id, manga.title, manga.romajiTitle, manga.nativeTitle, manga.synonyms) {
                    manga.alternativeTitles
                }
                if (altTitles.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                "Titoli alternativi",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                altTitles.joinToString("\n"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateCollection) {
        CollectionEditorDialog(
            onDismiss = { showCreateCollection = false },
            onConfirm = { name, desc, iconKey, colorKey ->
                showCreateCollection = false
                onCreateCollection(name, desc, iconKey, colorKey)
            }
        )
    }
}

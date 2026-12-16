package com.mangaflow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.mangaflow.app.data.MangaEntry
import com.mangaflow.app.data.ReadingStatus
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaDetailScreen(
    manga: MangaEntry,
    inLibrary: Boolean,
    onBack: () -> Unit,
    onAddToLibrary: (ReadingStatus) -> Unit,
    onUpdate: (MangaEntry) -> Unit,
    onOpenBinge: () -> Unit,
    onRemove: () -> Unit
) {
    var score by remember(manga.id, manga.score) { mutableFloatStateOf(manga.score.toFloat()) }
    var customTotalText by remember(manga.id, manga.customTotalChapters) {
        mutableStateOf(manga.customTotalChapters?.toString().orEmpty())
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                        Text(
                            manga.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 3
                        )
                        manga.meanScore?.let {
                            Text(
                                "Media AniList: ★ ${it / 10.0}",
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
                        onClick = { onAddToLibrary(ReadingStatus.READING) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Aggiungi a 'Da Leggere'")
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

                    // Custom total chapters (super handy for ongoing manhwa where AniList chapters is null!)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text("Capitoli usciti (per calcolare il +N)", style = MaterialTheme.typography.titleMedium)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customTotalText,
                                    onValueChange = { customTotalText = it.filter { c -> c.isDigit() }.take(5) },
                                    placeholder = { Text(manga.totalChapters?.toString() ?: "Es. 120") },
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
            }
        }
    }
}

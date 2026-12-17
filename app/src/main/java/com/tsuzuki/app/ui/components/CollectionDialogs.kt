package com.tsuzuki.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.MangaCollection
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.data.ThemeAccent

val CollectionIconOptions: List<Pair<String, ImageVector>> = listOf(
    "bookmark" to Icons.Rounded.Bookmark,
    "favorite" to Icons.Rounded.Favorite,
    "star" to Icons.Rounded.Star,
    "flame" to Icons.Rounded.LocalFireDepartment,
    "stories" to Icons.Rounded.AutoStories,
    "bolt" to Icons.Rounded.Bolt,
    "folder" to Icons.Rounded.Folder,
    "trophy" to Icons.Rounded.EmojiEvents,
    "explore" to Icons.Rounded.Explore,
    "night" to Icons.Rounded.DarkMode,
    "sparkle" to Icons.Rounded.AutoAwesome,
    "heart_broken" to Icons.Rounded.Psychology
)

fun collectionIconByKey(key: String): ImageVector {
    return CollectionIconOptions.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Bookmark
}

fun collectionAccentByKey(key: String): Color {
    val accent = ThemeAccent.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
        ?: ThemeAccent.CORAL
    return Color(accent.swatchHex)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionEditorDialog(
    initial: MangaCollection? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, iconKey: String, colorKey: String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var iconKey by remember(initial) { mutableStateOf(initial?.iconKey ?: "bookmark") }
    var colorKey by remember(initial) { mutableStateOf(initial?.colorKey ?: ThemeAccent.CORAL.name) }

    val selectedColor = collectionAccentByKey(colorKey)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(selectedColor.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = collectionIconByKey(iconKey),
                    contentDescription = null,
                    tint = selectedColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        title = {
            Text(if (initial == null) "Nuova raccolta" else "Modifica raccolta")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it },
                    label = { Text("Nome") },
                    placeholder = { Text("Es. Preferiti, Isekai top...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 160) description = it },
                    label = { Text("Descrizione (opzionale)") },
                    placeholder = { Text("Breve nota sulla raccolta") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Colore", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ThemeAccent.entries.forEach { accent ->
                        val c = Color(accent.swatchHex)
                        val isSelected = colorKey.equals(accent.name, ignoreCase = true)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable { colorKey = accent.name }
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = accent.label,
                                    tint = if (c.luminance() > 0.45f) Color(0xFF141214) else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Text("Icona", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CollectionIconOptions.forEach { (key, icon) ->
                        val isSelected = iconKey == key
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) selectedColor.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.5.dp, selectedColor, RoundedCornerShape(12.dp))
                                    } else Modifier
                                )
                                .clickable { iconKey = key }
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = key,
                                tint = if (isSelected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), description.trim(), iconKey, colorKey) },
                enabled = name.isNotBlank()
            ) {
                Text(if (initial == null) "Crea" else "Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@Composable
fun ManageCollectionTitlesDialog(
    collection: MangaCollection,
    library: List<MangaEntry>,
    onDismiss: () -> Unit,
    onSave: (List<Int>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val selectedIds = remember(collection.id) {
        mutableStateListOf<Int>().apply { addAll(collection.mangaIds) }
    }
    val filtered = remember(library, search) {
        val q = search.trim()
        val list = if (q.isBlank()) library else library.filter { it.title.contains(q, ignoreCase = true) }
        list.sortedByDescending { selectedIds.contains(it.id) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Gestisci titoli", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${collection.name} · ${selectedIds.size} selezionati",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cerca nella libreria...") },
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
                    modifier = Modifier.fillMaxWidth()
                )

                if (filtered.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    ) {
                        Text(
                            "Nessun titolo trovato",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(filtered, key = { it.id }) { manga ->
                            val checked = selectedIds.contains(manga.id)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (checked) selectedIds.remove(manga.id) else selectedIds.add(manga.id)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                AsyncImage(
                                    model = manga.coverUrl,
                                    contentDescription = manga.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 36.dp, height = 50.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        manga.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${manga.status.label} · Cap. ${manga.progress}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) {
                                            if (!selectedIds.contains(manga.id)) selectedIds.add(manga.id)
                                        } else {
                                            selectedIds.remove(manga.id)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedIds.toList()) }) {
                Text("Salva (${selectedIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

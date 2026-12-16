package com.tsuzuki.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.AniListAccount
import com.tsuzuki.app.data.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AniListProfileSheet(
    account: AniListAccount,
    themeMode: ThemeMode,
    isSyncing: Boolean,
    isRefreshingChapters: Boolean,
    chapterRefreshStatus: String?,
    weeklyAutoRefreshEnabled: Boolean,
    lastWeeklyRefreshAt: Long,
    isCheckingUpdate: Boolean,
    currentVersion: String,
    onDismiss: () -> Unit,
    onImportUsername: (String) -> Unit,
    onConnectToken: (String) -> Unit,
    onSaveClientId: (String) -> Unit,
    onSyncNow: () -> Unit,
    onRefreshChapters: () -> Unit,
    onToggleWeeklyAutoRefresh: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var usernameInput by remember(account.username) { mutableStateOf(account.username) }
    var tokenInput by remember { mutableStateOf("") }
    var clientIdInput by remember(account.oauthClientId) { mutableStateOf(account.oauthClientId) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Account AniList & Aspetto",
                style = MaterialTheme.typography.titleLarge
            )

            // Connected Status Card
            if (account.isAuthenticated || account.hasUsername) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        if (!account.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = account.avatarUrl,
                                contentDescription = account.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "@${account.username}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (account.isAuthenticated) "Sync bidirezionale attiva" else "Solo import (aggiungi token per sync bidirezionale)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (account.isAuthenticated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDisconnect) {
                            Icon(Icons.Rounded.Logout, contentDescription = "Scollega")
                        }
                    }
                }

                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Sincronizzazione...")
                    } else {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sincronizza lista AniList ora")
                    }
                }
            }

            // Section 1: Quick Import by Username
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Import rapido con Username", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Importa subito tutti i tuoi manga e manhwa dal tuo profilo AniList pubblico.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text("Username AniList") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = { onImportUsername(usernameInput) },
                        enabled = !isSyncing && usernameInput.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Importa da AniList")
                    }
                }
            }

            // Section 2: Two-way OAuth Sync
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sync bidirezionale (OAuth AniList)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Per aggiornare automaticamente AniList ogni volta che segni capitoli:\n" +
                            "1. Tocca 'Crea Client AniList' e imposta Redirect URL su tsuzuki://auth\n" +
                            "2. Inserisci il Client ID qui sotto e tocca 'Accedi con AniList'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString("tsuzuki://auth"))
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://anilist.co/settings/developer"))
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Crea Client", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString("tsuzuki://auth"))
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copia URL", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copia URL")
                        }
                    }

                    OutlinedTextField(
                        value = clientIdInput,
                        onValueChange = {
                            clientIdInput = it.filter { ch -> ch.isDigit() }
                            onSaveClientId(clientIdInput)
                        },
                        label = { Text("AniList Client ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveClientId(clientIdInput)
                            val url = "https://anilist.co/api/v2/oauth/authorize?client_id=${clientIdInput.trim()}&response_type=token"
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        },
                        enabled = clientIdInput.isNotBlank() && !isSyncing,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Accedi con AniList")
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Oppure incolla Token OAuth") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = { onConnectToken(tokenInput) },
                        enabled = tokenInput.isNotBlank() && !isSyncing,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Collega con Token")
                    }
                }
            }

            // Section 3: MangaUpdates External Chapters Refresh
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Capitoli usciti (MangaUpdates)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Recupera automaticamente l'ultimo capitolo uscito per tutte le serie in lettura (anche manhwa e manhua dove AniList non mostra il totale).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aggiornamento automatico settimanale", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            val sub = if (lastWeeklyRefreshAt > 0L) {
                                val fmt = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
                                "Ogni lunedì · ultimo: ${fmt.format(java.util.Date(lastWeeklyRefreshAt))}"
                            } else {
                                "Ogni lunedì mattina (solo con rete)"
                            }
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = weeklyAutoRefreshEnabled,
                            onCheckedChange = onToggleWeeklyAutoRefresh
                        )
                    }
                    FilledTonalButton(
                        onClick = onRefreshChapters,
                        enabled = !isRefreshingChapters,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isRefreshingChapters) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(chapterRefreshStatus ?: "Aggiornamento capitoli...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Aggiorna capitoli da MangaUpdates")
                        }
                    }
                }
            }

            // Section 4: Theme selector (Material 3 1.5 Expressive)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Tema Material 3", style = MaterialTheme.typography.titleMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.AMOLED -> "AMOLED"
                                            ThemeMode.DYNAMIC -> "Dinamico"
                                            ThemeMode.LIGHT -> "Chiaro"
                                        },
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }

            // Section 4: GitHub Auto-Updater
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tsuzuki v$currentVersion", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Aggiornamenti automatici da GitHub",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onCheckUpdate,
                        enabled = !isCheckingUpdate,
                        shape = RoundedCornerShape(50)
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Aggiorna")
                        }
                    }
                }
            }
        }
    }
}

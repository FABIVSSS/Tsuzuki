package com.tsuzuki.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.AniListAccount
import com.tsuzuki.app.data.AutoRefreshFrequency
import com.tsuzuki.app.data.ThemeAccent
import com.tsuzuki.app.data.ThemeBackground
import com.tsuzuki.app.data.ThemeMode
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    account: AniListAccount,
    themeMode: ThemeMode,
    themeAccent: ThemeAccent,
    themeBackground: ThemeBackground = ThemeBackground.DEFAULT,
    isSyncing: Boolean,
    isRefreshingChapters: Boolean,
    chapterRefreshStatus: String?,
    autoRefreshFrequency: AutoRefreshFrequency,
    lastWeeklyRefreshAt: Long,
    notificationsEnabled: Boolean,
    isCheckingUpdate: Boolean,
    currentVersion: String,
    listState: LazyListState = rememberLazyListState(),
    onImportUsername: (String) -> Unit,
    onConnectToken: (String) -> Unit,
    onSaveClientId: (String) -> Unit,
    onSyncNow: () -> Unit,
    onRefreshChapters: () -> Unit,
    onAutoRefreshFrequencyChange: (AutoRefreshFrequency) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemeAccentChange: (ThemeAccent) -> Unit,
    onThemeBackgroundChange: (ThemeBackground) -> Unit = {},
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val isConnected = account.isAuthenticated || account.hasUsername
    var usernameInput by remember(account.username) { mutableStateOf(account.username) }
    var tokenInput by remember { mutableStateOf("") }
    var clientIdInput by remember(account.oauthClientId) { mutableStateOf(account.oauthClientId) }
    var showAuthOptions by remember(isConnected) { mutableStateOf(!isConnected) }
    var showOAuthDetails by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsEnabledChange(granted)
    }

    val isDynamicActive = themeMode == ThemeMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            Text(
                text = "Impostazioni",
                style = MaterialTheme.typography.displaySmall
            )
        }

        // 1. Account AniList
        item {
            SettingsSectionCard(
                title = "Account AniList",
                icon = Icons.Rounded.Sync
            ) {
                if (isConnected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(12.dp)
                    ) {
                        if (!account.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = account.avatarUrl,
                                contentDescription = account.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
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
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (account.isAuthenticated) "Sync bidirezionale attiva"
                                else "Solo import · aggiungi token per sync bidirezionale",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (account.isAuthenticated) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDisconnect) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Scollega")
                        }
                    }

                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Sincronizzazione...")
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sincronizza lista ora")
                        }
                    }

                    TextButton(
                        onClick = { showAuthOptions = !showAuthOptions },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showAuthOptions) "Nascondi opzioni accesso" else "Modifica accesso / Token OAuth")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (showAuthOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAuthOptions) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Importa i tuoi manga e manhwa dal profilo AniList pubblico, oppure configura OAuth per la sync automatica.",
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
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Importa da AniList")
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showOAuthDetails = !showOAuthDetails }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                "Sync bidirezionale (OAuth / Token)",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                if (showOAuthDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null
                            )
                        }

                        AnimatedVisibility(visible = showOAuthDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "1. Tocca 'Crea Client' e imposta Redirect URL su tsuzuki://auth\n" +
                                        "2. Inserisci il Client ID qui sotto e tocca 'Accedi con AniList'.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString("tsuzuki://auth"))
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://anilist.co/settings/developer"))
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Crea Client", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { clipboard.setText(AnnotatedString("tsuzuki://auth")) },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Accedi con AniList")
                                }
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
                    }
                }
            }
        }

        // 2. Capitoli e aggiornamenti (MangaUpdates)
        item {
            SettingsSectionCard(
                title = "Capitoli e stati",
                icon = Icons.Rounded.AutoAwesome
            ) {
                val sub = if (lastWeeklyRefreshAt > 0L) {
                    val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                    "Aggiornamento automatico da MangaUpdates in background (rete e batteria ok) · ultimo: ${fmt.format(Date(lastWeeklyRefreshAt))}"
                } else {
                    "Aggiorna automaticamente capitoli usciti e stato di pubblicazione da MangaUpdates."
                }
                Text(
                    sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AutoRefreshFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = autoRefreshFrequency == freq,
                            onClick = { onAutoRefreshFrequencyChange(freq) },
                            label = { Text(freq.label, fontWeight = FontWeight.Medium) },
                            shape = RoundedCornerShape(50)
                        )
                    }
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
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Aggiorna capitoli da MangaUpdates")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Notifiche nuovi capitoli",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Avvisa quando l'aggiornamento automatico trova nuovi capitoli per le serie in lettura.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onNotificationsEnabledChange(true)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onNotificationsEnabledChange(wantEnabled)
                            }
                        }
                    )
                }
            }
        }

        // 3. Aspetto e tema
        item {
            SettingsSectionCard(
                title = "Aspetto e tema",
                icon = Icons.Rounded.Palette
            ) {
                Text(
                    "Modalità",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label, fontWeight = FontWeight.Medium) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Colore accento",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (isDynamicActive) "Material You" else themeAccent.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (isDynamicActive) {
                    Text(
                        "In modalità Dinamico il colore segue automaticamente lo sfondo di Android e il tema chiaro/scuro di sistema.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isDynamicActive) 0.45f else 1f)
                ) {
                    ThemeAccent.entries.forEach { accent ->
                        val c = Color(accent.swatchHex)
                        val isSelected = themeAccent == accent
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (isSelected && !isDynamicActive) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable {
                                    onThemeAccentChange(accent)
                                    if (isDynamicActive) {
                                        onThemeModeChange(ThemeMode.AMOLED)
                                    }
                                }
                        ) {
                            if (isSelected && !isDynamicActive) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = accent.label,
                                    tint = if (c.luminance() > 0.45f) Color(0xFF141214) else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                val previewDark = when (themeMode) {
                    ThemeMode.AMOLED, ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.DYNAMIC -> isSystemInDarkTheme()
                }
                val systemDarkNow = isSystemInDarkTheme()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Colore sfondo",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (isDynamicActive) "Material You" else themeBackground.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isDynamicActive) 0.45f else 1f)
                ) {
                    ThemeBackground.entries.forEach { bgChoice ->
                        val c = Color(if (previewDark) bgChoice.darkHex else bgChoice.lightHex)
                        val isSelected = themeBackground == bgChoice
                        val borderColor = if (isSelected && !isDynamicActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (isSelected && !isDynamicActive) 2.5.dp else 1.2.dp,
                                    color = borderColor,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onThemeBackgroundChange(bgChoice)
                                    if (isDynamicActive) {
                                        onThemeModeChange(if (systemDarkNow) ThemeMode.DARK else ThemeMode.LIGHT)
                                    }
                                }
                        ) {
                            if (isSelected && !isDynamicActive) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = bgChoice.label,
                                    tint = if (c.luminance() > 0.45f) Color(0xFF141214) else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Backup locale
        item {
            SettingsSectionCard(
                title = "Backup locale",
                icon = Icons.Rounded.Save
            ) {
                Text(
                    "Salva o ripristina libreria, raccolte personali, cronologia e impostazioni in un file JSON (il token AniList non viene incluso).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = {
                            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"))
                            exportLauncher.launch("tsuzuki-backup-$stamp.json")
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Esporta")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ripristina")
                    }
                }
            }
        }

        // 5. App e aggiornamenti (GitHub)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tsuzuki v$currentVersion", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Aggiornamenti da GitHub",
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
                            Text("Controlla")
                        }
                    }
                }
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        val fileName = remember(uri) {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            icon = { Icon(Icons.Rounded.Restore, contentDescription = null) },
            title = { Text("Ripristinare il backup?") },
            text = {
                val label = if (!fileName.isNullOrBlank()) "\"$fileName\"" else "il file selezionato"
                Text("La libreria, le raccolte e la cronologia locali attuali verranno sostituite con i dati di $label.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        onImportBackup(uri)
                    }
                ) {
                    Text("Ripristina")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

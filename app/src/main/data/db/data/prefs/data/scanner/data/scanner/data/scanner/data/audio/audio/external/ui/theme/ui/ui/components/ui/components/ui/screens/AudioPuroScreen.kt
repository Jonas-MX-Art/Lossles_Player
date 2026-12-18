package com.audiopuro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audiopuro.app.data.db.TrackEntity
import com.audiopuro.app.ui.MainViewModel
import com.audiopuro.app.ui.components.FftMeterView
import com.audiopuro.app.ui.components.TransportBar
import com.audiopuro.app.ui.components.formatTime
import com.audiopuro.app.ui.theme.*

@Composable
fun AudioPuroScreen(
    viewModel: MainViewModel,
    hasVisualizerPermission: Boolean,
    onRequestVisualizerPermission: () -> Unit,
    onPickFolder: () -> Unit
) {
    val palette = LocalPalette.current
    val tracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val transport by viewModel.transport.collectAsStateWithLifecycle()
    val bands by viewModel.bands.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val configuredPkg by viewModel.externalPkg.collectAsStateWithLifecycle()
    val configuredUrl by viewModel.externalUrl.collectAsStateWithLifecycle()

    var showPaletteDialog by remember { mutableStateOf(false) }
    var showFoldersDialog by remember { mutableStateOf(false) }
    var showExternalDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PureBlack,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("AUDIO PURO", color = InkPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text("FLAC · WAV · FLAT BIT-DIRECT", color = palette.accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                Row {
                    // Acceso directo a Seeker o app externa configurada (toque largo abre configuración)
                    IconButton(onClick = {
                        if (!viewModel.launchExternalSearch()) showExternalDialog = true
                    }) {
                        Icon(Icons.Rounded.TravelExplore, contentDescription = "Seeker / Buscar", tint = InkMuted)
                    }
                    IconButton(onClick = { showExternalDialog = true }) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Configurar acceso externo", tint = InkMuted)
                    }
                    IconButton(onClick = { showFoldersDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Carpetas SAF", tint = InkMuted)
                    }
                    IconButton(onClick = { showPaletteDialog = true }) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Tema OLED", tint = palette.accent)
                    }
                }
            }
        },
        bottomBar = {
            TransportBar(
                track = currentTrack,
                transport = transport,
                onPlayPause = viewModel::togglePlayPause,
                onPrev = viewModel::previous,
                onNext = viewModel::next,
                onSeek = viewModel::seekTo,
                onCycleRepeat = viewModel::cycleRepeat,
                onToggleShuffle = viewModel::toggleShuffle
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            FftMeterView(
                bands = bands,
                hasPermission = hasVisualizerPermission,
                onRequestPermission = onRequestVisualizerPermission
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text("Buscar pista, artista o FLAC/WAV...", color = InkMuted, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = InkMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PanelDark,
                    unfocusedContainerColor = PanelDark,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (scanning) {
                LinearProgressIndicator(
                    color = palette.accent,
                    trackColor = PanelElevated,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            if (tracks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Sin archivos FLAC o WAV indexados", color = InkMuted)
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onPickFolder,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = PureBlack)
                        ) {
                            Text("Añadir carpeta de música", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(tracks, key = { it.uri }) { item ->
                        TrackItemRow(
                            track = item,
                            selected = item.uri == currentTrack?.uri,
                            onClick = { viewModel.playTrack(item) }
                        )
                    }
                }
            }
        }
    }

    if (showPaletteDialog) {
        AlertDialog(
            onDismissRequest = { showPaletteDialog = false },
            containerColor = PanelDark,
            title = { Text("Paleta OLED", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OledPalette.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (option == palette) PanelElevated else PureBlack)
                                .clickable { viewModel.setPalette(option); showPaletteDialog = false }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(option.accent))
                            Spacer(Modifier.width(12.dp))
                            Text(option.label, color = InkPrimary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPaletteDialog = false }) { Text("Cerrar", color = palette.accent) } }
        )
    }

    if (showFoldersDialog) {
        AlertDialog(
            onDismissRequest = { showFoldersDialog = false },
            containerColor = PanelDark,
            title = { Text("Carpetas persistentes (SAF)", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (folders.isEmpty()) Text("No hay carpetas añadidas.", color = InkMuted)
                    folders.forEach { f ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(f.displayName, color = InkPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { viewModel.removeFolder(f.treeUri) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar", tint = InkMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFoldersDialog = false; onPickFolder() }) {
                    Text("Añadir carpeta", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.rescanAll(); showFoldersDialog = false }) {
                    Text("Reescanear", color = InkPrimary)
                }
            }
        )
    }

    if (showExternalDialog) {
        val options = remember { viewModel.availableExternalApps() }
        var selectedPkg by remember { mutableStateOf(configuredPkg) }
        var urlText by remember { mutableStateOf(configuredUrl) }

        AlertDialog(
            onDismissRequest = { showExternalDialog = false },
            containerColor = PanelDark,
            title = { Text("Acceso a Seeker / Búsqueda externa", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (viewModel.hasSeekerInstalled()) "Seeker detectado en el dispositivo."
                        else "Seeker no detectado; elige un navegador o app.",
                        color = InkMuted,
                        fontSize = 12.sp
                    )
                    options.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selectedPkg == opt.packageName) PanelElevated else PureBlack)
                                .clickable { selectedPkg = opt.packageName }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedPkg == opt.packageName, onClick = { selectedPkg = opt.packageName })
                            Text(opt.label, color = InkPrimary, fontSize = 13.sp)
                        }
                    }
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        label = { Text("URL de respaldo", color = InkMuted) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveExternalConfig(selectedPkg, urlText)
                    showExternalDialog = false
                    viewModel.launchExternalSearch()
                }) { Text("Guardar y abrir", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showExternalDialog = false }) { Text("Cancelar", color = InkMuted) }
            }
        )
    }
}

@Composable
private fun TrackItemRow(track: TrackEntity, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) PanelElevated else PanelDark)
            .border(1.dp, if (selected) palette.accent else HairlineBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, color = if (selected) palette.accent else InkPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${track.artist} · ${track.album}", color = InkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                "${track.format} · ${track.formattedSampleRate()} · ${track.formattedBitDepth()} · ${track.formattedChannels()}",
                color = if (selected) palette.secondary else InkMuted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(formatTime(track.durationMs), color = InkMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

package com.danymaxapps.navegadorbro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.DetectedMedia
import com.danymaxapps.navegadorbro.cast.TvCastController
import com.danymaxapps.navegadorbro.cast.TvCastUiState
import com.danymaxapps.navegadorbro.cast.TvDevice
import com.danymaxapps.navegadorbro.cast.TvProtocol
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens

@Composable
fun TvRemoteScreen(
    media: DetectedMedia,
    userAgent: String,
    isIncognito: Boolean,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val castController = remember(ctx) { TvCastController(ctx) }
    val state by castController.state.collectAsState()
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    val requestExit = {
        if (state.connectedDevice != null) {
            showDisconnectConfirm = true
        } else {
            castController.stopAndDisconnect()
            onClose()
        }
    }

    LaunchedEffect(castController) {
        castController.startDiscovery()
    }
    DisposableEffect(castController) {
        onDispose { castController.release() }
    }
    BackHandler(enabled = true) {
        requestExit()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1224), BroColors.BgDark, Color(0xFF060B16)),
                ),
            )
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = requestExit) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = BroI18n.tr("Volver", "Back", "Retour"),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Icon(
                if (state.connectedDevice != null) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = state.connectedDevice?.name ?: BroI18n.tr("Enviar a TV", "Cast to TV", "Diffuser sur TV"),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.connectedDevice == null) {
                if (state.scanning) {
                    CircularProgressIndicator(color = Color(0xFF38BDF8), strokeWidth = 2.5.dp, modifier = Modifier.padding(10.dp).size(20.dp))
                } else {
                    IconButton(onClick = { castController.startDiscovery() }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = BroI18n.tr("Buscar TVs", "Scan TVs", "Rechercher des TV"),
                            tint = Color(0xFF38BDF8),
                        )
                    }
                }
            }
        }

        if (state.connectedDevice == null) {
            DevicePickerBody(
                state = state,
                media = media,
                onSelect = { dev -> castController.castTo(dev, media, userAgent, isIncognito) },
                onRescan = { castController.startDiscovery() },
                modifier = Modifier.weight(1f),
            )
        } else {
            RemoteControlBody(
                state = state,
                media = media,
                onTogglePlayPause = { castController.togglePlayPause() },
                onSkipBy = { castController.skipBy(it) },
                onSeekTo = { castController.seekTo(it) },
                onSetVolume = { castController.setVolume(it) },
                onToggleMute = { castController.toggleMute() },
                onDisconnect = { castController.stopAndDisconnect() },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showDisconnectConfirm) {
        AlertDialog(
            onDismissRequest = { showDisconnectConfirm = false },
            containerColor = BroColors.DialogBg,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            shape = RoundedCornerShape(BroDimens.DialogRadius),
            title = {
                Text(
                    BroI18n.tr("¿Detener reproducción en TV?", "Stop casting to TV?", "Arrêter la diffusion TV ?"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    BroI18n.tr(
                        "Salir de esta pantalla detendrá el video en ${state.connectedDevice?.name ?: "la TV"}.",
                        "Leaving this screen will stop playback on ${state.connectedDevice?.name ?: "the TV"}.",
                        "Quitter cet écran arrêtera la lecture sur ${state.connectedDevice?.name ?: "la TV"}.",
                    ),
                    color = BroColors.TextMuted,
                    fontSize = 13.5.sp,
                )
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectConfirm = false }) {
                    Text(BroI18n.tr("Seguir viendo", "Keep casting", "Continuer"), color = BroColors.TextMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisconnectConfirm = false
                    castController.stopAndDisconnect()
                    onClose()
                }) {
                    Text(
                        BroI18n.tr("Detener y salir", "Stop & exit", "Arrêter et quitter"),
                        color = BroColors.DangerRed,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )
    }
}

@Composable
private fun DevicePickerBody(
    state: TvCastUiState,
    media: DetectedMedia,
    onSelect: (TvDevice) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        // Video pill preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(BroColors.SurfaceDark)
                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF38BDF8).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tv, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(media.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(media.extension, media.quality).filter { it.isNotBlank() }.joinToString(" · "),
                    color = BroColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = BroI18n.tr("Dispositivos en tu Wi-Fi (Chromecast y DLNA)", "Devices on your Wi-Fi (Chromecast & DLNA)", "Appareils sur votre Wi-Fi (Chromecast et DLNA)"),
            color = BroColors.TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))

        if (state.errorMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x33EF4444))
                    .border(1.dp, Color(0x88EF4444), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(state.errorMessage, color = Color(0xFFFCA5A5), fontSize = 12.5.sp)
            }
        }

        if (state.devices.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    if (state.scanning) {
                        CircularProgressIndicator(color = Color(0xFF38BDF8), strokeWidth = 3.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            BroI18n.tr("Buscando Chromecast y Smart TVs...", "Searching for Chromecast & Smart TVs...", "Recherche de Chromecast et Smart TV..."),
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Icon(Icons.Rounded.Tv, null, tint = BroColors.TextMuted, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            BroI18n.tr(
                                "No se encontraron TVs.\nAsegúrate de estar en el mismo Wi-Fi que tu Chromecast o Sony Bravia.",
                                "No TVs found.\nMake sure you are on the same Wi-Fi as your Chromecast or Smart TV.",
                                "Aucune TV trouvée.\nVérifiez que vous êtes sur le même Wi-Fi.",
                            ),
                            color = BroColors.TextMuted,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRescan,
                            colors = ButtonDefaults.buttonColors(containerColor = BroColors.AccentBlue),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(BroI18n.tr("Buscar de nuevo", "Scan again", "Rechercher"), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(state.devices, key = { it.id }) { dev ->
                    val isCast = dev.protocol == TvProtocol.GOOGLE_CAST
                    val badgeColor = if (isCast) Color(0xFF38BDF8) else Color(0xFF34D399)
                    val badgeText = if (isCast) "Chromecast" else "DLNA"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(BroColors.SurfaceDark)
                            .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
                            .clickable { onSelect(dev) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(badgeColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (isCast) Icons.Rounded.Cast else Icons.Rounded.Tv, null, tint = badgeColor, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(badgeColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(badgeText, color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}


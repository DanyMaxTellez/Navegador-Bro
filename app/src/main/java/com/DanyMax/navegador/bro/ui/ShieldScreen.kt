package com.DanyMax.navegador.bro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DanyMax.navegador.bro.data.ShieldConfig
import com.DanyMax.navegador.bro.theme.BroColors

@Composable
fun ShieldScreen(
    config: ShieldConfig,
    currentSiteHost: String,
    onBack: () -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleAntiRedirect: (Boolean) -> Unit,
    onToggleHttpsOnly: (Boolean) -> Unit,
    onOpenFilters: () -> Unit,
    onAddWhitelist: (String) -> Unit,
    onRemoveWhitelist: (String) -> Unit,
) {
    var domainInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BroColors.BgDark)
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, contentDescription = "Volver", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Escudo Web", "Web Shield", "Bouclier Web"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToggleCard(
                title = com.DanyMax.navegador.bro.i18n.BroI18n.tr("Bloquear anuncios y rastreadores", "Block ads & trackers", "Bloquer pubs et traqueurs"),
                subtitle = if (config.adBlockEnabled) {
                    com.DanyMax.navegador.bro.i18n.BroI18n.tr(
                        "${config.totalActiveRules} dominios bloqueados activos",
                        "${config.totalActiveRules} active blocked domains",
                        "${config.totalActiveRules} domaines bloqués actifs",
                    )
                } else {
                    com.DanyMax.navegador.bro.i18n.BroI18n.tr(
                        "Desactivado · ${config.totalActiveRules} dominios en pausa",
                        "Disabled · ${config.totalActiveRules} domains paused",
                        "Désactivé · ${config.totalActiveRules} domaines en pause",
                    )
                },
                checked = config.adBlockEnabled,
                onCheckedChange = onToggleAdBlock,
            )
            ToggleCard(
                title = com.DanyMax.navegador.bro.i18n.BroI18n.tr("Escudo Anti-redirecciones", "Anti-Redirect Shield", "Bouclier Anti-redirection"),
                subtitle = com.DanyMax.navegador.bro.i18n.BroI18n.tr(
                    "Impide que una web te envíe a otra sin tu permiso y bloquea redirecciones de publicidad",
                    "Prevents sites from redirecting you without permission and blocks ad redirects",
                    "Empêche les redirections forcées et bloque les redirections publicitaires",
                ),
                checked = config.antiRedirectEnabled,
                onCheckedChange = onToggleAntiRedirect,
            )
            ToggleCard(
                title = com.DanyMax.navegador.bro.i18n.BroI18n.tr("Modo solo HTTPS", "HTTPS-Only Mode", "Mode HTTPS uniquement"),
                subtitle = com.DanyMax.navegador.bro.i18n.BroI18n.tr(
                    "Actualiza automáticamente enlaces HTTP a HTTPS seguro (con opción de permitir si un sitio no tiene HTTPS)",
                    "Automatically upgrades HTTP links to secure HTTPS (with fallback option if unavailable)",
                    "Passe automatiquement les liens HTTP en HTTPS sécurisé (avec option d'exception)",
                ),
                checked = config.httpsOnlyEnabled,
                onCheckedChange = onToggleHttpsOnly,
            )
            val activeLists = config.lists.count { it.enabled }
            val downloadedLists = config.lists.count { it.enabled && it.lastUpdatedMs > 0L }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BroColors.SurfaceDark)
                    .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenFilters)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFFEF4444).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Filtros de anuncios", "Ad filter lists", "Listes de filtres"), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        com.DanyMax.navegador.bro.i18n.BroI18n.tr(
                            "$activeLists listas activas ($downloadedLists descargadas) · EasyList, EasyPrivacy...",
                            "$activeLists active lists ($downloadedLists downloaded) · EasyList, EasyPrivacy...",
                            "$activeLists listes actives ($downloadedLists téléchargées) · EasyList, EasyPrivacy...",
                        ),
                        color = BroColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = BroColors.TextMuted)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BroColors.SurfaceDark)
                    .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
            ) {
                Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Lista blanca", "Whitelist", "Liste blanche"), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Sitios donde permites anuncios o redirecciones", "Sites where ads or redirects are allowed", "Sites où les pubs ou redirections sont autorisées"), color = BroColors.TextMuted, fontSize = 12.sp)
                if (currentSiteHost.isNotBlank() && currentSiteHost.lowercase() !in config.whitelist) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onAddWhitelist(currentSiteHost) },
                        colors = ButtonDefaults.buttonColors(containerColor = BroColors.DrawerSurface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = Color(0xFF22D3EE), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            com.DanyMax.navegador.bro.i18n.BroI18n.tr("Permitir $currentSiteHost", "Allow $currentSiteHost", "Autoriser $currentSiteHost"),
                            color = Color(0xFF22D3EE),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        placeholder = {
                            Text(
                                com.DanyMax.navegador.bro.i18n.BroI18n.tr("ejemplo.com", "example.com", "exemple.com"),
                                color = BroColors.TextMuted,
                                fontSize = 13.sp,
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = BroColors.AccentBlue,
                            unfocusedBorderColor = BroColors.DockBorder,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (domainInput.isNotBlank()) {
                                onAddWhitelist(domainInput)
                                domainInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BroColors.AccentBlue),
                    ) { Text(com.DanyMax.navegador.bro.i18n.BroI18n.tr("Añadir", "Add", "Ajouter"), color = Color.White) }
                }
                if (config.whitelist.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    config.whitelist.sorted().forEach { site ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(site, color = Color.White, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemoveWhitelist(site) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar", tint = BroColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleCard(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BroColors.SurfaceDark)
            .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = BroColors.TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BroColors.AccentBlue),
        )
    }
}

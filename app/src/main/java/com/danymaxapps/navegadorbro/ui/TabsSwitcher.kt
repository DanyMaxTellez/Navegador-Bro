package com.danymaxapps.navegadorbro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.browser.BrowserTab
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens

private val CARD_TINTS = listOf(
    Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFF0D9488),
    Color(0xFFDC2626), Color(0xFFD97706), Color(0xFF4F46E5),
)

@Composable
fun TabsSwitcherScreen(
    tabs: List<BrowserTab>,
    activeIndex: Int,
    incognitoMode: Boolean,
    onSelect: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onNewTab: () -> Unit,
    onToggleIncognito: () -> Unit,
    onCloseAll: () -> Unit,
    onBack: () -> Unit,
) {
    val cardHeight = 228.dp
    val step = 112.dp
    val totalHeight = if (tabs.isEmpty()) 0.dp else cardHeight + step * (tabs.size - 1) + 172.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF2080E1C))
            .clickable(
                interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onBack,
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Volver", "Back", "Retour"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Pestañas", "Tabs", "Onglets"), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                if (incognitoMode) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("INCÓGNITO", "INCOGNITO", "PRIVÉ"),
                        color = Color(0xFFE9D5FF),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x559333EA))
                            .border(1.dp, Color(0xAA9333EA), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            if (tabs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = onBack,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (incognitoMode) {
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                                "Modo incógnito activo · Pulsa + o navega sin dejar rastros",
                                "Incognito mode active · Tap + or browse without a trace",
                                "Navigation privée active · Appuyez sur + pour naviguer sans trace",
                            )
                        } else {
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                                "Sin pestañas abiertas · Pulsa + o activa Incógnito",
                                "No open tabs · Tap + or enable Incognito",
                                "Aucun onglet ouvert · Appuyez sur + ou activez Privé",
                            )
                        },
                        color = BroColors.TextMuted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = onBack,
                        )
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
                        tabs.forEachIndexed { i, tab ->
                            val tint = CARD_TINTS[(tab.host.hashCode() and 0x7fffffff) % CARD_TINTS.size]
                            StackedTabCard(
                                tab = tab,
                                active = i == activeIndex,
                                tint = tint,
                                onTap = { onSelect(i); onBack() },
                                onClose = { onCloseTab(i) },
                                modifier = Modifier.fillMaxWidth().height(cardHeight).offset(y = step * i),
                            )
                        }
                    }
                }
            }
        }
        var showCloseAllConfirm by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .consumeClicks(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedVisibility(
                visible = tabs.isNotEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + scaleOut(targetScale = 0.92f),
            ) {
                Box(
                    modifier = Modifier
                        .shadow(6.dp, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xD91A2538))
                        .border(1.dp, Color(0x4DFFFFFF), RoundedCornerShape(999.dp))
                        .clickable {
                            if (tabs.size <= 1) {
                                onCloseAll(); onBack()
                            } else {
                                showCloseAllConfirm = true
                            }
                        }
                        .padding(horizontal = 22.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Cerrar todo", "Close all", "Tout fermer"),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(if (incognitoMode) 10.dp else 4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(if (incognitoMode) Color(0xFF9333EA) else BroColors.DockGlass)
                        .border(1.5.dp, if (incognitoMode) Color(0xFFE9D5FF) else BroColors.DockBorder, CircleShape)
                        .clickable(onClick = onToggleIncognito),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = if (incognitoMode) {
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Desactivar modo incógnito", "Disable incognito mode", "Désactiver navigation privée")
                        } else {
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Activar modo incógnito", "Enable incognito mode", "Activer navigation privée")
                        },
                        tint = if (incognitoMode) Color.White else Color(0xFFB7C5E3),
                        modifier = Modifier.size(21.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(BroDimens.CardRadius))
                        .background(BroColors.DockGlass)
                        .border(1.2.dp, if (incognitoMode) Color(0xAA9333EA) else BroColors.DockBorder, RoundedCornerShape(BroDimens.CardRadius))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (tabs.size == 1) {
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr("1 pestaña", "1 tab", "1 onglet")
                        } else {
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr("${tabs.size} pestañas", "${tabs.size} tabs", "${tabs.size} onglets")
                        },
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(if (incognitoMode) Color(0xFF7E22CE) else BroColors.AccentBlue)
                        .clickable { onNewTab(); onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Nueva pestaña", "New tab", "Nouvel onglet"),
                        tint = Color.White,
                    )
                }
            }
        }
        if (showCloseAllConfirm) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showCloseAllConfirm = false },
                containerColor = BroColors.DialogBg,
                titleContentColor = Color.White,
                textContentColor = Color(0xFFCBD5E1),
                shape = RoundedCornerShape(BroDimens.DialogRadius),
                title = {
                    Text(
                        com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                            "¿Cerrar las ${tabs.size} pestañas?",
                            "Close all ${tabs.size} tabs?",
                            "Fermer les ${tabs.size} onglets ?",
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Text(
                        com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                            "Se cerrarán todas las pestañas abiertas.",
                            "All open tabs will be closed.",
                            "Tous les onglets ouverts seront fermés.",
                        ),
                    )
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showCloseAllConfirm = false }) {
                        Text(com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = BroColors.TextMuted)
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showCloseAllConfirm = false
                            onCloseAll()
                            onBack()
                        },
                    ) {
                        Text(
                            com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Cerrar todo", "Close all", "Tout fermer"),
                            color = BroColors.DangerRed,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            )
        }
    }
}

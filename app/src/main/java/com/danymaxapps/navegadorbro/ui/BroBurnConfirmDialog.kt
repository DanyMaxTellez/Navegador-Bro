package com.danymaxapps.navegadorbro.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

import android.content.Context

@Composable
internal fun BroBurnConfirmDialog(
    ui: BroAppUiState,
    controller: BrowserController,
    historyRepo: HistoryRepository,
    tutorialPrefs: android.content.SharedPreferences,
    ctx: Context,
) {
    if (ui.showBurnConfirm) {
        var keepAccounts by remember { mutableStateOf(tutorialPrefs.getBoolean("burn_keep_accounts", true)) }
        AlertDialog(
            onDismissRequest = { ui.showBurnConfirm = false },
            containerColor = androidx.compose.ui.graphics.Color(0xFF141E30),
            titleContentColor = androidx.compose.ui.graphics.Color.White,
            textContentColor = androidx.compose.ui.graphics.Color(0xFFCBD5E1),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            title = { Text(BroI18n.tr("¿Quemar sesión?", "Burn session?", "Brûler la session ?")) },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (keepAccounts) {
                            BroI18n.tr(
                                "Se cerrarán todas las pestañas y se borrará el historial, caché y datos temporales, conservando tus cuentas iniciadas (Google, YouTube, etc.).",
                                "All tabs will close and history, cache, and temporary data will be cleared while keeping your signed-in accounts.",
                                "Tous les onglets seront fermés et l'historique/cache effacés en conservant vos comptes connectés.",
                            )
                        } else {
                            BroI18n.tr(
                                "Borrado total: se cerrarán todas las pestañas y se borrarán cookies, cuentas iniciadas, caché, almacenamiento web e historial.",
                                "Full wipe: all tabs will close and cookies, signed-in accounts, cache, web storage, and history will be wiped.",
                                "Effacement total : onglets, cookies, comptes connectés, cache et historique seront supprimés.",
                            )
                        },
                    )
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1729))
                            .border(1.dp, BroColors.DockBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                keepAccounts = !keepAccounts
                                tutorialPrefs.edit().putBoolean("burn_keep_accounts", keepAccounts).apply()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = BroI18n.tr("Conservar cuentas iniciadas", "Keep signed-in accounts", "Conserver les comptes"),
                            color = Color.White,
                            fontSize = androidx.compose.ui.unit.TextUnit(13.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.Switch(
                            checked = keepAccounts,
                            onCheckedChange = {
                                keepAccounts = it
                                tutorialPrefs.edit().putBoolean("burn_keep_accounts", it).apply()
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BroColors.AccentBlue,
                            ),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ui.showBurnConfirm = false
                    val allClean = com.danymaxapps.navegadorbro.browser.SessionBurner.burnAll(
                        ctx, controller, historyRepo, keepAccounts = keepAccounts,
                    )
                    Toast.makeText(
                        ctx,
                        when {
                            !allClean -> BroI18n.tr("Sesión quemada (algunos datos no pudieron limpiarse)", "Session burned (some data could not be cleared)", "Session brûlée (certaines données n'ont pas pu être effacées)")
                            keepAccounts -> BroI18n.tr("Sesión limpiada · Cuentas conservadas", "Session cleared · Accounts kept", "Session nettoyée · Comptes conservés")
                            else -> BroI18n.tr("Sesión quemada · Sin rastros", "Session burned · No traces", "Session brûlée · Aucune trace")
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                }) { Text(BroI18n.tr("Quemar", "Burn", "Brûler"), color = androidx.compose.ui.graphics.Color(0xFFF97316)) }
            },
            dismissButton = { TextButton(onClick = { ui.showBurnConfirm = false }) { Text(BroI18n.tr("Cancelar", "Cancel", "Annuler"), color = com.danymaxapps.navegadorbro.theme.BroColors.TextMuted) } },
        )
    }
}

package com.danymaxapps.navegadorbro.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import java.io.File

import com.danymaxapps.navegadorbro.ai.BroAiRepository
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.data.ShieldRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class BroAppLaunchers(
    val pickWallpaper: () -> Unit,
    val exportBackup: (String) -> Unit,
    val importBackup: () -> Unit,
    val importExternalBookmarks: () -> Unit,
    val exportBookmarksHtml: (String) -> Unit,
)

@Composable
internal fun rememberBroAppLaunchers(
    ctx: Context,
    ui: BroAppUiState,
    bookmarksRepo: BookmarksRepository,
    historyRepo: HistoryRepository,
    shieldRepo: ShieldRepository,
    broAiRepo: BroAiRepository,
    wallpaperFile: File,
    scope: CoroutineScope,
): BroAppLaunchers {
    val pickWallpaperLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    wallpaperFile.outputStream().use { output -> input.copyTo(output) }
                }
                ui.wallpaperVersion++
                Toast.makeText(ctx, BroI18n.tr("Fondo de pantalla actualizado", "Wallpaper updated", "Fond d'écran mis à jour"), Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(ctx, BroI18n.tr("No se pudo cargar la imagen", "Could not load image", "Impossible de charger l'image"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportBackupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val ok = com.danymaxapps.navegadorbro.data.BackupManager.exportToUri(ctx, uri)
            Toast.makeText(
                ctx,
                if (ok) BroI18n.tr("Copia de seguridad guardada", "Backup saved", "Sauvegarde enregistrée")
                else BroI18n.tr("Error al guardar la copia", "Failed to save backup", "Erreur lors de la sauvegarde"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importBackupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val ok = com.danymaxapps.navegadorbro.data.BackupManager.importFromUri(
                ctx, uri, bookmarksRepo, historyRepo, shieldRepo, broAiMemory = broAiRepo.memory,
            )
            if (ok && shieldRepo.needsMigrationRefresh) {
                scope.launch { shieldRepo.updateAllEnabled() }
            }
            Toast.makeText(
                ctx,
                if (ok) BroI18n.tr("Copia restaurada correctamente", "Backup restored", "Sauvegarde restaurée")
                else BroI18n.tr("Archivo de copia no válido", "Invalid backup file", "Fichier de sauvegarde invalide"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importExternalBookmarksLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val res = com.danymaxapps.navegadorbro.data.BookmarkImporter.importFromUri(ctx, uri, bookmarksRepo)
            val msg = when {
                res == null -> BroI18n.tr("No se pudo leer el archivo de marcadores", "Could not read bookmarks file")
                res.added == 0 && res.skippedDuplicates == 0 -> BroI18n.tr("No se encontraron marcadores en el archivo", "No bookmarks found in file")
                res.skippedDuplicates > 0 -> BroI18n.tr(
                    "${res.added} marcadores importados · ${res.skippedDuplicates} duplicados omitidos",
                    "${res.added} bookmarks imported · ${res.skippedDuplicates} duplicates skipped",
                )
                else -> BroI18n.tr("${res.added} marcadores importados", "${res.added} bookmarks imported")
            }
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
        }
    }
    val exportBookmarksHtmlLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/html"),
    ) { uri ->
        if (uri != null) {
            val ok = com.danymaxapps.navegadorbro.data.BookmarkImporter.exportToHtmlUri(ctx, uri, bookmarksRepo.items.value)
            Toast.makeText(ctx, if (ok) "Marcadores exportados a HTML" else "Error al exportar marcadores", Toast.LENGTH_SHORT).show()
        }
    }

    return BroAppLaunchers(
        pickWallpaper = { pickWallpaperLauncher.launch("image/*") },
        exportBackup = { name -> exportBackupLauncher.launch(name) },
        importBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        importExternalBookmarks = { importExternalBookmarksLauncher.launch(arrayOf("text/html", "application/json", "text/plain", "*/*")) },
        exportBookmarksHtml = { name -> exportBookmarksHtmlLauncher.launch(name) },
    )
}

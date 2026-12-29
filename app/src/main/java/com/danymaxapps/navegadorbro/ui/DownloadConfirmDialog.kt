package com.danymaxapps.navegadorbro.ui

import android.net.Uri
import android.webkit.URLUtil
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.danymaxapps.navegadorbro.downloads.DownloadCategory
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.downloads.availableStorageBytes
import com.danymaxapps.navegadorbro.downloads.formatBytes
import com.danymaxapps.navegadorbro.downloads.splitFileNameAndExt
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens

data class PendingDownloadRequest(
    val url: String,
    val userAgent: String = "",
    val contentDisposition: String = "",
    val mimeType: String = "application/octet-stream",
    val referer: String = "",
    val origin: String = "",
    val extraHeaders: Map<String, String> = emptyMap(),
    val isIncognito: Boolean = false,
    val fileNameOverride: String = "",
)

data class ConfirmedDownloadOptions(
    val fileName: String,
    val subFolder: String,
    val wifiOnly: Boolean,
    val notifyOnComplete: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadConfirmDialog(
    request: PendingDownloadRequest,
    downloadsRepo: DownloadRepository,
    onDismiss: () -> Unit,
    onConfirm: (ConfirmedDownloadOptions) -> Unit,
) {
    val initialFullName = remember(request) {
        request.fileNameOverride.trim().ifBlank {
            URLUtil.guessFileName(request.url, request.contentDisposition, request.mimeType)
        }
    }
    val (initBase, rawExt) = remember(initialFullName) { splitFileNameAndExt(initialFullName) }
    val initExt = remember(rawExt, request.url) {
        if (rawExt.equals("m3u8", ignoreCase = true) || request.url.contains(".m3u8", ignoreCase = true)) "mp4" else rawExt
    }
    var baseName by remember(request) { mutableStateOf(initBase) }
    var extension by remember(request) { mutableStateOf(initExt) }
    var userEditedName by remember(request) { mutableStateOf(false) }

    var selectedCategory by remember(request) {
        mutableStateOf(DownloadCategory.detect(initialFullName, request.mimeType))
    }
    var userPickedCategory by remember(request) { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }

    var wifiOnly by remember { mutableStateOf(false) }
    var notifyOnComplete by remember { mutableStateOf(true) }

    var probedSize by remember(request.url) { mutableLongStateOf(-1L) }
    var probing by remember(request.url) { mutableStateOf(true) }
    val freeBytes = remember { availableStorageBytes() }

    val host = remember(request.url) {
        try {
            Uri.parse(request.url).host.orEmpty().removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    LaunchedEffect(request.url) {
        probing = true
        val meta = downloadsRepo.probeFileMeta(
            url = request.url,
            userAgent = request.userAgent,
            referer = request.referer,
            isIncognito = request.isIncognito,
        )
        probedSize = meta.sizeBytes
        if (!userEditedName && meta.suggestedName.isNotBlank() && request.fileNameOverride.isBlank()) {
            val (b, e) = splitFileNameAndExt(meta.suggestedName)
            if (b.isNotBlank()) {
                baseName = b
                extension = e
                if (!userPickedCategory) {
                    selectedCategory = DownloadCategory.detect(meta.suggestedName, meta.mimeType.ifBlank { request.mimeType })
                }
            }
        }
        probing = false
    }

    val dialogShape = RoundedCornerShape(BroDimens.DialogRadius)
    val fieldShape = RoundedCornerShape(14.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .widthIn(max = 440.dp)
                .clip(dialogShape)
                .background(BroColors.DialogBg)
                .border(1.dp, BroColors.DockBorder, dialogShape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BroColors.AccentBlue.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = BroColors.AccentCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = BroI18n.tr("¿Descargar archivo?", "Download file?", "Télécharger le fichier ?"),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (host.isNotBlank()) {
                        Text(
                            text = "${BroI18n.tr("Origen", "Source", "Source")}: $host",
                            color = BroColors.TextMuted,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // File name + extension
            Text(
                text = BroI18n.tr("Nombre del archivo", "File name", "Nom du fichier"),
                color = BroColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(fieldShape)
                    .background(BroColors.SurfaceDark)
                    .border(1.dp, BroColors.DockBorder, fieldShape),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = BroColors.TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = baseName,
                        onValueChange = {
                            baseName = it.replace("/", "").replace("\\", "")
                            userEditedName = true
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(BroColors.AccentCyan),
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(BroColors.DockBorder),
                )
                Row(
                    modifier = Modifier
                        .widthIn(min = 66.dp, max = 96.dp)
                        .padding(horizontal = 10.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(".", color = BroColors.AccentCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    BasicTextField(
                        value = extension,
                        onValueChange = { raw ->
                            val clean = raw.replace(".", "").replace("/", "").replace(" ", "").take(8)
                            extension = clean
                            userEditedName = true
                            if (!userPickedCategory && clean.isNotBlank()) {
                                selectedCategory = DownloadCategory.detect("f.$clean", request.mimeType)
                            }
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(BroColors.AccentCyan),
                        textStyle = TextStyle(color = Color(0xFFB7C5E3), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.widthIn(min = 34.dp, max = 70.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Save location (category subfolder)
            Text(
                text = BroI18n.tr("Guardar en", "Save to", "Enregistrer dans"),
                color = BroColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(fieldShape)
                    .background(BroColors.SurfaceDark)
                    .border(
                        1.dp,
                        if (showCategoryPicker) BroColors.AccentCyan else BroColors.DockBorder,
                        fieldShape,
                    )
                    .clickable { showCategoryPicker = !showCategoryPicker }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = Color(0xFFB7C5E3),
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = selectedCategory.displayPath(),
                    color = Color.White,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Rounded.CreateNewFolder,
                    contentDescription = BroI18n.tr("Cambiar carpeta", "Change folder", "Changer de dossier"),
                    tint = BroColors.AccentCyan,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(visible = showCategoryPicker) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DownloadCategory.entries.forEach { cat ->
                        val selected = cat == selectedCategory
                        val chipShape = RoundedCornerShape(10.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (selected) BroColors.AccentBlue else BroColors.SurfaceDark)
                                .border(
                                    1.dp,
                                    if (selected) BroColors.AccentCyan else BroColors.DockBorder,
                                    chipShape,
                                )
                                .clickable {
                                    selectedCategory = cat
                                    userPickedCategory = true
                                    showCategoryPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = cat.displayLabel(),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // File size & free storage row
            val sizeLabel = when {
                probing -> BroI18n.tr("Calculando...", "Checking...", "Calcul...")
                probedSize > 0L -> "~${formatBytes(probedSize)}"
                else -> BroI18n.tr("Desconocido", "Unknown", "Inconnu")
            }
            val freeLabel = if (freeBytes > 0L) formatBytes(freeBytes) else "?"
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    tint = BroColors.TextMuted,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = BroI18n.tr(
                        "Tamaño: $sizeLabel  |  Espacio libre: $freeLabel",
                        "Size: $sizeLabel  |  Free space: $freeLabel",
                        "Taille : $sizeLabel  |  Libre : $freeLabel",
                    ),
                    color = BroColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Options checkboxes
            DownloadOptionCheckRow(
                label = BroI18n.tr("Descargar solo con Wi-Fi", "Download on Wi-Fi only", "Télécharger uniquement en Wi-Fi"),
                checked = wifiOnly,
                onCheckedChange = { wifiOnly = it },
            )
            DownloadOptionCheckRow(
                label = BroI18n.tr("Notificar al finalizar", "Notify when complete", "Notifier à la fin"),
                checked = notifyOnComplete,
                onCheckedChange = { notifyOnComplete = it },
            )

            Spacer(Modifier.height(14.dp))

            // Action buttons
            val cleanBase = baseName.trim()
            val canDownload = cleanBase.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        BroI18n.tr("CANCELAR", "CANCEL", "ANNULER"),
                        color = BroColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = canDownload,
                    onClick = {
                        val finalName = if (extension.isNotBlank()) "$cleanBase.$extension" else cleanBase
                        onConfirm(
                            ConfirmedDownloadOptions(
                                fileName = finalName,
                                subFolder = selectedCategory.folderName,
                                wifiOnly = wifiOnly,
                                notifyOnComplete = notifyOnComplete,
                            ),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BroColors.AccentBlue,
                        disabledContainerColor = BroColors.SurfaceDark,
                    ),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        BroI18n.tr("DESCARGAR", "DOWNLOAD", "TÉLÉCHARGER"),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadOptionCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = BroColors.AccentBlue,
                uncheckedColor = BroColors.TextMuted,
                checkmarkColor = Color.White,
            ),
        )
        Text(
            text = label,
            color = Color(0xFFE2E8F0),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

package com.danymaxapps.navegadorbro.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.danymaxapps.navegadorbro.i18n.BroI18n

@Composable
internal fun rememberWebFileChooserHandler(
    ctx: Context,
): (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Boolean {
    var pendingFileCallback by remember { mutableStateOf<android.webkit.ValueCallback<Array<android.net.Uri>>?>(null) }
    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<java.io.File?>(null) }
    val webFileChooserLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        val camUri = pendingCameraUri
        val camFile = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (cb == null) return@rememberLauncherForActivityResult

        val uris: Array<android.net.Uri>? = if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val clip = data?.clipData
            val singleUri = data?.data
            when {
                clip != null -> Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                singleUri != null -> arrayOf(singleUri)
                camUri != null && camFile != null && camFile.length() > 0L -> arrayOf(camUri)
                else -> null
            }
        } else {
            null
        }
        if (uris == null || (camUri != null && uris.none { it == camUri })) {
            camFile?.delete()
        }
        cb.onReceiveValue(uris)
    }

    return { callback, params ->
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = callback
                                pendingCameraFile?.delete()
                                pendingCameraFile = null
                                pendingCameraUri = null

                                val acceptTypes = params?.acceptTypes?.filter { it.isNotBlank() }.orEmpty()
                                val allowMultiple = params?.mode == android.webkit.WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
                                val acceptsImages = acceptTypes.isEmpty() || acceptTypes.any {
                                    it.equals("*/*", ignoreCase = true) ||
                                        it.startsWith("image/", ignoreCase = true) ||
                                        it.equals(".jpg", ignoreCase = true) ||
                                        it.equals(".jpeg", ignoreCase = true) ||
                                        it.equals(".png", ignoreCase = true) ||
                                        it.equals(".webp", ignoreCase = true)
                                }
                                val mimeTypes = acceptTypes.filter { it.contains('/') }.distinct()
                                val contentType = when {
                                    mimeTypes.size == 1 && acceptTypes.size == 1 -> mimeTypes[0]
                                    mimeTypes.isNotEmpty() && mimeTypes.all { it.startsWith("image/", ignoreCase = true) } -> "image/*"
                                    else -> "*/*"
                                }
                                val contentIntent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
                                    addCategory(android.content.Intent.CATEGORY_OPENABLE)
                                    type = contentType
                                    if (mimeTypes.size > 1 && contentType == "*/*") {
                                        putExtra(android.content.Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
                                    }
                                    if (allowMultiple) {
                                        putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
                                    }
                                }

                                val initialIntents = mutableListOf<android.content.Intent>()
                                if (acceptsImages) {
                                    runCatching {
                                        val dir = java.io.File(ctx.cacheDir, "camera_uploads").apply { mkdirs() }
                                        val cutoff = System.currentTimeMillis() - 3_600_000L
                                        dir.listFiles()?.forEach { f -> if (f.lastModified() < cutoff) f.delete() }
                                        val photoFile = java.io.File.createTempFile("lens_cam_", ".jpg", dir)
                                        val photoUri = androidx.core.content.FileProvider.getUriForFile(
                                            ctx,
                                            "${ctx.packageName}.fileprovider",
                                            photoFile,
                                        )
                                        pendingCameraFile = photoFile
                                        pendingCameraUri = photoUri
                                        initialIntents += android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                            putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri)
                                            addFlags(
                                                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                            )
                                        }
                                    }
                                }

                                val chooser = android.content.Intent.createChooser(
                                    contentIntent,
                                    params?.title?.takeIf { it.isNotBlank() }
                                        ?: com.danymaxapps.navegadorbro.i18n.BroI18n.tr("Elegir archivo", "Choose file", "Choisir un fichier"),
                                ).apply {
                                    if (initialIntents.isNotEmpty()) {
                                        putExtra(android.content.Intent.EXTRA_INITIAL_INTENTS, initialIntents.toTypedArray())
                                    }
                                }
                                try {
                                    webFileChooserLauncher.launch(chooser)
                                    true
                                } catch (_: Exception) {
                                    pendingFileCallback = null
                                    pendingCameraUri = null
                                    pendingCameraFile?.delete()
                                    pendingCameraFile = null
                                    false
                                }
                                }
}

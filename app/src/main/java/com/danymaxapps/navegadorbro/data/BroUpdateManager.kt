package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.danymaxapps.navegadorbro.i18n.BroI18n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class BroReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val releasePageUrl: String,
)

sealed class UpdateCheckResult {
    data class Available(val release: BroReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data object Skipped : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Secure in-app updater backed by GitHub Releases (DanyMaxTellez/Navegador-Bro).
 *
 * Security guarantees:
 * 1. Queries only the fixed HTTPS GitHub Releases API for this repo.
 * 2. Accepts APK downloads only from trusted HTTPS GitHub hosts (github.com / *.githubusercontent.com).
 * 3. Before launching the system installer, verifies the downloaded APK's packageName,
 *    higher versionCode, and matching signing certificate SHA-256 against the installed app.
 */
object BroUpdateManager {
    private const val REPO_LATEST_API = "https://api.github.com/repos/DanyMaxTellez/Navegador-Bro/releases/latest"
    private const val PREFS_NAME = "bro_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_IGNORED_TAG = "ignored_tag"
    private const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun currentVersionName(context: Context): String {
        return try {
            val pi = getInstalledPackageInfo(context)
            pi?.versionName?.trim().orEmpty().ifEmpty { "0.0.0" }
        } catch (_: Exception) {
            "0.0.0"
        }
    }

    fun currentVersionCode(context: Context): Long {
        return try {
            val pi = getInstalledPackageInfo(context) ?: return 0L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode
            else @Suppress("DEPRECATION") pi.versionCode.toLong()
        } catch (_: Exception) {
            0L
        }
    }

    fun ignoreVersion(context: Context, tagName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IGNORED_TAG, tagName)
            .apply()
    }

    suspend fun checkForUpdate(context: Context, force: Boolean = false): UpdateCheckResult = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force) {
            val lastCheck = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
            if (now - lastCheck < CHECK_INTERVAL_MS) {
                return@withContext UpdateCheckResult.Skipped
            }
        }

        val currentVer = currentVersionName(context)
        try {
            val req = Request.Builder()
                .url(REPO_LATEST_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "NavegadorBro/$currentVer")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        BroI18n.tr(
                            "No se pudo comprobar actualizaciones (HTTP ${resp.code})",
                            "Could not check for updates (HTTP ${resp.code})",
                            "Impossible de vérifier les mises à jour (HTTP ${resp.code})",
                        ),
                    )
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext UpdateCheckResult.Error(
                        BroI18n.tr("Respuesta vacía de GitHub", "Empty response from GitHub", "Réponse vide de GitHub"),
                    )
                }
                prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()

                val json = JSONObject(body)
                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVer)
                }
                val tagName = json.optString("tag_name").trim()
                val remoteVer = tagName.removePrefix("v").removePrefix("V").trim()
                if (remoteVer.isEmpty() || compareSemVer(remoteVer, currentVer) <= 0) {
                    return@withContext UpdateCheckResult.UpToDate(currentVer)
                }

                if (!force) {
                    val ignored = prefs.getString(KEY_IGNORED_TAG, null)
                    if (ignored != null && ignored.equals(tagName, ignoreCase = true)) {
                        return@withContext UpdateCheckResult.Skipped
                    }
                }

                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkName = "NavegadorBro-$tagName.apk"
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) && isTrustedDownloadUrl(url)) {
                            apkUrl = url
                            apkName = name
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (apkUrl.isBlank()) {
                    return@withContext UpdateCheckResult.UpToDate(currentVer)
                }

                val release = BroReleaseInfo(
                    tagName = tagName,
                    versionName = remoteVer,
                    title = json.optString("name").trim().ifEmpty { "Navegador Bro $tagName" },
                    notes = json.optString("body").trim(),
                    apkUrl = apkUrl,
                    apkName = apkName,
                    apkSizeBytes = apkSize,
                    releasePageUrl = json.optString("html_url").trim(),
                )
                UpdateCheckResult.Available(release)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                BroI18n.tr(
                    "Sin conexión para comprobar actualizaciones",
                    "No connection to check for updates",
                    "Pas de connexion pour vérifier les mises à jour",
                ),
            )
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        release: BroReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isTrustedDownloadUrl(release.apkUrl)) {
            return@withContext Result.failure(
                SecurityException(
                    BroI18n.tr("URL de descarga no confiable", "Untrusted download URL", "URL de téléchargement non fiable"),
                ),
            )
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = release.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "update.apk" }
        val tmpFile = File(updatesDir, "$safeName.tmp")
        val finalFile = File(updatesDir, safeName)

        try {
            // Clean previous APKs to keep cache lightweight
            updatesDir.listFiles()?.forEach { f ->
                if (f != finalFile) runCatching { f.delete() }
            }

            // If already downloaded and passes full verification, reuse immediately
            if (finalFile.exists() && finalFile.length() > 100_000L && verifyDownloadedApk(context, finalFile).isSuccess) {
                onProgress(1f)
                return@withContext Result.success(finalFile)
            }

            val req = Request.Builder()
                .url(release.apkUrl)
                .header("User-Agent", "NavegadorBro/${currentVersionName(context)}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            BroI18n.tr(
                                "Error al descargar (HTTP ${resp.code})",
                                "Download failed (HTTP ${resp.code})",
                                "Échec du téléchargement (HTTP ${resp.code})",
                            ),
                        ),
                    )
                }
                val finalUrl = resp.request.url.toString()
                if (!isTrustedDownloadUrl(finalUrl)) {
                    return@withContext Result.failure(
                        SecurityException(
                            BroI18n.tr("Redirección bloqueada por seguridad", "Redirect blocked for security", "Redirection bloquée"),
                        ),
                    )
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                var copied = 0L
                val buf = ByteArray(64 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { out ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            copied += read
                            if (total > 0L) {
                                onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 0.99f))
                            }
                        }
                    }
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }

            val verifyResult = verifyDownloadedApk(context, finalFile)
            if (verifyResult.isFailure) {
                runCatching { finalFile.delete() }
                val err = verifyResult.exceptionOrNull() ?: IllegalStateException("APK verification failed")
                return@withContext Result.failure(err)
            }

            onProgress(1f)
            Result.success(finalFile)
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            Result.failure(e)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun verifyDownloadedApk(context: Context, apkFile: File): Result<Unit> {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        val archiveInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: return Result.failure(
            SecurityException(
                BroI18n.tr("El archivo APK está dañado o es inválido", "Downloaded APK is corrupted or invalid", "Fichier APK invalide"),
            ),
        )

        if (archiveInfo.packageName != context.packageName) {
            return Result.failure(
                SecurityException(
                    BroI18n.tr(
                        "El APK no corresponde a Navegador Bro",
                        "APK package does not match Bro Browser",
                        "Le paquet APK ne correspond pas à Navigateur Bro",
                    ),
                ),
            )
        }

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        val installedCode = currentVersionCode(context)
        if (installedCode > 0L && archiveVersionCode <= installedCode) {
            return Result.failure(
                SecurityException(
                    BroI18n.tr(
                        "El APK descargado no es más reciente que la versión instalada",
                        "Downloaded APK is not newer than the installed version",
                        "L'APK téléchargé n'est pas plus récent",
                    ),
                ),
            )
        }

        val installedCerts = extractCertSha256Set(getInstalledPackageInfo(context, withSignatures = true))
        val archiveCerts = extractCertSha256Set(archiveInfo)
        if (installedCerts.isNotEmpty() && (archiveCerts.isEmpty() || installedCerts.intersect(archiveCerts).isEmpty())) {
            return Result.failure(
                SecurityException(
                    BroI18n.tr(
                        "Firma digital no coincide · Instalación bloqueada por seguridad",
                        "Digital signature mismatch · Blocked for security",
                        "Signature numérique différente · Bloqué par sécurité",
                    ),
                ),
            )
        }

        return Result.success(Unit)
    }

    private fun getInstalledPackageInfo(context: Context, withSignatures: Boolean = false): PackageInfo? {
        val pm = context.packageManager
        val flags = if (!withSignatures) {
            0
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, flags)
        }
    }

    private fun extractCertSha256Set(info: PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo == null) emptyArray()
            else if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: emptyArray()
        }
        val md = MessageDigest.getInstance("SHA-256")
        return sigs.mapNotNull { sig ->
            runCatching {
                md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    private fun isTrustedDownloadUrl(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (!parsed.scheme.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase().orEmpty()
        return host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    internal fun compareSemVer(a: String, b: String): Int {
        val partsA = a.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
        val partsB = b.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}

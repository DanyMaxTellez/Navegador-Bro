package com.danymaxapps.navegadorbro.browser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.WebAppActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pins any website to the Android home screen as a standalone fullscreen Web App
 * using Android's standard ShortcutManagerCompat (zero extra permissions).
 */
object WebAppShortcutHelper {
    suspend fun pinWebsite(context: Context, url: String, title: String, faviconUrl: String) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                        "Tu launcher no permite fijar accesos directos",
                        "Your launcher does not support pinning shortcuts",
                        "Votre lanceur ne permet pas d'épingler des raccourcis",
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return
        }
        val cleanUrl = TrackingCleaner.cleanUrl(url.trim())
        val scheme = try { Uri.parse(cleanUrl).scheme?.lowercase().orEmpty() } catch (_: Exception) { "" }
        if (scheme != "http" && scheme != "https") {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                        "Solo se pueden fijar páginas web HTTP/HTTPS",
                        "Only HTTP/HTTPS web pages can be pinned",
                        "Seules les pages HTTP/HTTPS peuvent être épinglées",
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return
        }
        val host = try { Uri.parse(cleanUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { "" }
        val label = title.trim().ifBlank { host.ifBlank { "Web" } }.take(28)
        val bitmap = withContext(Dispatchers.IO) { fetchBitmap(faviconUrl) }
        val icon = if (bitmap != null) {
            IconCompat.createWithBitmap(bitmap)
        } else {
            IconCompat.createWithResource(context, R.mipmap.ic_launcher)
        }
        val launchIntent = Intent(context, WebAppActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(cleanUrl)
            putExtra(WebAppActivity.EXTRA_TITLE, label)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, "bro_webapp_${cleanUrl.hashCode()}")
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(icon)
            .setIntent(launchIntent)
            .build()
        withContext(Dispatchers.Main) {
            val ok = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            val msg = if (ok) {
                com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                    "Añadiendo \"$label\" al escritorio...",
                    "Adding \"$label\" to home screen...",
                    "Ajout de « $label » à l'écran d'accueil...",
                )
            } else {
                com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                    "No se pudo fijar \"$label\"",
                    "Could not pin \"$label\"",
                    "Impossible d'épingler « $label »",
                )
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchBitmap(iconUrl: String): Bitmap? {
        if (iconUrl.isBlank()) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(iconUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "NavegadorBro/2.1")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }
}

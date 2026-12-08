package com.DanyMax.navegador.bro.browser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.DanyMax.navegador.bro.R
import com.DanyMax.navegador.bro.WebAppActivity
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
                Toast.makeText(context, "Tu launcher no permite fijar accesos directos", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val cleanUrl = TrackingCleaner.cleanUrl(url)
        val host = try { Uri.parse(cleanUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { "Web" }
        val label = title.trim().ifBlank { host }.take(28)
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
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            Toast.makeText(context, "Añadiendo \"$label\" al escritorio...", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchBitmap(iconUrl: String): Bitmap? {
        if (iconUrl.isBlank()) return null
        return try {
            val conn = (URL(iconUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "NavegadorBro/2.0")
            }
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }
    }
}

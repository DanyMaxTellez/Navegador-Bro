package com.danymaxapps.navegadorbro.browser

import android.net.Uri

/**
 * Strips known ad/analytics tracking query parameters (utm_*, fbclid, gclid, si, etc.)
 * from URLs before opening, sharing, or copying — preserving all functional parameters.
 */
object TrackingCleaner {
    @Volatile
    var enabled: Boolean = true

    private val TRACKING_KEYS = hashSetOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid",
        "igshid", "igsh", "mc_cid", "mc_eid", "mkt_tok",
        "ref_src", "ref_url", "spm", "scm",
        "_hsenc", "_hsmi", "hsctatracking", "oly_enc_id", "oly_anon_id",
        "vero_id", "vero_conv", "wickedid", "rb_clickid", "s_cid",
        "icid", "ncid", "sr_share", "share_id",
    )
    private val GOOGLE_ONLY_KEYS = hashSetOf("ved", "ei", "gs_lcrp", "oq")
    private val MEDIA_SHARE_KEYS = hashSetOf("si", "feature")

    fun cleanUrl(raw: String): String {
        if (!enabled) return raw
        if (!raw.startsWith("http://") && !raw.startsWith("https://")) return raw
        if (!raw.contains('?')) return raw
        return try {
            val uri = Uri.parse(raw)
            val host = uri.host?.lowercase().orEmpty()
            val isGoogle = host == "google.com" || host.endsWith(".google.com") || host.contains(".google.")
            val isMediaShare = host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com") ||
                host == "spotify.com" || host.endsWith(".spotify.com")
            val names = uri.queryParameterNames
            if (names.isEmpty()) return raw
            var changed = false
            val builder = uri.buildUpon().clearQuery()
            for (name in names) {
                val lower = name.lowercase()
                val isTracker = lower.startsWith("utm_") ||
                    lower.startsWith("hsa_") ||
                    lower in TRACKING_KEYS ||
                    (isGoogle && lower in GOOGLE_ONLY_KEYS) ||
                    (isMediaShare && lower in MEDIA_SHARE_KEYS)
                if (isTracker) {
                    changed = true
                } else {
                    uri.getQueryParameters(name).forEach { v ->
                        builder.appendQueryParameter(name, v)
                    }
                }
            }
            if (changed) builder.build().toString() else raw
        } catch (_: Exception) {
            raw
        }
    }
}

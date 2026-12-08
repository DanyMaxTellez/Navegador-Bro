package com.DanyMax.navegador.bro.browser

import android.net.Uri

/**
 * Strips known ad/analytics tracking query parameters (utm_*, fbclid, gclid, si, etc.)
 * from URLs before opening, sharing, or copying — preserving all functional parameters.
 */
object TrackingCleaner {
    private val TRACKING_KEYS = hashSetOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid",
        "igshid", "igsh", "si", "mc_cid", "mc_eid", "mkt_tok",
        "ref_src", "ref_url", "spm", "scm", "ved", "ei", "gs_lcrp", "oq",
        "_hsenc", "_hsmi", "hsctatracking", "oly_enc_id", "oly_anon_id",
        "vero_id", "vero_conv", "wickedid", "rb_clickid", "s_cid",
        "icid", "ncid", "sr_share", "share_id", "feature",
    )

    fun cleanUrl(raw: String): String {
        if (!raw.startsWith("http://") && !raw.startsWith("https://")) return raw
        if (!raw.contains('?')) return raw
        return try {
            val uri = Uri.parse(raw)
            val names = uri.queryParameterNames
            if (names.isEmpty()) return raw
            var changed = false
            val builder = uri.buildUpon().clearQuery()
            for (name in names) {
                val lower = name.lowercase()
                val isTracker = lower.startsWith("utm_") || lower.startsWith("hsa_") || lower in TRACKING_KEYS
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

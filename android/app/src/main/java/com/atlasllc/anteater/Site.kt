package com.atlasllc.anteater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * The Anteater website. Premium tools live there; the app shows them and opens the page.
 * Change SITE_URL when the anteater domain is bought, then rebuild.
 */
object Site {
    const val SITE_URL = "https://anteater.unbiasedplanet.co.ke"

    /** The torrent eater is off while the site sits on shared hosting that bans torrent tools. */
    const val TORRENT_ON = false

    /** Opens a page of the website in the phone's browser, telling it which phone this is. */
    fun open(ctx: Context, page: String, plan: Plan? = null) {
        val u = Uri.parse(SITE_URL.trimEnd('/') + "/" + page.trimStart('/')).buildUpon()
            .appendQueryParameter("from", "app")
            .appendQueryParameter("v", BuildConfig.VERSION_NAME)
        plan?.let { u.appendQueryParameter("device", it.deviceId) }
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, u.build()))
        } catch (_: Exception) {
            Toast.makeText(ctx, "No browser found on this phone.", Toast.LENGTH_LONG).show()
        }
    }
}

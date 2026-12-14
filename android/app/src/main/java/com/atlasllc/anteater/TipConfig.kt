package com.atlasllc.anteater

/**
 * Where tips ("buy Heywood a soda") go. Change these and rebuild.
 * Leave a value empty ("") to hide that way of tipping.
 * Heywood chose M-Pesa Send Money on Dec 14, 2026.
 */
object TipConfig {
    const val MPESA_NUMBER = "0727998362"   // M-Pesa Send Money number or till number
    const val MPESA_IS_TILL = false          // true if MPESA_NUMBER is a Buy Goods till
    const val PAYPAL_EMAIL = ""              // optional PayPal email; empty hides it

    /** Show the pop-up after this many finished downloads... */
    const val SHOW_AFTER_DOWNLOADS = 3
    /** ...and then at most once every this many days. */
    const val DAYS_BETWEEN = 3
}

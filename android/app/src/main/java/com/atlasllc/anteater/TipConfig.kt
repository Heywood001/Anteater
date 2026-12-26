package com.atlasllc.anteater

/**
 * Where tips ("buy Heywood a soda") go, if announcements.json on GitHub doesn't say.
 * The usual place to set it is the "tip" part of announcements.json, which phones read without
 * an app update. Leave a value empty ("") to hide that way of tipping; with nothing set anywhere,
 * the soda banner stays hidden. Dec 26: left empty until Heywood picks his M-Pesa number or a till.
 */
object TipConfig {
    const val MPESA_NUMBER = ""             // M-Pesa Send Money number or till number
    const val MPESA_IS_TILL = false          // true if MPESA_NUMBER is a Buy Goods till
    const val PAYPAL_EMAIL = ""              // optional PayPal email; empty hides it

    /** Show the pop-up after this many finished downloads... */
    const val SHOW_AFTER_DOWNLOADS = 3
    /** ...and then at most once every this many days. */
    const val DAYS_BETWEEN = 3
}

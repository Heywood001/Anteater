package com.atlasllc.anteater

/** Prices and limits for Anteater's paid plan. Change these, then rebuild. */
object PlanConfig {
    /** Downloads anyone gets before the day pass is needed. */
    const val FREE_DOWNLOADS = 5

    /** Price of one day of unlimited downloads, in Kenya shillings. */
    const val DAY_PASS_KES = 20

    /** How long one day pass lasts. */
    const val PASS_HOURS = 24

    /**
     * Address of the Anteater payments server, for example "https://anteater-pay.vercel.app".
     * Left empty until M-Pesa payments are set up. While it is empty, the app shows
     * "payments open soon" instead of asking for money.
     */
    const val BACKEND_URL = "https://anteater-pay.vercel.app"
}

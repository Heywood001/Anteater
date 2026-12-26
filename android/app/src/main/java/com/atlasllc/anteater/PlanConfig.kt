package com.atlasllc.anteater

/** Prices and limits for Anteater's paid plan. Change these, then rebuild. */
object PlanConfig {
    /**
     * Master switch for paid passes. Off (Dec 26, Heywood: "For now, let's make Anteater free"):
     * no download limit, no pass prompts, no calls to the payments server. The payments code
     * stays in place, so turning this back on is a one-line change and a rebuild.
     */
    const val PAYMENTS_ON = false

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

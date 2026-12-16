package com.atlasllc.anteater

/**
 * Christmas 2026 banner window. The banner hides itself at midnight Nairobi
 * time (EAT) as Jan 3, 2027 begins, so no new release is needed to take it down.
 * Delete this file, the banner views and xmas_banner.xml after Jan 3.
 */
object Christmas {
    const val START_MS = 1796072400000L // 2026-12-01 00:00 EAT
    const val END_MS = 1798923600000L   // 2027-01-03 00:00 EAT

    fun bannerOn(now: Long = System.currentTimeMillis()): Boolean = now in START_MS until END_MS
}

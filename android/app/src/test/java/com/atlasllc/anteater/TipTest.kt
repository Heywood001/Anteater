package com.atlasllc.anteater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TipTest {
    @Test fun emptyTipHidesTheBanner() {
        val t = Announcements.parseTip("""{"announcements":[],"tip":{"mpesa":"","till":false,"paypal":""}}""")!!
        assertFalse(t.any)
    }

    @Test fun phoneAndTill() {
        assertEquals("0712345678", Announcements.parseTip("""{"tip":{"mpesa":"0712 345 678"}}""")!!.mpesa)
        val till = Announcements.parseTip("""{"tip":{"mpesa":"123456","till":true}}""")!!
        assertTrue(till.isTill); assertEquals("123456", till.mpesa)
    }

    @Test fun junkIsIgnored() {
        assertEquals("", Announcements.parseTip("""{"tip":{"mpesa":"call 0712"}}""")!!.mpesa)
        assertEquals("", Announcements.parseTip("""{"tip":{"mpesa":"123456"}}""")!!.mpesa) // a till number needs till: true
        assertEquals("", Announcements.parseTip("""{"tip":{"paypal":"not an email"}}""")!!.paypal)
        assertNull(Announcements.parseTip("""{"announcements":[]}"""))
        assertNull(Announcements.parseTip("not json"))
    }

    @Test fun paymentsAreOff() {
        assertFalse(PlanConfig.PAYMENTS_ON)
        assertEquals("0727998362", TipConfig.MPESA_NUMBER)
        assertFalse(TipConfig.MPESA_IS_TILL)
    }
}

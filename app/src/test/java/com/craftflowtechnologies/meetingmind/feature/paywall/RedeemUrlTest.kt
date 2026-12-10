package com.craftflowtechnologies.meetingmind.feature.paywall

import org.junit.Assert.assertEquals
import org.junit.Test

/** The redeem sheet's code box opens Google Play's redeem page with the code filled in. */
class RedeemUrlTest {
    @Test fun `no code opens the plain redeem page`() {
        assertEquals("https://play.google.com/redeem", PaywallViewModel.redeemUrl(""))
        assertEquals("https://play.google.com/redeem", PaywallViewModel.redeemUrl("  - "))
    }

    @Test fun `a code is cleaned and filled in`() {
        assertEquals("https://play.google.com/redeem?code=AB12CD34EF", PaywallViewModel.redeemUrl(" ab12-cd34 ef\n"))
    }

    @Test fun `nothing but letters and digits reaches the link`() {
        assertEquals("ABCX1", PaywallViewModel.cleanCode("abc&x=1"))
        assertEquals("XY", PaywallViewModel.cleanCode("x?y#/ "))
        assertEquals("CD", PaywallViewModel.cleanCode("cödé")) // letters outside A-Z and 0-9 are dropped
        assertEquals(PaywallViewModel.MAX_CODE_LENGTH, PaywallViewModel.cleanCode("A".repeat(200)).length)
    }
}

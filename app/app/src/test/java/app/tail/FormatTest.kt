package app.tail

import app.tail.ui.extractAddress
import app.tail.ui.pct
import app.tail.ui.shortAddress
import app.tail.ui.usd
import app.tail.ui.usdCompact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {
    private val mint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"

    @Test fun usdKeepsSignificantDigitsOfTinyPrices() {
        assertEquals("$0.0231", usd(0.0231))
        assertEquals("$0.0000019", usd(0.0000019))
        assertEquals("$4,572.12", usd(4572.119))
        assertEquals("n/a", usd(null))
    }

    @Test fun usdCompactPicksUnit() {
        assertEquals("$412", usdCompact(412.0))
        assertEquals("$12.0K", usdCompact(12_000.0))
        assertEquals("$1.02M", usdCompact(1_020_000.0))
        assertEquals("$2.50B", usdCompact(2.5e9))
    }

    @Test fun pctIsSignedAndLocaleIndependent() {
        assertEquals("+12.4%", pct(12.43))
        assertEquals("-61.0%", pct(-61.0))
        assertEquals("78.4%", pct(78.4, signed = false))
    }

    @Test fun shortAddressKeepsBothEnds() {
        assertEquals("DezX…B263", shortAddress(mint))
        assertEquals("abc", shortAddress("abc"))
    }

    @Test fun extractAddressFindsMintInQrPayloads() {
        assertEquals(mint, extractAddress(mint))
        assertEquals(mint, extractAddress("  $mint\n"))
        assertEquals(mint, extractAddress("https://solscan.io/token/$mint"))
        assertEquals(mint, extractAddress("solana:$mint"))
        assertNull(extractAddress("hello world"))
    }
}

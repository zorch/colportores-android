package software.facts.app.feature.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseAmountTest {
    @Test
    fun blankCountsAsZero() = assertEquals(0.0, parseAmount("  ")!!, 0.0)

    @Test
    fun acceptsCommaAsDecimalSeparator() = assertEquals(100.5, parseAmount("100,5")!!, 0.0)

    @Test
    fun rejectsWhatTheServerWouldReject() {
        assertNull(parseAmount("1.2.3"))
        assertNull(parseAmount("."))
    }
}

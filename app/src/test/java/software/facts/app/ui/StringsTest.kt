package software.facts.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * English and Spanish are written by hand, so nothing stops a new string from landing in one file
 * only, or from losing an argument in translation — which crashes at format time, not at build time.
 */
class StringsTest {
    private fun read(dir: String): Map<String, String> {
        val text = File("src/main/res/$dir/strings.xml").readText()
        return Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(text)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    private val english = read("values")
    private val spanish = read("values-es")
    private val arguments = Regex("""%(\d+)[$]s""")

    @Test
    fun everyStringIsTranslated() {
        // `app_name` is the brand: marked translatable="false", so it lives in English only.
        assertEquals(emptySet<String>(), english.keys - spanish.keys - "app_name")
        assertEquals("strings in Spanish that no longer exist in English", emptySet<String>(), spanish.keys - english.keys)
        assertTrue(english.size > 400)
    }

    @Test
    fun translationsKeepTheirArguments() {
        spanish.forEach { (name, translation) ->
            val expected = arguments.findAll(english.getValue(name)).map { it.value }.toSet()
            assertEquals("arguments of $name", expected, arguments.findAll(translation).map { it.value }.toSet())
        }
    }

    @Test
    fun percentIsEscapedOnlyWhereItIsFormatted() {
        // stringResource() runs String.format only when it is given arguments: elsewhere "%%" would be shown as is.
        (english + spanish).forEach { (name, text) ->
            if (!arguments.containsMatchIn(text)) {
                assertTrue("$name has no arguments, so % must not be escaped", "%%" !in text)
            }
        }
    }
}

package io.github.sudopydev.imageeditor.settings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** No text is missing, and each language has the same places for numbers. */
class TextsTest {
    private fun texts(folder: String): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = document.getElementsByTagName("string")
        return (0 until nodes.length).associate { nodes.item(it).attributes.getNamedItem("name").nodeValue to nodes.item(it).textContent }
    }

    @Test
    fun `every language has every text`() {
        val english = texts("values")
        for (language in LANGUAGES - "en") {
            val other = texts("values-$language")
            assertEquals(english.keys, other.keys)
            for ((name, text) in other) {
                assertTrue(name, text.isNotBlank())
                assertEquals(name, places(english.getValue(name)), places(text))
            }
        }
    }

    private fun places(text: String) = Regex("%\\d\\$[sd]").findAll(text).map { it.value }.toSortedSet()
}

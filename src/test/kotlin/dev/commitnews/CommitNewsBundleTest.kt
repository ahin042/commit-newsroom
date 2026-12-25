package dev.commitnews

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Properties

class CommitNewsBundleTest {
    private fun load(suffix: String) = Properties().apply {
        CommitNewsBundleTest::class.java.getResourceAsStream("/messages/CommitNewsBundle$suffix.properties")!!
            .bufferedReader(Charsets.UTF_8).use(::load)
    }

    private val english = load("")
    private val korean = load("_ko")

    @Test
    fun `두 언어에 같은 글자가 빠짐없이 있다`() {
        assertEquals(english.stringPropertyNames(), korean.stringPropertyNames())
        assertEquals(english["plugin.name"], korean["plugin.name"])
        assertEquals("en" to "ko", english["headlines.language"] to korean["headlines.language"])
    }

    @Test
    fun `기본 파일은 영어다`() {
        assertTrue(english.values.none { Regex("[가-힣]").containsMatchIn(it.toString()) })
    }
}

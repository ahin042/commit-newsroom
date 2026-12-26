package dev.commitnews.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

/** 진짜 bin/newsroom을 실행해 플러그인이 같은 뜻으로 읽는지 확인한다. */
class LanguageCommandTest {
    @get:Rule
    val home = TemporaryFolder()

    private val file get() = home.root.toPath().resolve(".commit-newsroom")
    private val command get() = LanguageCommand(file)

    private val script = Path.of("bin/newsroom").toAbsolutePath()

    private fun newsroom(vararg arguments: String) = run(script, *arguments)

    private fun run(script: Path, vararg arguments: String): Int {
        assumeTrue("셸이 없는 운영체제", Files.isExecutable(Path.of("/bin/sh")))
        val process = ProcessBuilder("/bin/sh", script.toString(), *arguments).redirectErrorStream(true)
            .apply { environment()["HOME"] = home.root.path }
            .start()
        process.inputStream.readAllBytes()
        return process.waitFor()
    }

    @Test
    fun `터미널에 친 언어를 읽는다`() {
        val expected = mapOf(
            "korea" to LanguageChoice.KOREAN, "ko" to LanguageChoice.KOREAN,
            "english" to LanguageChoice.ENGLISH, "auto" to LanguageChoice.SAME_AS_IDE,
        )
        for ((word, language) in expected) {
            assertEquals(0, newsroom(word))
            assertEquals(word, language, command.read(handled = 0)?.language)
        }
        assertEquals("임시 파일을 남기지 않는다", listOf(".commit-newsroom"), home.root.list()!!.toList())
    }

    @Test
    fun `korea나 english라는 이름으로 설치하면 그 낱말만 쳐도 된다`() {
        assumeTrue("셸이 없는 운영체제", Files.isExecutable(Path.of("/bin/sh")))
        val bin = home.newFolder("bin").toPath()
        val korea = Files.createSymbolicLink(bin.resolve("korea"), script)
        val english = Files.createSymbolicLink(bin.resolve("english"), script)

        assertEquals(0, run(korea))
        assertEquals(LanguageChoice.KOREAN, command.read(handled = 0)?.language)
        assertEquals(0, run(english))
        assertEquals(LanguageChoice.ENGLISH, command.read(handled = 0)?.language)
        assertEquals("뒤에 다른 말이 붙어도 이름을 따른다", 0, run(korea, "newsroom"))
        assertEquals(LanguageChoice.KOREAN, command.read(handled = 0)?.language)
    }

    @Test
    fun `모르는 말이면 아무것도 바꾸지 않는다`() {
        assertNotEquals(0, newsroom("klingon"))
        assertNotEquals(0, newsroom())
        assertNull(command.read(handled = 0))
    }

    @Test
    fun `이미 따른 명령과 엉뚱한 파일은 무시한다`() {
        newsroom("korea")
        assertNull(command.read(handled = command.read(handled = 0)!!.time))

        Files.writeString(file, "")
        assertNull(command.read(handled = 0))
        Files.writeString(file, "korean".repeat(1000))
        assertNull(command.read(handled = 0))
    }
}

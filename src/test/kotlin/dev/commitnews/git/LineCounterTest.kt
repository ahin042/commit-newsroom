package dev.commitnews.git

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

class LineCounterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun file(name: String, content: ByteArray): Path = folder.root.toPath().resolve(name).also { Files.write(it, content) }
    private fun file(name: String, content: String) = file(name, content.toByteArray())
    private fun count(vararg files: Path) = LineCounter().count(files.toList())

    @Test
    fun `Git과 같은 방식으로 줄을 센다`() {
        assertEquals(0, count(file("empty", "")))
        assertEquals(2, count(file("newline", "가\n나\n")))
        assertEquals(2, count(file("no-newline", "가\n나")))
        assertEquals(3, count(file("blank", "\n\n\n")))
    }

    @Test
    fun `큰 파일도 끝까지 센다`() {
        assertEquals(100_001, count(file("big", "0123456789\n".repeat(100_000) + "끝")))
    }

    @Test
    fun `바이너리와 없는 파일은 건너뛴다`() {
        assertEquals(0, count(file("binary", byteArrayOf(1, 10, 0, 10)), folder.root.toPath().resolve("missing")))
    }

    @Test
    fun `내용이 바뀌면 다시 센다`() {
        val counter = LineCounter()
        val file = file("a", "1\n")
        assertEquals(1, counter.count(listOf(file)))

        Files.writeString(file, "1\n2\n3\n")

        assertEquals(3, counter.count(listOf(file)))
    }
}

package dev.commitnews.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CancellationException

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
    fun `상한 안의 큰 파일은 끝까지 센다`() {
        assertEquals(90_001, count(file("big", "0123456789\n".repeat(90_000) + "끝")))
    }

    @Test
    fun `파일 개수 상한을 넘으면 앞의 파일만 센다`() {
        val files = listOf(file("a", "1\n"), file("b", "1\n2\n"), file("c", "1\n2\n3\n"))

        assertEquals(3, LineCounter(maxFiles = 2).count(files))
    }

    @Test
    fun `크기 상한을 넘으면 앞쪽까지 센 줄 수만 쓴다`() {
        val file = file("big", "123456789\n".repeat(20_000))

        assertEquals(10_000, LineCounter(maxBytes = 100_000).count(listOf(file)))
        assertEquals("줄 중간에서 끊기면 그 줄도 센다", 2, LineCounter(maxBytes = 15).count(listOf(file)))
    }

    @Test
    fun `기본 상한은 파일 1000개와 1MB다`() {
        val many = (1..1001).map { file("f$it", "1\n") }
        assertEquals(1000, LineCounter().count(many))
        assertEquals(1024 * 1024, count(file("huge", "\n".repeat(1024 * 1024 + 10))))
    }

    @Test
    fun `파일을 읽는 도중에 취소할 수 있다`() {
        val counter = LineCounter()
        val file = file("big", "123456789\n".repeat(50_000))
        var calls = 0

        assertThrows(CancellationException::class.java) {
            counter.count(listOf(file)) { if (++calls == 3) throw CancellationException() }
        }

        assertEquals("한 파일 안에서 멈춘다", 3, calls)
        assertEquals("취소한 뒤에도 처음부터 다시 센다", 50_000, counter.count(listOf(file)))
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

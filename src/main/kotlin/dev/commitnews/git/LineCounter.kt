package dev.commitnews.git

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/**
 * 아직 Git이 추적하지 않는 새 파일의 줄 수를 센다. 바뀌지 않은 파일은 다시 읽지 않는다.
 * 한 번에 한 스레드에서만 쓴다.
 *
 * 무시 설정이 빠진 저장소에는 새 파일이 수만 개일 수 있어 읽는 양에 상한을 둔다.
 *
 * @property maxFiles 앞에서부터 이 개수까지만 센다.
 * @property maxBytes 파일마다 앞쪽 이 크기까지만 센다.
 */
class LineCounter(val maxFiles: Int = MAX_FILES, private val maxBytes: Long = MAX_BYTES) {
    private data class Counted(val size: Long, val modified: Long, val lines: Int)

    private var cache = emptyMap<Path, Counted>()

    /** [checkCanceled]는 읽는 도중에 거듭 부른다. 예외를 던지면 거기서 멈춘다. */
    fun count(files: List<Path>, checkCanceled: () -> Unit = {}): Int {
        val counted = files.take(maxFiles).mapNotNull { file ->
            checkCanceled()
            countOrNull(file, checkCanceled)?.let { file to it }
        }.toMap()
        cache = counted
        return counted.values.sumOf { it.lines.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** 세는 사이에 지워지거나 읽을 수 없는 파일은 건너뛴다. */
    private fun countOrNull(file: Path, checkCanceled: () -> Unit): Counted? = try {
        val attributes = Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        val size = attributes.size()
        val modified = attributes.lastModifiedTime().toMillis()
        when {
            // Git은 심볼릭 링크를 대상 경로가 적힌 한 줄짜리 파일로 다룬다.
            attributes.isSymbolicLink -> Counted(size, modified, 1)
            !attributes.isRegularFile -> null
            else -> cache[file]?.takeIf { it.size == size && it.modified == modified }
                ?: Counted(size, modified, readLines(file, checkCanceled))
        }
    } catch (_: IOException) {
        null
    }

    private fun readLines(file: Path, checkCanceled: () -> Unit): Int = Files.newInputStream(file).use { input ->
        val buffer = ByteArray(BUFFER_SIZE)
        var read = input.readNBytes(buffer, 0, minOf(BINARY_CHECK_SIZE.toLong(), maxBytes).toInt())
        if (read == 0 || (0 until read).any { buffer[it] == 0.toByte() }) return 0

        var remaining = maxBytes
        var lines = 0
        var last: Byte = 0
        while (read > 0) {
            for (i in 0 until read) if (buffer[i] == NEWLINE) lines++
            last = buffer[read - 1]
            remaining -= read
            if (remaining <= 0) break
            checkCanceled()
            read = input.read(buffer, 0, minOf(BUFFER_SIZE.toLong(), remaining).toInt())
        }
        if (last == NEWLINE) lines else lines + 1
    }

    private companion object {
        /** 4만 개를 모두 읽으면 3초 넘게 걸렸고, 1000개까지는 0.2초 안에 끝났다. */
        const val MAX_FILES = 1000

        /** 직접 쓴 코드 파일은 거의 넘지 않는 크기다. */
        const val MAX_BYTES = 1024L * 1024
        const val BUFFER_SIZE = 64 * 1024

        /** Git도 앞쪽 8000바이트에 NUL이 있으면 바이너리로 본다. */
        const val BINARY_CHECK_SIZE = 8000
        const val NEWLINE = '\n'.code.toByte()
    }
}

package dev.commitnews.git

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/**
 * 아직 Git이 추적하지 않는 새 파일의 줄 수를 센다. 바뀌지 않은 파일은 다시 읽지 않는다.
 * 한 번에 한 스레드에서만 쓴다.
 */
class LineCounter {
    private data class Counted(val size: Long, val modified: Long, val lines: Int)

    private var cache = emptyMap<Path, Counted>()

    fun count(files: List<Path>): Int {
        val counted = files.mapNotNull { file -> countOrNull(file)?.let { file to it } }.toMap()
        cache = counted
        return counted.values.sumOf { it.lines.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** 세는 사이에 지워지거나 읽을 수 없는 파일은 건너뛴다. */
    private fun countOrNull(file: Path): Counted? = try {
        val attributes = Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        val size = attributes.size()
        val modified = attributes.lastModifiedTime().toMillis()
        when {
            // Git은 심볼릭 링크를 대상 경로가 적힌 한 줄짜리 파일로 다룬다.
            attributes.isSymbolicLink -> Counted(size, modified, 1)
            !attributes.isRegularFile -> null
            else -> cache[file]?.takeIf { it.size == size && it.modified == modified }
                ?: Counted(size, modified, readLines(file))
        }
    } catch (_: IOException) {
        null
    }

    private fun readLines(file: Path): Int = Files.newInputStream(file).use { input ->
        val buffer = ByteArray(64 * 1024)
        var read = input.readNBytes(buffer, 0, BINARY_CHECK_SIZE)
        if (read == 0 || (0 until read).any { buffer[it] == 0.toByte() }) return 0

        var lines = 0
        var last: Byte = 0
        while (read > 0) {
            for (i in 0 until read) if (buffer[i] == NEWLINE) lines++
            last = buffer[read - 1]
            read = input.read(buffer)
        }
        if (last == NEWLINE) lines else lines + 1
    }

    private companion object {
        /** Git도 앞쪽 8000바이트에 NUL이 있으면 바이너리로 본다. */
        const val BINARY_CHECK_SIZE = 8000
        const val NEWLINE = '\n'.code.toByte()
    }
}

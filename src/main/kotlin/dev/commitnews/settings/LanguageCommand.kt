package dev.commitnews.settings

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * 터미널에서 `korea`나 `newsroom korea`를 치면 남는 파일. 읽기만 한다.
 * IDE 여러 개가 함께 읽으므로 한 번만 쳐도 모두 바뀐다.
 */
class LanguageCommand(private val file: Path = Path.of(System.getProperty("user.home"), ".commit-newsroom")) {

    /** @property time 파일이 바뀐 시각. 이미 따른 명령인지 구별한다. */
    data class Request(val language: LanguageChoice, val time: Long)

    /** [handled] 시각의 명령은 이미 따랐으므로 다시 읽지 않는다. 새 명령이 없으면 null. */
    fun read(handled: Long): Request? = try {
        val time = Files.getLastModifiedTime(file).toMillis()
        if (time == handled || Files.size(file) > MAX_BYTES) null
        else languages[Files.readString(file).trim()]?.let { Request(it, time) }
    } catch (_: IOException) {
        null
    }

    private companion object {
        const val MAX_BYTES = 100

        /** bin/newsroom이 적는 낱말. */
        val languages = mapOf(
            "korean" to LanguageChoice.KOREAN,
            "english" to LanguageChoice.ENGLISH,
            "auto" to LanguageChoice.SAME_AS_IDE,
        )
    }
}

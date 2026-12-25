package dev.commitnews.core

/** 플러그인에 들어 있는 문구 파일. */
object BundledHeadlines {
    private const val PATH = "/headlines/ko.txt"

    val book: HeadlineBook by lazy {
        val stream = checkNotNull(BundledHeadlines::class.java.getResourceAsStream(PATH)) { "문구 파일이 없습니다: $PATH" }
        HeadlineBook.parse(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }
}

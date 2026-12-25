package dev.commitnews.core

/** 플러그인에 들어 있는 문구 파일. */
object BundledHeadlines {
    private val books = Language.entries.associateWith { lazy { load("/headlines/${it.code}.txt") } }

    fun book(language: Language): HeadlineBook = books.getValue(language).value

    private fun load(path: String): HeadlineBook {
        val stream = checkNotNull(BundledHeadlines::class.java.getResourceAsStream(path)) { "문구 파일이 없습니다: $path" }
        return HeadlineBook.parse(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }
}

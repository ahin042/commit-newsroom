package dev.commitnews.core

/** 뉴스 문구가 준비된 언어. [code]는 headlines 리소스의 파일 이름이다. */
enum class Language(val code: String) {
    KOREAN("ko"),
    ENGLISH("en"),
}

package dev.commitnews.settings

import dev.commitnews.CommitNewsBundle.message
import dev.commitnews.core.Language

/** 설정에서 고르는 뉴스 언어. */
enum class LanguageChoice(private val fixed: Language?) {
    SAME_AS_IDE(null),
    KOREAN(Language.KOREAN),
    ENGLISH(Language.ENGLISH);

    /** IDE와 같게 하면 메뉴와 설정 화면에 쓰인 글자 파일의 언어를 따른다. */
    val language: Language
        get() = fixed ?: message("headlines.language").let { code -> Language.entries.first { it.code == code } }

    /** 언어 이름은 어느 화면에서든 알아볼 수 있게 그 언어로 적는다. */
    val displayName: String
        get() = when (this) {
            SAME_AS_IDE -> message("settings.language.ide")
            KOREAN -> "한국어"
            ENGLISH -> "English"
        }
}

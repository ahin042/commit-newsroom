package dev.commitnews.core

/** 문구 안에 `{lines}`처럼 넣을 수 있는 값. */
enum class Variable(val valueIn: (NewsState) -> Int?) {
    LINES({ it.lines }),
    HOURS({ it.hours }),
    COMMITS({ it.commits });

    val placeholder: String = "{${name.lowercase()}}"
}

package dev.commitnews.core

/** 문구 안에 `{lines}`처럼 넣을 수 있는 값. `{lines:line/lines}`는 값이 1인지에 따라 낱말을 고른다. */
enum class Variable(val valueIn: (NewsState) -> Int?) {
    LINES({ it.lines }),
    HOURS({ it.hours }),
    COMMITS({ it.commits });

    companion object {
        fun named(name: String): Variable? = entries.find { it.name.lowercase() == name }
    }
}

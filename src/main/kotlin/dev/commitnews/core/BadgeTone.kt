package dev.commitnews.core

/** 딱지 색 구분. 실제 색은 화면 쪽에서 정한다. */
enum class BadgeTone {
    RED, ORANGE, BLUE;

    companion object {
        private val redLabels = setOf("속보", "특보", "긴급", "재난문자")
        private val orangeLabels = setOf("단독", "호외")

        fun of(label: String): BadgeTone = when (label) {
            in redLabels -> RED
            in orangeLabels -> ORANGE
            else -> BLUE
        }
    }
}

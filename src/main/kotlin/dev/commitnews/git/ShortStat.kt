package dev.commitnews.git

/** `git diff --shortstat` 결과에서 추가+삭제 줄 수를 읽는다. 바이너리는 Git이 이미 빼 준다. */
object ShortStat {
    private val changedLines = Regex("""(\d+) (?:insertion|deletion)""")

    fun lines(output: String): Int =
        changedLines.findAll(output).sumOf { it.groupValues[1].toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

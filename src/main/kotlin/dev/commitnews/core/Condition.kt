package dev.commitnews.core

/** 문구를 내보내도 사실과 맞는지 확인하는 조건. */
fun interface Condition {
    fun isMetBy(state: NewsState): Boolean

    companion object {
        private val comparison = Regex("""(lines|hours|commits)\s*(>=|<=|=)\s*(\d+)""")

        /** `lines=0`, `hours>=1` 같은 비교나 `clean`, `synced`, `no-commit`을 읽는다. */
        fun parse(text: String): Condition {
            when (text) {
                "clean" -> return Condition { it.clean }
                "synced" -> return Condition { it.synced }
                "no-commit" -> return Condition { it.noCommitSinceChange }
            }
            val match = requireNotNull(comparison.matchEntire(text)) { "알 수 없는 조건: $text" }
            val (name, operator, number) = match.destructured
            val variable = Variable.valueOf(name.uppercase())
            val expected = requireNotNull(number.toIntOrNull()) { "너무 큰 수: $text" }

            return Condition { state ->
                // 업스트림이 없어 커밋 수를 모르면 어떤 비교도 참이 아니다.
                val actual = variable.valueIn(state) ?: return@Condition false
                when (operator) {
                    ">=" -> actual >= expected
                    "<=" -> actual <= expected
                    else -> actual == expected
                }
            }
        }
    }
}

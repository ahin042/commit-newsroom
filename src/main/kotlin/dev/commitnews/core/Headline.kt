package dev.commitnews.core

/** 화면에 그대로 내보낼 수 있는 완성된 뉴스. */
data class NewsItem(val label: String, val title: String)

/** 값이 채워지기 전의 문구. */
class Headline(
    val label: String,
    val template: String,
    private val conditions: List<Condition> = emptyList(),
) {
    private val variables: Set<Variable> = bracesPattern.findAll(template).map { braces ->
        val name = placeholderPattern.matchEntire(braces.value)?.groupValues?.get(1)
        requireNotNull(name?.let(Variable::named)) { "알 수 없는 값: ${braces.value}" }
    }.toSet()

    /**
     * 적힌 조건을 모두 만족하고, 문구에 들어가는 값이 1 이상일 때만 내보낸다.
     * "미커밋 0줄 발생"이나 "0시간째" 같은 문구는 조건을 빠뜨려도 나오지 않는다.
     */
    fun isTrueIn(state: NewsState): Boolean =
        conditions.all { it.isMetBy(state) } && variables.all { (it.valueIn(state) ?: 0) >= 1 }

    fun render(state: NewsState): NewsItem {
        val title = placeholderPattern.replace(template) { match ->
            val (name, singular, plural) = match.destructured
            val value = Variable.named(name)?.valueIn(state)
            when {
                plural.isEmpty() -> value.toString()
                value == 1 -> singular
                else -> plural
            }
        }
        return NewsItem(label, title)
    }

    override fun toString(): String = "[$label] $template"

    private companion object {
        val bracesPattern = Regex("""\{[^}]*}""")
        val placeholderPattern = Regex("""\{(\w+)(?::([^{}/]+)/([^{}/]+))?}""")
    }
}

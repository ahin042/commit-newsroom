package dev.commitnews.core

/** 화면에 그대로 내보낼 수 있는 완성된 뉴스. */
data class NewsItem(val label: String, val title: String) {
    val tone: BadgeTone get() = BadgeTone.of(label)
}

/** 값이 채워지기 전의 문구. */
class Headline(
    val label: String,
    val template: String,
    private val conditions: List<Condition> = emptyList(),
) {
    private val variables = Variable.entries.filter { it.placeholder in template }

    init {
        val unknown = placeholderPattern.findAll(template).map { it.value }
            .filter { found -> Variable.entries.none { it.placeholder == found } }
            .toList()
        require(unknown.isEmpty()) { "알 수 없는 값: ${unknown.joinToString()}" }
    }

    /**
     * 적힌 조건을 모두 만족하고, 문구에 들어가는 값이 1 이상일 때만 내보낸다.
     * "미커밋 0줄 발생"이나 "0시간째" 같은 문구는 조건을 빠뜨려도 나오지 않는다.
     */
    fun isTrueIn(state: NewsState): Boolean =
        conditions.all { it.isMetBy(state) } && variables.all { (it.valueIn(state) ?: 0) >= 1 }

    fun render(state: NewsState): NewsItem {
        val title = variables.fold(template) { text, variable ->
            text.replace(variable.placeholder, variable.valueIn(state).toString())
        }
        return NewsItem(label, title)
    }

    override fun toString(): String = "[$label] $template"

    private companion object {
        val placeholderPattern = Regex("""\{[^}]*}""")
    }
}

package dev.commitnews.core

/** 문구를 내보내는 상황. 단계별 순환 문구와 커밋·푸시 직후 문구로 나뉜다. */
enum class Section(val title: String) {
    CALM("평온"),
    CAUTION("주의"),
    WARNING("경고"),
    DISASTER("재난"),
    COMMITTED("커밋 직후"),
    PUSHED("푸시 직후");

    companion object {
        fun of(stage: Stage): Section = when (stage) {
            Stage.CALM -> CALM
            Stage.CAUTION -> CAUTION
            Stage.WARNING -> WARNING
            Stage.DISASTER -> DISASTER
        }
    }
}

/**
 * 문구 파일 전체.
 *
 * ```
 * # 설명
 * == 주의 ==
 * [사회] 커밋 없이 {hours}시간째... | no-commit, hours>=1
 * ```
 */
class HeadlineBook private constructor(private val sections: Map<Section, List<Headline>>) {

    fun headlines(section: Section): List<Headline> = sections[section].orEmpty()

    companion object {
        private val sectionLine = Regex("""==\s*(.+?)\s*==""")
        private val headlineLine = Regex("""\[([^\[\]]+)]\s*([^|]+?)\s*(?:\|\s*(.+))?""")

        fun parse(text: String): HeadlineBook {
            val sections = mutableMapOf<Section, MutableList<Headline>>()
            var current: Section? = null

            text.lines().forEachIndexed { index, rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
                try {
                    val sectionTitle = sectionLine.matchEntire(line)?.groupValues?.get(1)
                    if (sectionTitle != null) {
                        current = requireNotNull(Section.entries.find { it.title == sectionTitle }) {
                            "알 수 없는 구역: $sectionTitle"
                        }
                    } else {
                        val section = requireNotNull(current) { "구역 제목보다 문구가 먼저 나왔습니다" }
                        sections.getOrPut(section) { mutableListOf() } += parseHeadline(line)
                    }
                } catch (e: IllegalArgumentException) {
                    throw IllegalArgumentException("${index + 1}번째 줄: ${e.message}", e)
                }
            }
            return HeadlineBook(sections)
        }

        private fun parseHeadline(line: String): Headline {
            val match = requireNotNull(headlineLine.matchEntire(line)) { "읽을 수 없는 문구: $line" }
            val (label, template, conditions) = match.destructured
            return Headline(
                label = label,
                template = template,
                conditions = if (conditions.isEmpty()) emptyList()
                else conditions.split(",").map { Condition.parse(it.trim()) },
            )
        }
    }
}

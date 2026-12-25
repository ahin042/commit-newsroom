package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** 실제 문구 파일을 있을 수 있는 상태 조합 전부에 대 보고 검사한다. */
@RunWith(Parameterized::class)
class BundledHeadlinesTest(private val language: Language) {
    /** 문구가 무엇을 말하는지 알아보는 표현. */
    private class Claims(val zero: Regex, val push: Regex, val noCommit: Regex, val allDone: Regex)

    private val claims = when (language) {
        Language.KOREAN -> Claims(
            zero = Regex("""(?<!\d)0(줄|시간|개)"""), push = Regex("푸시"), noCommit = Regex("커밋 없"), allDone = Regex("모두 완료"),
        )
        Language.ENGLISH -> Claims(
            zero = Regex("""\b0\b"""), push = Regex("push", RegexOption.IGNORE_CASE),
            noCommit = Regex("no commits|without a commit", RegexOption.IGNORE_CASE), allDone = Regex("Everything committed and pushed"),
        )
    }

    private val book = BundledHeadlines.book(language)
    private val stageSections = Stage.entries.map { Section.of(it) }

    private val states: List<NewsState> = buildList {
        for (lines in listOf(0, 1, 99, 100, 299, 300, 499, 500, 3000))
            for (hours in listOf(0, 1, 2, 3, 5, 6, 30))
                for (commits in listOf(null, 0, 1, 2, 3, 10))
                    for (clean in listOf(true, false))
                        for (synced in listOf(true, false))
                            for (noCommit in listOf(true, false)) {
                                if (clean && (lines > 0 || hours > 0)) continue
                                if (synced && commits != 0) continue
                                add(NewsState(lines, hours, commits, clean, synced, noCommit))
                            }
    }

    private fun usable(section: Section, state: NewsState) = book.headlines(section).filter { it.isTrueIn(state) }

    @Test
    fun `구역마다 문구가 충분하다`() {
        val expected = mapOf(
            Section.CALM to 7, Section.CAUTION to 8, Section.WARNING to 8, Section.DISASTER to 8,
            Section.COMMITTED to 6, Section.PUSHED to 6,
        )
        assertEquals(expected, Section.entries.associateWith { book.headlines(it).size })
    }

    @Test
    fun `같은 제목이 두 번 들어 있지 않다`() {
        val titles = Section.entries.flatMap { book.headlines(it) }.map { it.template }
        assertEquals(titles.distinct(), titles)
    }

    @Test
    fun `어떤 상태에서도 번갈아 보여줄 문구가 둘 이상 있다`() {
        for (state in states) {
            val section = Section.of(StageRules().judge(state))
            assertTrue("$section $state", usable(section, state).size >= 2)
        }
    }

    @Test
    fun `커밋과 푸시 직후에는 어떤 상태에서도 문구가 둘 이상 있다`() {
        for (state in states) {
            assertTrue("$state", usable(Section.COMMITTED, state).size >= 2)
            assertTrue("$state", usable(Section.PUSHED, state).size >= 2)
        }
    }

    @Test
    fun `완성된 문구에 빈 값이나 0인 값이 남지 않는다`() {
        for (state in states) for (section in Section.entries) for (headline in usable(section, state)) {
            val title = headline.render(state).title
            assertFalse(title, title.contains('{') || title.contains("null"))
            assertFalse("$title $state", state.lines > 0 && claims.zero.containsMatchIn(title))
        }
    }

    @Test
    fun `업스트림이 없으면 푸시 이야기를 하지 않는다`() {
        for (state in states.filter { it.commits == null }) for (section in stageSections + Section.COMMITTED) {
            val aboutPush = usable(section, state).filter { claims.push.containsMatchIn(it.template) }
            assertTrue("$aboutPush $state", aboutPush.isEmpty())
        }
    }

    @Test
    fun `중간에 커밋했으면 커밋이 없었다고 하지 않는다`() {
        assertEquals(3, stageSections.flatMap { book.headlines(it) }.count { claims.noCommit.containsMatchIn(it.template) })

        for (state in states.filter { !it.noCommitSinceChange }) for (section in stageSections) {
            val wrong = usable(section, state).filter { claims.noCommit.containsMatchIn(it.template) }
            assertTrue("$wrong $state", wrong.isEmpty())
        }
    }

    @Test
    fun `모두 완료했다는 문구는 정말 그럴 때만 나온다`() {
        for (state in states) {
            val shown = usable(Section.CALM, state).any { claims.allDone.containsMatchIn(it.template) }
            assertEquals("$state", state.clean && state.synced, shown)
        }
    }

    @Test
    fun `영어 낱말은 1일 때만 단수로 쓴다`() {
        assumeTrue(language == Language.ENGLISH)
        val counted = Regex("""\b(\d+) (?:uncommitted )?(line|commit|hour)(s?)\b""")
        for (state in states) for (section in Section.entries) for (headline in usable(section, state)) {
            val title = headline.render(state).title
            for (match in counted.findAll(title)) {
                val (number, _, plural) = match.destructured
                assertEquals(title, number != "1", plural.isNotEmpty())
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun languages() = Language.entries
    }
}

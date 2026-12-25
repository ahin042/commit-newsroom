package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadlineBookTest {
    @Test
    fun `구역별로 문구와 조건을 읽는다`() {
        val book = HeadlineBook.parse(
            """
            # 설명은 건너뛴다

            == 평온 ==
            [날씨] 변경 0줄, 전국 대체로 맑음 | lines=0
            == 주의 ==
            [사회] 커밋 없이 {hours}시간째... "잠깐만"이 길어져 | no-commit, hours>=1
            [속보] 미커밋 {lines}줄 발생
            """.trimIndent(),
        )

        assertEquals(listOf("[날씨] 변경 0줄, 전국 대체로 맑음"), book.headlines(Section.CALM).map { it.toString() })
        assertEquals(2, book.headlines(Section.CAUTION).size)
        assertTrue(book.headlines(Section.DISASTER).isEmpty())

        val withoutCommit = book.headlines(Section.CAUTION).first()
        assertTrue(withoutCommit.isTrueIn(NewsState(hours = 1, noCommitSinceChange = true)))
        assertFalse(withoutCommit.isTrueIn(NewsState(hours = 1, noCommitSinceChange = false)))
    }

    @Test
    fun `모든 단계에 구역이 있다`() {
        assertEquals(
            listOf(Section.CALM, Section.CAUTION, Section.WARNING, Section.DISASTER),
            Stage.entries.map { Section.of(it) },
        )
    }

    @Test
    fun `잘못된 줄은 번호와 함께 알려준다`() {
        val wrongFiles = listOf(
            "[속보] 구역 없는 문구",
            "== 없는 구역 ==",
            "== 평온 ==\n딱지 없는 문구",
            "== 평온 ==\n[날씨] 맑음 | sunny",
            "== 평온 ==\n[날씨] 맑음 |",
        )
        val expectedLines = listOf(1, 1, 2, 2, 2)

        wrongFiles.zip(expectedLines).forEach { (text, line) ->
            val error = assertThrows(text, IllegalArgumentException::class.java) { HeadlineBook.parse(text) }
            assertTrue(error.message, error.message!!.startsWith("${line}번째 줄"))
        }
    }
}

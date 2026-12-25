package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadlineTest {
    @Test
    fun `값을 모두 채운다`() {
        val headline = Headline("속보", "{lines}줄, {hours}시간, {commits}개, 다시 {lines}줄")

        val item = headline.render(NewsState(lines = 347, hours = 2, commits = 5))

        assertEquals(NewsItem("속보", "347줄, 2시간, 5개, 다시 347줄"), item)
    }

    @Test
    fun `조건을 모두 만족해야 사실이다`() {
        val headline = Headline("단신", "모두 완료", listOf(Condition { it.clean }, Condition { it.synced }))

        assertTrue(headline.isTrueIn(NewsState(clean = true, synced = true)))
        assertFalse(headline.isTrueIn(NewsState(clean = true, synced = false)))
    }

    @Test
    fun `들어갈 값이 0이거나 없으면 조건이 없어도 내보내지 않는다`() {
        assertFalse(Headline("속보", "미커밋 {lines}줄").isTrueIn(NewsState(lines = 0)))
        assertFalse(Headline("사회", "{hours}시간째").isTrueIn(NewsState(hours = 0)))
        assertFalse(Headline("교통", "{commits}개").isTrueIn(NewsState(commits = 0)))
        assertFalse(Headline("교통", "{commits}개").isTrueIn(NewsState(commits = null)))
        assertTrue(Headline("교통", "{commits}개").isTrueIn(NewsState(commits = 1)))
    }

    @Test
    fun `값이 1인지에 따라 낱말을 고른다`() {
        val headline = Headline("Traffic", "{commits} {commits:commit lands/commits land}")

        assertEquals("1 commit lands", headline.render(NewsState(commits = 1)).title)
        assertEquals("12 commits land", headline.render(NewsState(commits = 12)).title)
        assertFalse(headline.isTrueIn(NewsState(commits = 0)))
    }

    @Test
    fun `모르는 값이 들어간 문구는 거부한다`() {
        assertThrows(IllegalArgumentException::class.java) { Headline("Breaking", "{line:a/b}") }
        assertThrows(IllegalArgumentException::class.java) { Headline("Breaking", "{lines:line}") }
        assertThrows(IllegalArgumentException::class.java) { Headline("속보", "{line}줄 발생") }
    }
}

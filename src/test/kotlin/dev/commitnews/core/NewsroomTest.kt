package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsroomTest {
    private val rules = StageRules()
    private val newsroom = Newsroom(BundledHeadlines.book(Language.KOREAN))

    private fun titles(section: Section, state: NewsState) =
        newsroom.book.headlines(section).filter { it.isTrueIn(state) }.map { it.render(state) }

    @Test
    fun `처음 켰을 때는 속보로 치지 않는다`() {
        val state = NewsState(lines = 600)

        assertFalse(newsroom.hasBreaking(state, rules))
        assertFalse(newsroom.next(state, rules)!!.breaking)
    }

    @Test
    fun `단계가 바뀌면 새 단계의 문구가 속보로 끼어든다`() {
        newsroom.next(NewsState(lines = 99), rules)
        val state = NewsState(lines = 100)

        assertTrue(newsroom.hasBreaking(state, rules))
        val broadcast = newsroom.next(state, rules)!!
        assertTrue(broadcast.breaking)
        assertEquals(Stage.CAUTION, broadcast.stage)
        assertTrue(broadcast.item in titles(Section.CAUTION, state))
        assertFalse(newsroom.hasBreaking(state, rules))
    }

    @Test
    fun `커밋으로 단계까지 바뀌면 커밋 소식을 한 번만 내보낸다`() {
        newsroom.next(NewsState(lines = 600), rules)
        val after = NewsState(clean = true)
        val flash = Flash(Section.COMMITTED, after.copy(lines = 600))
        newsroom.interrupt(flash)

        val broadcast = newsroom.next(after, rules)!!

        assertTrue(broadcast.breaking)
        assertEquals(Stage.CALM, broadcast.stage)
        assertTrue(broadcast.item in titles(Section.COMMITTED, flash.state))
        assertFalse(newsroom.hasBreaking(after, rules))
        assertFalse(newsroom.next(after, rules)!!.breaking)
    }

    @Test
    fun `언어를 바꾸면 다음 뉴스부터 바뀐다`() {
        newsroom.next(NewsState(lines = 100), rules)
        newsroom.book = BundledHeadlines.book(Language.ENGLISH)

        val broadcast = newsroom.next(NewsState(lines = 100), rules)!!

        assertTrue(broadcast.item in titles(Section.CAUTION, NewsState(lines = 100)))
        assertFalse("언어가 바뀐 것은 속보가 아니다", broadcast.breaking)
    }

    @Test
    fun `제목마다 최신 값을 채운다`() {
        val seen = (100..160).mapNotNull { lines ->
            newsroom.next(NewsState(lines = lines), rules)!!.item.title.takeIf { "줄" in it }?.also { assertTrue(it, "${lines}줄" in it) }
        }
        assertNotNull(seen.firstOrNull())
    }
}

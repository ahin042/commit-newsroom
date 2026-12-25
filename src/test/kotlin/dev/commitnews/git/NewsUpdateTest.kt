package dev.commitnews.git

import dev.commitnews.core.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewsUpdateTest {
    private val snapshot = NewsSnapshot(
        mapOf("a" to RepoSnapshot("h", "main", "u", commits = 2, lines = 7, clean = false, reflog = emptyList())),
        emptyMap(),
    )

    private fun flash(vararg events: NewsEvent) = NewsUpdate(snapshot, events.toList()).flashAt(0)

    @Test
    fun `일어난 일이 없으면 끼어들지 않는다`() = assertNull(flash())

    @Test
    fun `여러 저장소의 커밋은 이번에 커밋한 줄 수를 합쳐 알린다`() {
        val flash = flash(NewsEvent.Committed(10), NewsEvent.Committed(5))!!

        assertEquals(Section.COMMITTED, flash.section)
        assertEquals(15, flash.state.lines)
        assertEquals(2, flash.state.commits)
    }

    @Test
    fun `커밋하고 바로 푸시했으면 푸시를 알린다`() {
        val flash = flash(NewsEvent.Committed(10), NewsEvent.Pushed(3))!!

        assertEquals(Section.PUSHED, flash.section)
        assertEquals(3, flash.state.commits)
    }

    @Test
    fun `푸시한 수를 하나라도 모르면 수를 말하지 않는다`() =
        assertNull(flash(NewsEvent.Pushed(3), NewsEvent.Pushed(null))!!.state.commits)
}

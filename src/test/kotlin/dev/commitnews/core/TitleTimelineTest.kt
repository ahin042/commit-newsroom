package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleTimelineTest {
    @Test
    fun `짧은 제목은 움직이지 않고 정한 시간만 떠 있다`() {
        val timeline = TitleTimeline(overflow = 0f, minimumMillis = 6000, speed = 40f)

        assertEquals(6000, timeline.totalMillis)
        assertEquals(6000, timeline.restMillisAt(0))
        assertFalse((0L..6000L).any { timeline.isMovingAt(it) })
        assertEquals(0f, timeline.offsetAt(3000))
    }

    @Test
    fun `긴 제목은 1초 멈췄다가 끝까지 민다`() {
        val timeline = TitleTimeline(overflow = 80f, minimumMillis = 6000, speed = 40f)

        assertEquals(1000, timeline.restMillisAt(0))
        assertFalse(timeline.isMovingAt(999))
        assertEquals(0f, timeline.offsetAt(1000))
        assertTrue(timeline.isMovingAt(1000))
        assertEquals(40f, timeline.offsetAt(2000))
        assertFalse(timeline.isMovingAt(3000))
        assertEquals(80f, timeline.offsetAt(3000))
        assertEquals(3000, timeline.restMillisAt(3000))
        assertEquals(6000, timeline.totalMillis)
    }

    @Test
    fun `아주 긴 제목은 끝까지 보여준 뒤에 바뀐다`() {
        val timeline = TitleTimeline(overflow = 400f, minimumMillis = 6000, speed = 40f)

        assertEquals(1000 + 10_000 + 1000, timeline.totalMillis)
        assertEquals(400f, timeline.offsetAt(timeline.totalMillis))
    }
}

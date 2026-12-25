package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgeToneTest {
    @Test
    fun `급한 소식은 빨강이다`() {
        listOf("속보", "특보", "긴급", "재난문자").forEach { assertEquals(it, BadgeTone.RED, BadgeTone.of(it)) }
    }

    @Test
    fun `단독과 호외는 주황이다`() {
        listOf("단독", "호외").forEach { assertEquals(it, BadgeTone.ORANGE, BadgeTone.of(it)) }
    }

    @Test
    fun `나머지는 파랑이다`() {
        listOf("날씨", "단신", "경제", "사회", "교통").forEach { assertEquals(it, BadgeTone.BLUE, BadgeTone.of(it)) }
    }
}

package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StageRulesTest {
    private val rules = StageRules()

    private fun judge(lines: Int = 0, hours: Int = 0) = rules.judge(NewsState(lines = lines, hours = hours))

    @Test
    fun `줄 수 기준값에 닿는 순간 단계가 바뀐다`() {
        assertEquals(Stage.CALM, judge(lines = 0))
        assertEquals(Stage.CALM, judge(lines = 99))
        assertEquals(Stage.CAUTION, judge(lines = 100))
        assertEquals(Stage.CAUTION, judge(lines = 299))
        assertEquals(Stage.WARNING, judge(lines = 300))
        assertEquals(Stage.WARNING, judge(lines = 499))
        assertEquals(Stage.DISASTER, judge(lines = 500))
    }

    @Test
    fun `시간 기준값에 닿는 순간 단계가 바뀐다`() {
        assertEquals(Stage.CALM, judge(hours = 0))
        assertEquals(Stage.CAUTION, judge(hours = 1))
        assertEquals(Stage.CAUTION, judge(hours = 2))
        assertEquals(Stage.WARNING, judge(hours = 3))
        assertEquals(Stage.WARNING, judge(hours = 5))
        assertEquals(Stage.DISASTER, judge(hours = 6))
    }

    @Test
    fun `줄 수와 시간 중 더 심한 쪽을 따른다`() {
        assertEquals(Stage.DISASTER, judge(lines = 10, hours = 6))
        assertEquals(Stage.DISASTER, judge(lines = 500, hours = 1))
        assertEquals(Stage.WARNING, judge(lines = 100, hours = 3))
    }

    @Test
    fun `바꾼 기준값을 따른다`() {
        val strict = StageRules(caution = Threshold(lines = 10, hours = 1))

        assertEquals(Stage.CAUTION, strict.judge(NewsState(lines = 10)))
    }
}

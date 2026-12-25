package dev.commitnews.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.random.Random

class HeadlineRotationTest {
    private val state = NewsState(lines = 100)
    private val headlines = List(5) { Headline("속보", "문구 $it") }

    @Test
    fun `한 바퀴 안에서는 같은 문구가 나오지 않는다`() {
        repeat(200) { seed ->
            val rotation = HeadlineRotation(Random(seed))
            repeat(3) {
                val round = List(headlines.size) { rotation.next(headlines, state) }
                assertEquals("seed=$seed", headlines.toSet(), round.toSet())
            }
        }
    }

    @Test
    fun `바퀴가 바뀌어도 직전 문구를 잇달아 내보내지 않는다`() {
        repeat(200) { seed ->
            val rotation = HeadlineRotation(Random(seed))
            val order = List(30) { rotation.next(headlines, state) }
            order.zipWithNext { previous, next -> assertNotEquals("seed=$seed", previous, next) }
        }
    }

    @Test
    fun `쓸 수 있는 문구가 도중에 바뀌어도 잇달아 반복하지 않는다`() {
        val sometimes = headlines + Headline("사회", "{hours}시간째")
        repeat(200) { seed ->
            val random = Random(seed)
            val rotation = HeadlineRotation(random)
            val order = List(60) { rotation.next(sometimes, state.copy(hours = random.nextInt(2))) }
            order.zipWithNext { previous, next -> assertNotEquals("seed=$seed", previous, next) }
        }
    }

    @Test
    fun `지금 사실인 문구만 고른다`() {
        val onlyTrue = Headline("속보", "미커밋 {lines}줄")
        val rotation = HeadlineRotation()

        repeat(5) { assertSame(onlyTrue, rotation.next(listOf(Headline("사회", "{hours}시간째"), onlyTrue), state)) }
    }

    @Test
    fun `쓸 문구가 없으면 null이다`() {
        assertNull(HeadlineRotation().next(emptyList(), state))
        assertNull(HeadlineRotation().next(listOf(Headline("사회", "{hours}시간째")), state))
    }
}

package dev.commitnews.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionTest {
    private fun check(condition: String, state: NewsState) = Condition.parse(condition).isMetBy(state)

    @Test
    fun `값을 비교한다`() {
        assertTrue(check("lines=0", NewsState(lines = 0)))
        assertFalse(check("lines=0", NewsState(lines = 1)))
        assertFalse(check("hours>=1", NewsState(hours = 0)))
        assertTrue(check("hours>=1", NewsState(hours = 1)))
        assertTrue(check("commits <= 3", NewsState(commits = 3)))
        assertFalse(check("commits <= 3", NewsState(commits = 4)))
    }

    @Test
    fun `업스트림이 없으면 커밋 수 조건은 모두 거짓이다`() {
        listOf("commits=0", "commits>=0", "commits<=9").forEach {
            assertFalse(it, check(it, NewsState(commits = null)))
        }
    }

    @Test
    fun `상태 조건을 확인한다`() {
        assertTrue(check("clean", NewsState(clean = true)))
        assertFalse(check("clean", NewsState(clean = false)))
        assertTrue(check("synced", NewsState(synced = true)))
        assertFalse(check("synced", NewsState(synced = false)))
        assertTrue(check("no-commit", NewsState(noCommitSinceChange = true)))
        assertFalse(check("no-commit", NewsState(noCommitSinceChange = false)))
    }

    @Test
    fun `모르는 조건은 거부한다`() {
        listOf("", "line=0", "lines>1", "lines=많음", "lines=99999999999").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { Condition.parse(it) }
        }
    }
}

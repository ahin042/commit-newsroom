package dev.commitnews.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsSnapshotTest {
    private val hour = 3_600_000L
    private val start = 1_000 * hour

    private fun repo(lines: Int = 0, commits: Int? = null, clean: Boolean = lines == 0, lastCommit: Long = 0, oldestChange: Long? = null) = RepoSnapshot(
        head = "h", branch = "main", upstream = null, commits = commits, lines = lines, clean = clean,
        reflog = listOf(ReflogEntry("h", lastCommit, "commit")), oldestChange = oldestChange,
    )

    @Test
    fun `저장소가 여러 개면 합산하고 가장 오래된 변경부터 센다`() {
        val state = NewsSnapshot(
            mapOf("a" to repo(lines = 100, commits = 2), "b" to repo(lines = 50, commits = 1), "c" to repo()),
            mapOf("a" to start + hour, "b" to start),
        ).stateAt(start + 3 * hour)

        assertEquals(150, state.lines)
        assertEquals(3, state.hours)
        assertEquals(3, state.commits)
        assertFalse(state.clean)
        assertFalse(state.synced)
        assertTrue(state.noCommitSinceChange)
    }

    @Test
    fun `모두 푸시했어도 업스트림 없는 저장소가 있으면 모두 완료가 아니다`() {
        val state = NewsSnapshot(mapOf("a" to repo(commits = 0), "b" to repo(commits = null)), emptyMap()).stateAt(start)

        assertEquals(0, state.commits)
        assertFalse(state.synced)
    }

    @Test
    fun `업스트림이 하나도 없으면 커밋 수를 모른다`() {
        assertNull(NewsSnapshot(mapOf("a" to repo()), emptyMap()).stateAt(start).commits)
    }

    @Test
    fun `시간은 내림하고 시계가 거꾸로 가도 음수가 되지 않는다`() {
        val snapshot = NewsSnapshot(mapOf("a" to repo(lines = 1)), mapOf("a" to start))

        assertEquals(0, snapshot.stateAt(start + hour - 1).hours)
        assertEquals(1, snapshot.stateAt(start + hour).hours)
        assertEquals(0, snapshot.stateAt(start - 5 * hour).hours)
    }

    @Test
    fun `변경이 생긴 뒤 일부만 커밋하면 커밋이 없었다고 하지 않는다`() {
        val snapshot = NewsSnapshot(mapOf("a" to repo(lines = 1, lastCommit = start + hour)), mapOf("a" to start))

        assertFalse(snapshot.stateAt(start + 2 * hour).noCommitSinceChange)
    }

    @Test
    fun `첫 변경 시각을 유지하고 변경이 사라지면 지운다`() {
        fun update(previous: Map<String, Long>, repo: RepoSnapshot, now: Long) =
            NewsSnapshot.updateDirtySince(previous, mapOf("a" to repo), now)

        val first = update(emptyMap(), repo(lines = 1), start)
        assertEquals(mapOf("a" to start), first)
        assertEquals(first, update(first, repo(lines = 9), start + hour))
        assertEquals(emptyMap<String, Long>(), update(first, repo(), start + hour))
    }

    @Test
    fun `지켜보지 않은 동안 모두 커밋했으면 남은 변경부터 다시 센다`() {
        fun resume(repo: RepoSnapshot, firstSeen: Set<String> = setOf("a")) =
            NewsSnapshot.updateDirtySince(mapOf("a" to start), mapOf("a" to repo), start + 5 * hour, firstSeen)["a"]
        val committed = start + 2 * hour

        assertEquals(start + 3 * hour, resume(repo(lines = 1, lastCommit = committed, oldestChange = start + 3 * hour)))
        assertEquals("지운 파일뿐이면 지금부터", start + 5 * hour, resume(repo(lines = 1, lastCommit = committed)))
        assertEquals("일부만 커밋", start, resume(repo(lines = 1, lastCommit = committed, oldestChange = start + hour)))
        assertEquals("커밋 없음", start, resume(repo(lines = 1, lastCommit = start - hour, oldestChange = start + 3 * hour)))
        assertEquals(
            "지켜보는 중", start,
            resume(repo(lines = 1, lastCommit = committed, oldestChange = start + 3 * hour), firstSeen = emptySet()),
        )
    }

    @Test
    fun `아직 읽지 못한 저장소의 시각은 지우지 않는다`() {
        assertEquals(mapOf("a" to start), NewsSnapshot.updateDirtySince(mapOf("a" to start), emptyMap(), start + hour))
    }
}

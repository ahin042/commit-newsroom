package dev.commitnews.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitStatusTest {
    private fun parse(vararg records: String) = GitStatus.parse(records.joinToString("") { it + "\u0000" })

    @Test
    fun `브랜치와 앞선 커밋 수를 읽는다`() {
        val status = parse(
            "# branch.oid abc123", "# branch.head main", "# branch.upstream origin/main", "# branch.ab +3 -12",
        )

        assertEquals(GitStatus("abc123", "main", 3, tracked = emptyList(), untracked = emptyList()), status)
    }

    @Test
    fun `첫 커밋 전과 브랜치 밖을 구분한다`() {
        assertNull(parse("# branch.oid (initial)", "# branch.head main").head)
        assertNull(parse("# branch.oid abc123", "# branch.head (detached)").branch)
    }

    @Test
    fun `업스트림이 사라졌으면 앞선 커밋 수를 모른다`() {
        assertNull(parse("# branch.oid abc123", "# branch.head main", "# branch.upstream origin/gone").ahead)
    }

    @Test
    fun `공백과 한글이 든 새 파일 경로를 그대로 읽는다`() {
        assertEquals(listOf("새 파일 1.txt", "a/b.txt"), parse("? 새 파일 1.txt", "? a/b.txt").untracked)
    }

    @Test
    fun `이름이 바뀐 파일의 원래 경로를 다른 항목으로 착각하지 않는다`() {
        val status = parse("2 R. N... 100644 100644 100644 aaa bbb R100 new.txt", "? old.txt", "? real.txt")

        assertEquals(listOf("new.txt"), status.tracked)
        assertEquals(listOf("real.txt"), status.untracked)
    }

    @Test
    fun `바뀐 파일과 충돌한 파일의 경로를 공백까지 읽는다`() {
        val status = parse(
            "1 .M N... 100644 100644 100644 aaa bbb 바뀐 파일.txt",
            "u UU N... 100644 100644 100644 100644 aaa bbb ccc 충돌 파일.txt",
        )

        assertEquals(listOf("바뀐 파일.txt", "충돌 파일.txt"), status.tracked)
    }

    @Test
    fun `안에 든 다른 저장소는 세지 않는다`() {
        val status = parse("? nested/")

        assertFalse(status.hasTrackedChanges)
        assertTrue(status.untracked.isEmpty())
    }
}

package dev.commitnews.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.util.concurrent.CancellationException

/** 임시 폴더에 진짜 Git 저장소를 만들어 확인한다. */
class RepoReaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var root: Path
    private lateinit var reader: RepoReader

    @Before
    fun setUp() {
        root = folder.newFolder("repo").toPath()
        git("init", "-q", "-b", "main")
        reader = RepoReader(root, processRunner(root))
    }

    private fun git(vararg arguments: String): String = checkNotNull(runGit(root, *arguments)) { arguments.joinToString(" ") }
    private fun write(name: String, content: String): Path = root.resolve(name).also {
        Files.createDirectories(it.parent)
        Files.writeString(it, content)
    }

    private fun lines(count: Int, prefix: String = "줄") = (1..count).joinToString("") { "$prefix $it\n" }
    private fun read() = reader.read()!!

    private fun commitAll(message: String = "수정") {
        git("add", "-A")
        git("commit", "-q", "-m", message)
    }

    private fun addRemote() {
        val remote = folder.newFolder("remote.git").toPath()
        runGit(remote, "init", "-q", "--bare")
        git("remote", "add", "origin", remote.toString())
    }

    private fun events(action: () -> Unit): List<NewsEvent> {
        val before = read()
        action()
        return reader.detect(before, read())
    }

    @Test
    fun `첫 커밋 전에도 새 파일과 스테이징한 파일을 센다`() {
        assertTrue(read().clean)

        write("새 파일.txt", lines(3))
        write("staged file.txt", lines(4))
        git("add", "staged file.txt")

        val snapshot = read()
        assertNull(snapshot.head)
        assertNull(snapshot.commits)
        assertEquals(7, snapshot.lines)
        assertFalse(snapshot.clean)
    }

    @Test
    fun `추적하지 않는 파일이 상한을 넘으면 앞의 파일만 센다`() {
        write("committed.txt", lines(1))
        commitAll()
        (1..5).forEach { write("new$it.txt", lines(it)) }
        write("committed.txt", lines(11))

        val snapshot = RepoReader(root, processRunner(root), LineCounter(maxFiles = 2)).read()!!

        assertEquals("추적 중인 파일의 변경은 상한과 상관없다", 10 + 1 + 2, snapshot.lines)
        assertFalse(snapshot.clean)
    }

    @Test
    fun `첫 커밋 전에는 스테이징한 파일을 상한보다 먼저 센다`() {
        write("a.txt", lines(1))
        write("z.txt", lines(7))
        git("add", "z.txt")

        assertEquals(7, RepoReader(root, processRunner(root), LineCounter(maxFiles = 1)).read()!!.lines)
    }

    @Test
    fun `새 파일을 읽는 도중에 취소하면 값을 내지 않는다`() {
        write("new.txt", lines(1))

        assertThrows(CancellationException::class.java) { reader.read { throw CancellationException() } }
    }

    @Test
    fun `추가, 삭제, 스테이징, 새 파일을 모두 합친다`() {
        write("edit.txt", lines(10))
        write("delete.txt", lines(5))
        write("staged.txt", lines(2))
        commitAll()
        assertTrue(read().clean)

        write("edit.txt", lines(10) + lines(3, "추가"))
        Files.delete(root.resolve("delete.txt"))
        write("staged.txt", lines(2) + lines(1, "추가"))
        git("add", "staged.txt")
        write("폴더/새 파일.txt", lines(4))

        assertEquals(3 + 5 + 1 + 4, read().lines)
    }

    @Test
    fun `바이너리는 줄로 세지 않지만 변경은 있는 것으로 본다`() {
        Files.write(root.resolve("a.bin"), byteArrayOf(0, 1, 2))
        commitAll()
        Files.write(root.resolve("a.bin"), byteArrayOf(0, 10, 10, 10))
        Files.write(root.resolve("b.bin"), byteArrayOf(0, 10, 10))

        val snapshot = read()
        assertEquals(0, snapshot.lines)
        assertFalse(snapshot.clean)
    }

    @Test
    fun `무시한 파일은 세지 않고 이름만 바꾼 파일은 0줄이다`() {
        write(".gitignore", "build/\n")
        write("old.txt", lines(20))
        commitAll()
        write("build/out.txt", lines(50))
        git("mv", "old.txt", "new.txt")

        val snapshot = read()
        assertEquals(0, snapshot.lines)
        assertFalse(snapshot.clean)
    }

    @Test
    fun `커밋하면 이번에 커밋한 줄 수를 알린다`() {
        write("a.txt", lines(3))
        assertEquals(listOf(NewsEvent.Committed(3)), events { commitAll("첫 커밋") })

        write("a.txt", lines(10))
        write("b.txt", lines(100))
        val partial = events {
            git("add", "a.txt")
            git("commit", "-q", "-m", "일부만")
        }
        assertEquals(listOf(NewsEvent.Committed(7)), partial)
        assertEquals(100, read().lines)
    }

    @Test
    fun `커밋이 아닌 이동은 알리지 않는다`() {
        write("a.txt", lines(3))
        commitAll()
        git("branch", "other")
        write("a.txt", lines(9))
        commitAll("commit: 이라고 적은 메시지")

        assertEquals(emptyList<NewsEvent>(), events { git("checkout", "-q", "other") })
        assertEquals(emptyList<NewsEvent>(), events { git("merge", "-q", "--ff-only", "main") })
        assertEquals(emptyList<NewsEvent>(), events { git("reset", "-q", "--hard", "HEAD~1") })
        assertEquals(emptyList<NewsEvent>(), events { git("commit", "-q", "--amend", "-m", "메시지만 수정") })
    }

    @Test
    fun `푸시 안 한 커밋을 세고 푸시를 알린다`() {
        addRemote()
        write("a.txt", lines(1))
        commitAll()
        assertNull(read().commits)

        assertEquals(listOf(NewsEvent.Pushed(null)), events { git("push", "-q", "-u", "origin", "main") })
        assertEquals(0, read().commits)

        repeat(3) { write("a.txt", lines(it + 2)); commitAll() }
        assertEquals(3, read().commits)
        assertEquals(listOf(NewsEvent.Pushed(3)), events { git("push", "-q") })
        assertEquals(0, read().commits)
    }

    @Test
    fun `남의 커밋을 받아온 것은 커밋도 푸시도 아니다`() {
        addRemote()
        write("a.txt", lines(1))
        commitAll()
        git("push", "-q", "-u", "origin", "main")
        val other = folder.newFolder("other").toPath()
        runGit(other, "clone", "-q", "-b", "main", folder.root.toPath().resolve("remote.git").toString(), ".")
        Files.writeString(other.resolve("b.txt"), "b\n")
        runGit(other, "add", "-A")
        runGit(other, "commit", "-q", "-m", "남의 커밋")
        assertNotNull(runGit(other, "push", "-q"))

        assertEquals(emptyList<NewsEvent>(), events { git("fetch", "-q") })
        assertEquals(emptyList<NewsEvent>(), events { git("merge", "-q", "--ff-only", "origin/main") })
    }

    @Test
    fun `변경이 생긴 뒤의 커밋만 센다`() {
        write("a.txt", lines(1))
        commitAll()
        val now = System.currentTimeMillis()

        assertTrue(read().mayHaveCommitSince(now - 60_000))
        assertFalse(read().mayHaveCommitSince(now + 60_000))
    }

    @Test
    fun `바뀐 파일 중 가장 먼저 수정된 시각을 읽는다`() {
        write("edit file.txt", lines(1))
        write("same.txt", lines(1))
        write("delete.txt", lines(1))
        commitAll()
        assertNull(read().oldestChange)

        Files.delete(root.resolve("delete.txt"))
        assertNull(read().oldestChange)

        Files.setLastModifiedTime(write("edit file.txt", lines(2)), FileTime.fromMillis(1_600_000_000_000))
        write("new.txt", lines(1))
        assertEquals(1_600_000_000_000, read().oldestChange)
    }

    @Test
    fun `읽어도 저장소의 어떤 파일도 바뀌지 않는다`() {
        write("a.txt", lines(3))
        write("same.txt", lines(3))
        commitAll()
        val before = read()
        write("a.txt", lines(5))
        write("new.txt", lines(5))
        // 내용은 같고 시각만 다르면 보통의 git status는 인덱스를 고쳐 쓴다.
        Files.setLastModifiedTime(root.resolve("same.txt"), FileTime.fromMillis(1_600_000_000_000))
        val contents = everyFile()

        repeat(2) { reader.detect(before, read()) }

        assertEquals(contents, everyFile())
        runGit(root, "status", optionalLocks = true)
        assertFalse("비교용 git status는 인덱스를 바꿔야 한다", contents == everyFile())
    }

    @Test
    fun `저장소가 아니면 null이다`() {
        val plain = folder.newFolder("plain").toPath()
        assertNull(RepoReader(plain, processRunner(plain)).read())
    }

    private fun everyFile(): Map<String, String> = Files.walk(root).use { paths ->
        paths.filter { Files.isRegularFile(it) }.toList().associate {
            root.relativize(it).toString() to "${Files.getLastModifiedTime(it)} ${Files.readAllBytes(it).contentHashCode()}"
        }
    }
}

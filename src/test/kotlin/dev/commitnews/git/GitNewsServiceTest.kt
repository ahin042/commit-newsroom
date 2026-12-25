package dev.commitnews.git

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.vcs.ProjectLevelVcsManager
import com.intellij.openapi.vcs.VcsDirectoryMapping
import com.intellij.openapi.vcs.changes.VcsDirtyScopeManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.HeavyPlatformTestCase
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.util.xmlb.XmlSerializer
import git4idea.GitVcs
import git4idea.config.GitVcsApplicationSettings
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList

/** 테스트용 IDE와 진짜 Git4Idea로 확인한다. */
class GitNewsServiceTest : HeavyPlatformTestCase() {
    private lateinit var root: Path
    private val received = CopyOnWriteArrayList<NewsUpdate>()
    private val collector = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun setUp() {
        super.setUp()
        root = createTempDir("repo").toPath().toRealPath()
    }

    override fun tearDown() {
        try {
            collector.cancel()
            GitVcsApplicationSettings.getInstance().setPathToGit(null)
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    private fun initRepository() {
        runGit(root, "init", "-q", "-b", "main")
        Files.writeString(root.resolve("a.txt"), "1\n2\n")
        commitAll()
    }

    private fun commitAll() {
        runGit(root, "add", "-A")
        assertNotNull(runGit(root, "commit", "-q", "-m", "test"))
    }

    private fun registerRepository() {
        // 방금 만든 .git 폴더를 IDE가 먼저 알아야 저장소로 등록된다.
        val directory = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(root)!!
        VfsUtil.markDirtyAndRefresh(false, true, true, directory)
        ProjectLevelVcsManager.getInstance(project)
            .setDirectoryMappings(listOf(VcsDirectoryMapping(root.toString(), GitVcs.NAME)))
        val registered = ApplicationManager.getApplication().executeOnPooledThread<GitRepository?> {
            GitRepositoryManager.getInstance(project).getRepositoryForRoot(directory)
        }
        waitUntil("저장소 등록") { registered.isDone }
        assertNotNull(registered.get())
    }

    private fun collect() {
        collector.launch { project.service<GitNewsService>().updates.collect { received += it } }
    }

    private fun refresh() {
        val directory = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(root)!!
        VfsUtil.markDirtyAndRefresh(false, true, true, directory)
        val updated = ApplicationManager.getApplication().executeOnPooledThread {
            GitRepositoryManager.getInstance(project).repositories.forEach { it.update() }
        }
        waitUntil("저장소 갱신") { updated.isDone }
        VcsDirtyScopeManager.getInstance(project).markEverythingDirty()
    }

    private fun waitUntil(what: String, condition: () -> Boolean) =
        PlatformTestUtil.waitWithEventsDispatching({ "$what: ${received.lastOrNull()}" }, condition, 10)

    private fun state() = received.lastOrNull()?.snapshot?.takeIf { it.repositories.isNotEmpty() }?.stateAt(System.currentTimeMillis())

    fun `test 변경과 커밋을 차례로 알린다`() {
        initRepository()
        registerRepository()
        collect()
        waitUntil("깨끗한 상태") { state()?.clean == true }
        assertTrue(received.all { it.events.isEmpty() })

        Files.writeString(root.resolve("a.txt"), "1\n2\n3\n")
        Files.writeString(root.resolve("한글 이름.txt"), "가\n나\n")
        refresh()
        waitUntil("변경 3줄") { state()?.lines == 3 }
        assertTrue(state()!!.noCommitSinceChange)

        commitAll()
        refresh()
        waitUntil("커밋 소식") { received.any { it.events == listOf(NewsEvent.Committed(3)) } }
        waitUntil("다시 깨끗한 상태") { state()?.clean == true }
    }

    fun `test Git 저장소가 없으면 빈 상태를 알린다`() {
        collect()
        waitUntil("첫 소식") { received.isNotEmpty() }

        assertTrue(received.last().snapshot.repositories.isEmpty())
    }

    fun `test Git을 실행할 수 없어도 오류 없이 빈 상태가 된다`() {
        initRepository()
        registerRepository()
        GitVcsApplicationSettings.getInstance().setPathToGit(root.resolve("없는-git").toString())
        collect()
        waitUntil("첫 소식") { received.isNotEmpty() }

        assertTrue(received.last().snapshot.repositories.isEmpty())
    }

    fun `test 받는 쪽이 사라지면 더 읽지 않는다`() {
        initRepository()
        registerRepository()
        collect()
        waitUntil("깨끗한 상태") { state()?.clean == true }

        collector.cancel()
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        val count = received.size
        Files.writeString(root.resolve("a.txt"), "바뀜\n")
        refresh()
        val until = System.currentTimeMillis() + 3_000
        waitUntil("3초") { System.currentTimeMillis() > until }

        assertEquals(count, received.size)
        assertEmpty(project.service<GitNewsService>().updates.replayCache)
    }

    fun `test 저장한 시각을 그대로 다시 읽는다`() {
        val storage = DirtySinceStorage()
        val dirty = RepoSnapshot("h", "main", null, null, 1, false, emptyList())
        storage.update(mapOf("/a" to dirty), 1234L)

        val element = XmlSerializer.serialize(storage.state)
        val restored = XmlSerializer.deserialize(element, DirtySinceStorage.Saved::class.java)

        assertEquals(mapOf("/a" to 1234L), restored.sinceByRoot)
    }
}

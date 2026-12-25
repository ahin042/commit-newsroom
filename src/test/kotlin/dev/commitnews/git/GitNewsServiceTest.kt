package dev.commitnews.git

import com.intellij.openapi.components.service
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.util.xmlb.XmlSerializer
import git4idea.config.GitVcsApplicationSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.util.concurrent.CopyOnWriteArrayList

/** 테스트용 IDE와 진짜 Git4Idea로 확인한다. */
class GitNewsServiceTest : GitIdeTestCase() {
    private val received = CopyOnWriteArrayList<NewsUpdate>()
    private val collector = CoroutineScope(SupervisorJob() + Dispatchers.Default)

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

    private fun collect() {
        collector.launch { project.service<GitNewsService>().updates.collect { received += it } }
    }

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

    fun `test IDE가 꺼진 동안 커밋했으면 예전 시각을 쓰지 않는다`() {
        initRepository()
        val fourHoursAgo = System.currentTimeMillis() - 4 * 3_600_000L
        project.service<DirtySinceStorage>().loadState(DirtySinceStorage.Saved(mapOf(root.toString() to fourHoursAgo)))
        val edited = Files.writeString(root.resolve("a.txt"), "1\n2\n3\n")
        Files.setLastModifiedTime(edited, FileTime.fromMillis(System.currentTimeMillis() + 2_000))
        registerRepository()
        collect()

        waitUntil("변경 1줄") { state()?.lines == 1 }
        assertEquals(0, state()!!.hours)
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
        storage.update(mapOf("/a" to dirty), 1234L, emptySet())

        val element = XmlSerializer.serialize(storage.state)
        val restored = XmlSerializer.deserialize(element, DirtySinceStorage.Saved::class.java)

        assertEquals(mapOf("/a" to 1234L), restored.sinceByRoot)
    }
}

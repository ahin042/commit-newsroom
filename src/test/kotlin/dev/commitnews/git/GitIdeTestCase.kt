package dev.commitnews.git

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vcs.ProjectLevelVcsManager
import com.intellij.openapi.vcs.VcsDirectoryMapping
import com.intellij.openapi.vcs.changes.VcsDirtyScopeManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.HeavyPlatformTestCase
import com.intellij.testFramework.PlatformTestUtil
import git4idea.GitVcs
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import java.nio.file.Files
import java.nio.file.Path

/** 테스트용 IDE에 진짜 Git 저장소를 연결해 준다. */
abstract class GitIdeTestCase : HeavyPlatformTestCase() {
    protected lateinit var root: Path

    override fun setUp() {
        super.setUp()
        root = createTempDir("repo").toPath().toRealPath()
    }

    protected fun initRepository() {
        runGit(root, "init", "-q", "-b", "main")
        Files.writeString(root.resolve("a.txt"), "1\n2\n")
        commitAll()
    }

    protected fun commitAll() {
        runGit(root, "add", "-A")
        assertNotNull(runGit(root, "commit", "-q", "-m", "test"))
    }

    protected fun registerRepository() {
        // 방금 만든 .git 폴더를 IDE가 먼저 알아야 저장소로 등록된다.
        val directory = refreshFiles()
        ProjectLevelVcsManager.getInstance(project)
            .setDirectoryMappings(listOf(VcsDirectoryMapping(root.toString(), GitVcs.NAME)))
        val registered = ApplicationManager.getApplication().executeOnPooledThread<GitRepository?> {
            GitRepositoryManager.getInstance(project).getRepositoryForRoot(directory)
        }
        waitUntil("저장소 등록") { registered.isDone }
        assertNotNull(registered.get())
    }

    /** IDE 밖에서 바꾼 파일과 Git 상태를 IDE가 알아채게 한다. */
    protected fun refresh() {
        refreshFiles()
        val updated = ApplicationManager.getApplication().executeOnPooledThread {
            GitRepositoryManager.getInstance(project).repositories.forEach { it.update() }
        }
        waitUntil("저장소 갱신") { updated.isDone }
        VcsDirtyScopeManager.getInstance(project).markEverythingDirty()
    }

    private fun refreshFiles() = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(root)!!.also {
        VfsUtil.markDirtyAndRefresh(false, true, true, it)
    }

    protected fun waitUntil(what: String, condition: () -> Boolean) =
        PlatformTestUtil.waitWithEventsDispatching({ what }, condition, 10)
}

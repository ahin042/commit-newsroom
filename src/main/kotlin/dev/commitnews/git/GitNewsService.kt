package dev.commitnews.git

import com.intellij.dvcs.repo.VcsRepositoryManager
import com.intellij.dvcs.repo.VcsRepositoryMappingListener
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ChangeListListener
import dev.commitnews.core.Flash
import dev.commitnews.core.Section
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import git4idea.repo.GitRepositoryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.CONFLATED
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import java.nio.file.Path

/** @property events 이번에 새로 일어난 커밋과 푸시. 처음 읽을 때는 비어 있다. */
data class NewsUpdate(val snapshot: NewsSnapshot, val events: List<NewsEvent>) {

    /** 한꺼번에 여러 일이 일어났으면 합쳐서 하나로 알린다. 커밋하고 바로 푸시했으면 푸시만 알린다. */
    fun flashAt(now: Long): Flash? {
        val state = snapshot.stateAt(now)
        val pushes = events.filterIsInstance<NewsEvent.Pushed>()
        val commits = events.filterIsInstance<NewsEvent.Committed>()
        return when {
            pushes.isNotEmpty() -> {
                val pushed = pushes.map { it.commits }
                Flash(Section.PUSHED, state.copy(commits = if (null in pushed) null else pushed.filterNotNull().sum()))
            }
            commits.isNotEmpty() -> Flash(Section.COMMITTED, state.copy(lines = commits.sumOf { it.lines }))
            else -> null
        }
    }
}

/** Git 변경을 지켜보다가 백그라운드에서 값을 모은다. */
@Service(Service.Level.PROJECT)
class GitNewsService(private val project: Project, scope: CoroutineScope) {

    /**
     * 받는 쪽이 있는 동안에만 이벤트를 구독하고 Git을 실행한다.
     * 받는 쪽이 모두 사라지거나 프로젝트가 닫히면 구독도 함께 풀린다.
     */
    val updates: SharedFlow<NewsUpdate> =
        watch().flowOn(Dispatchers.IO).shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

    private fun watch(): Flow<NewsUpdate> = flow {
        // 읽는 동안 이벤트가 아무리 많이 와도 다음 요청 하나로 합쳐진다.
        val requests = Channel<Unit>(CONFLATED)
        val connection = project.messageBus.connect()
        try {
            connection.subscribe(ChangeListListener.TOPIC, object : ChangeListListener {
                override fun changeListUpdateDone() {
                    requests.trySend(Unit)
                }
            })
            connection.subscribe(GitRepository.GIT_REPO_CHANGE, GitRepositoryChangeListener { requests.trySend(Unit) })
            connection.subscribe(
                VcsRepositoryManager.VCS_REPOSITORY_MAPPING_UPDATED,
                VcsRepositoryMappingListener { requests.trySend(Unit) },
            )

            var readers = emptyMap<String, RepoReader>()
            var before = emptyMap<String, RepoSnapshot>()
            requests.trySend(Unit)
            for (request in requests) {
                delay(QUIET_MILLIS)
                requests.tryReceive()

                val repositories = trustedRepositories()
                readers = repositories.associate { it.root.path to (readers[it.root.path] ?: readerFor(it)) }
                val after = buildMap {
                    val context = currentCoroutineContext()
                    for ((path, reader) in readers) {
                        context.ensureActive()
                        reader.read { context.ensureActive() }?.let { put(path, it) }
                    }
                }
                val events = after.flatMap { (path, snapshot) ->
                    before[path]?.let { readers.getValue(path).detect(it, snapshot) }.orEmpty()
                }
                val firstSeen = after.keys - before.keys
                before = after

                val dirtySince = project.service<DirtySinceStorage>().update(after, System.currentTimeMillis(), firstSeen)
                emit(NewsUpdate(NewsSnapshot(after, dirtySince), events))
            }
        } finally {
            connection.disconnect()
        }
    }

    /** 신뢰하지 않은 프로젝트에서는 Git을 실행할 수 없다. */
    private fun trustedRepositories(): List<GitRepository> =
        if (TrustedProjects.isProjectTrusted(project)) GitRepositoryManager.getInstance(project).repositories else emptyList()

    private fun readerFor(repository: GitRepository) =
        RepoReader(Path.of(repository.root.path), IdeGitRunner(project, repository.root))

    private companion object {
        /** 몰려오는 이벤트를 모으려고 기다리는 시간. */
        const val QUIET_MILLIS = 700L
    }
}

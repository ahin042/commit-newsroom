package dev.commitnews.git

import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption
import java.nio.file.Path

/**
 * 한 시점의 저장소 상태.
 *
 * @property upstream 업스트림이 가리키는 커밋. 업스트림이 없으면 null.
 * @property commits 푸시 안 한 커밋 수. 업스트림이 없으면 null.
 * @property reflog 최신 기록이 앞에 온다.
 * @property oldestChange 바뀐 파일 중 가장 먼저 수정된 것의 수정 시각(밀리초). 지운 파일뿐이라 알 수 없으면 null.
 */
data class RepoSnapshot(
    val head: String?,
    val branch: String?,
    val upstream: String?,
    val commits: Int?,
    val lines: Int,
    val clean: Boolean,
    val reflog: List<ReflogEntry>,
    val oldestChange: Long? = null,
) {
    /** 기록이 남지 않는 저장소라면 확인할 수 없으므로 커밋이 있었다고 본다. */
    fun mayHaveCommitSince(time: Long): Boolean {
        if (head == null) return false
        val fromSecond = time / 1000 * 1000
        return reflog.isEmpty() || reflog.any { it.isCommit && it.time >= fromSecond }
    }

    /**
     * [time] 이후의 커밋으로 변경이 모두 사라졌다가 지금 변경이 새로 생긴 것인지.
     * 남은 변경이 모두 그 커밋보다 나중에 수정됐으면 커밋할 때는 변경이 없었다고 본다.
     */
    fun restartedSince(time: Long): Boolean {
        val fromSecond = time / 1000 * 1000
        return reflog.any { it.isCommit && it.time >= fromSecond && (oldestChange == null || oldestChange >= it.time + 1000) }
    }
}

/** 방금 일어난 일. */
sealed interface NewsEvent {
    data class Committed(val lines: Int) : NewsEvent

    /** 업스트림이 새로 생긴 첫 푸시라면 몇 개를 보냈는지 알 수 없어 commits가 null이다. */
    data class Pushed(val commits: Int?) : NewsEvent
}

/** 저장소 하나의 값을 읽고, 이전 상태와 비교해 커밋과 푸시를 알아낸다. */
class RepoReader(private val root: Path, private val git: GitRunner, private val lineCounter: LineCounter = LineCounter()) {

    /**
     * Git을 실행할 수 없으면 null.
     *
     * @param checkCanceled 새 파일을 읽는 도중에 부른다. 예외를 던지면 거기서 멈춘다.
     */
    fun read(checkCanceled: () -> Unit = {}): RepoSnapshot? {
        val output = git.run(
            GitRead.STATUS, "--porcelain=v2", "--branch", "--ahead-behind", "-z",
            "--untracked-files=all", IGNORE_SUBMODULE_CONTENT,
        ) ?: return null
        val status = GitStatus.parse(output)

        val trackedLines = when {
            !status.hasTrackedChanges -> 0
            status.head != null -> diffLines(status.head) ?: return null
            // 첫 커밋 전에는 비교할 커밋이 없다. 스테이징한 파일은 아래에서 직접 센다.
            else -> 0
        }
        // 상한에 걸려도 직접 스테이징한 파일은 빠지지 않도록 앞에 둔다.
        val newFiles = if (status.head == null) status.tracked + status.untracked else status.untracked

        return RepoSnapshot(
            head = status.head,
            branch = status.branch,
            upstream = if (status.ahead == null) null else revision("@{upstream}"),
            commits = status.ahead,
            lines = trackedLines + lineCounter.count(newFiles.mapNotNull(::resolve), checkCanceled),
            clean = !status.hasTrackedChanges && status.untracked.isEmpty(),
            reflog = if (status.head == null) emptyList() else readReflog(),
            oldestChange = (status.tracked + status.untracked.take(lineCounter.maxFiles))
                .mapNotNull(::resolve).mapNotNull(::modifiedTime).minOrNull(),
        )
    }

    fun detect(before: RepoSnapshot, after: RepoSnapshot): List<NewsEvent> =
        listOfNotNull(detectCommit(before, after), detectPush(before, after))

    private fun detectCommit(before: RepoSnapshot, after: RepoSnapshot): NewsEvent.Committed? {
        if (after.head == null || after.head == before.head) return null
        val newEntries = after.reflog.takeWhile { it.head != before.head }
        val commits = newEntries.withIndex().filter { it.value.isCommit }
        if (commits.isEmpty()) return null

        val lines = commits.sumOf { (index, entry) ->
            val parent = after.reflog.getOrNull(index + 1)?.head
            if (parent == null) before.lines else diffLines(parent, entry.head) ?: 0
        }
        // 커밋 메시지만 고친 것은 새 소식이 아니다.
        if (lines == 0 && commits.all { it.value.isAmend }) return null
        return NewsEvent.Committed(lines)
    }

    private fun detectPush(before: RepoSnapshot, after: RepoSnapshot): NewsEvent.Pushed? {
        if (after.upstream == null || after.upstream == before.upstream || after.branch != before.branch) return null
        // 업스트림은 fetch로도 움직이므로 푸시로 움직인 것인지 기록을 확인한다.
        val action = git.run(GitRead.REFLOG, "show", "-n", "1", "--no-show-signature", "--format=%gs", "@{upstream}")
        if (action?.trim() != "update by push") return null

        val commits = before.upstream?.let { git.run(GitRead.REV_LIST, "--count", "$it..${after.upstream}") }
        return NewsEvent.Pushed(commits?.trim()?.toIntOrNull())
    }

    private fun diffLines(vararg revisions: String): Int? = git.run(
        GitRead.DIFF, "--shortstat", "--find-renames", "--no-ext-diff", "--no-textconv", "--no-color",
        IGNORE_SUBMODULE_CONTENT, *revisions, "--",
    )?.let(ShortStat::lines)

    private fun revision(name: String): String? =
        git.run(GitRead.REV_PARSE, "--verify", "--quiet", name)?.trim()?.ifEmpty { null }

    private fun readReflog(): List<ReflogEntry> = git.run(
        GitRead.REFLOG, "show", "-n", "$REFLOG_SIZE", "--no-show-signature", "--date=unix", ReflogEntry.FORMAT, "HEAD",
    )?.let(ReflogEntry::parse).orEmpty()

    private fun resolve(path: String): Path? = try {
        root.resolve(path)
    } catch (_: InvalidPathException) {
        null
    }

    private fun modifiedTime(file: Path): Long? = try {
        Files.getLastModifiedTime(file, LinkOption.NOFOLLOW_LINKS).toMillis()
    } catch (_: IOException) {
        null
    }

    private companion object {
        const val REFLOG_SIZE = 100

        /** 서브모듈 안의 변경은 서브모듈 저장소에서 센다. */
        const val IGNORE_SUBMODULE_CONTENT = "--ignore-submodules=dirty"
    }
}

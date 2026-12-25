package dev.commitnews.git

import dev.commitnews.core.NewsState

/**
 * 모든 저장소를 합친 상태.
 *
 * @property repositories 저장소 경로별 상태.
 * @property dirtySince 저장소 경로별로 커밋 안 한 변경이 처음 보인 시각(밀리초).
 */
data class NewsSnapshot(
    val repositories: Map<String, RepoSnapshot>,
    val dirtySince: Map<String, Long>,
) {
    /** 시간은 계속 흐르므로 문구를 바꿀 때마다 새로 계산한다. */
    fun stateAt(now: Long): NewsState {
        val repos = repositories.values
        val since = repositories.filterValues { !it.clean }.keys.mapNotNull { dirtySince[it] }.minOrNull()
        val pending = repos.mapNotNull { it.commits }

        return NewsState(
            lines = repos.sumOf { it.lines.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            hours = if (since == null) 0 else ((now - since) / MILLIS_PER_HOUR).coerceAtLeast(0).toInt(),
            commits = if (pending.isEmpty()) null else pending.sum(),
            clean = repos.all { it.clean },
            synced = repos.isNotEmpty() && repos.all { it.commits == 0 },
            noCommitSinceChange = since != null && repos.none { it.mayHaveCommitSince(since) },
        )
    }

    companion object {
        private const val MILLIS_PER_HOUR = 3_600_000L

        /**
         * 변경이 처음 생기면 지금 시각을 적고, 변경이 사라지면 지운다.
         * 아직 읽지 못한 저장소의 기록은 IDE를 켜는 도중일 수 있으므로 남겨 둔다.
         *
         * @param firstSeen 이번에 처음 읽은 저장소. 지켜보지 않은 동안 커밋했을 수 있어 [previous]를 그대로 믿지 않는다.
         */
        fun updateDirtySince(
            previous: Map<String, Long>,
            repositories: Map<String, RepoSnapshot>,
            now: Long,
            firstSeen: Set<String> = emptySet(),
        ): Map<String, Long> = previous.filterKeys { it !in repositories } +
            repositories.filterValues { !it.clean }.mapValues { (path, repository) ->
                val since = previous[path] ?: now
                if (path in firstSeen && repository.restartedSince(since)) minOf(repository.oldestChange ?: now, now) else since
            }
    }
}

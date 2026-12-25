package dev.commitnews.git

/**
 * `git status --porcelain=v2 --branch -z` 결과 중 필요한 것만 담는다.
 *
 * @property head 현재 커밋. 첫 커밋 전이면 null.
 * @property branch 현재 브랜치. 브랜치 위에 있지 않으면 null.
 * @property ahead 업스트림보다 앞선 커밋 수. 업스트림이 없거나 사라졌으면 null.
 */
data class GitStatus(
    val head: String?,
    val branch: String?,
    val ahead: Int?,
    val hasTrackedChanges: Boolean,
    val untracked: List<String>,
) {
    companion object {
        fun parse(output: String): GitStatus {
            var head: String? = null
            var branch: String? = null
            var ahead: Int? = null
            var hasTrackedChanges = false
            val untracked = mutableListOf<String>()

            val records = output.split('\u0000').iterator()
            while (records.hasNext()) {
                val record = records.next()
                val value = record.substringAfterLast(' ')
                when {
                    record.startsWith("# branch.oid ") -> head = value.takeIf { it != "(initial)" }
                    record.startsWith("# branch.head ") -> branch = value.takeIf { it != "(detached)" }
                    record.startsWith("# branch.ab ") ->
                        ahead = record.removePrefix("# branch.ab +").substringBefore(' ').toIntOrNull()
                    record.startsWith("1 ") || record.startsWith("u ") -> hasTrackedChanges = true
                    record.startsWith("2 ") -> {
                        hasTrackedChanges = true
                        // 이름이 바뀐 파일은 다음 칸에 원래 경로가 따로 온다.
                        if (records.hasNext()) records.next()
                    }
                    // '/'로 끝나면 안에 든 다른 Git 저장소다. 그 저장소의 변경이므로 세지 않는다.
                    record.startsWith("? ") && !record.endsWith("/") -> untracked += record.removePrefix("? ")
                }
            }
            return GitStatus(head, branch, ahead, hasTrackedChanges, untracked)
        }
    }
}

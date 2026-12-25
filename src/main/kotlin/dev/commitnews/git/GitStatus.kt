package dev.commitnews.git

/**
 * `git status --porcelain=v2 --branch -z` 결과 중 필요한 것만 담는다.
 *
 * @property head 현재 커밋. 첫 커밋 전이면 null.
 * @property branch 현재 브랜치. 브랜치 위에 있지 않으면 null.
 * @property ahead 업스트림보다 앞선 커밋 수. 업스트림이 없거나 사라졌으면 null.
 * @property tracked Git이 이미 알고 있는 파일 중 바뀐 것의 경로.
 * @property untracked 새 파일의 경로.
 */
data class GitStatus(
    val head: String?,
    val branch: String?,
    val ahead: Int?,
    val tracked: List<String>,
    val untracked: List<String>,
) {
    val hasTrackedChanges: Boolean get() = tracked.isNotEmpty()

    companion object {
        fun parse(output: String): GitStatus {
            var head: String? = null
            var branch: String? = null
            var ahead: Int? = null
            val tracked = mutableListOf<String>()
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
                    // 경로는 항상 마지막 칸이고 공백이 들어 있을 수 있어 앞 칸 수로 자른다.
                    record.startsWith("1 ") -> tracked += record.split(' ', limit = 9).last()
                    record.startsWith("u ") -> tracked += record.split(' ', limit = 11).last()
                    record.startsWith("2 ") -> {
                        tracked += record.split(' ', limit = 10).last()
                        // 이름이 바뀐 파일은 다음 칸에 원래 경로가 따로 온다.
                        if (records.hasNext()) records.next()
                    }
                    // '/'로 끝나면 안에 든 다른 Git 저장소다. 그 저장소의 변경이므로 세지 않는다.
                    record.startsWith("? ") && !record.endsWith("/") -> untracked += record.removePrefix("? ")
                }
            }
            return GitStatus(head, branch, ahead, tracked, untracked)
        }
    }
}

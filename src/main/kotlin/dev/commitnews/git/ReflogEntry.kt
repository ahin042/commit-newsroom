package dev.commitnews.git

/**
 * HEAD가 움직인 기록 한 건.
 *
 * @property time 움직인 시각(밀리초). Git은 초 단위까지만 남긴다.
 */
data class ReflogEntry(val head: String, val time: Long, val action: String) {
    /** 이 저장소에서 직접 커밋한 기록인지. pull, checkout, reset 등은 아니다. */
    val isCommit: Boolean get() = action == "commit" || action.startsWith("commit (")
    val isAmend: Boolean get() = action == "commit (amend)"

    companion object {
        const val FORMAT = "--format=%H%x09%gd%x09%gs"
        private val line = Regex("""([0-9a-f]+)\t.*@\{(\d+)}\t([^:]*).*""")

        /** 최신 기록이 맨 앞에 온다. 커밋 메시지는 읽지 않고 버린다. */
        fun parse(output: String): List<ReflogEntry> = output.lines().mapNotNull { text ->
            line.matchEntire(text)?.destructured?.let { (head, seconds, action) ->
                ReflogEntry(head, seconds.toLong() * 1000, action.trim())
            }
        }
    }
}

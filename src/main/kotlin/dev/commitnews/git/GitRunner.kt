package dev.commitnews.git

/**
 * 쓰는 Git 명령 전부. 모두 읽기 전용이다.
 *
 * @property config 명령에 `-c`로 함께 넘기는 설정.
 */
enum class GitRead(val config: List<String> = emptyList()) {
    STATUS,

    /** `git diff`는 [NO_LOCKS]만으로는 인덱스를 고쳐 쓰는 것을 막지 못한다. */
    DIFF(listOf("diff.autoRefreshIndex=false")),
    REFLOG,
    REV_PARSE,
    REV_LIST;

    companion object {
        /** 모든 명령에 넘기는 환경 변수. `git status`가 인덱스 파일을 고쳐 쓰지 않게 한다. */
        val NO_LOCKS = "GIT_OPTIONAL_LOCKS" to "0"
    }
}

/** 저장소 하나에서 Git 명령을 실행한다. 실패하면 null. */
fun interface GitRunner {
    fun run(command: GitRead, vararg arguments: String): String?
}

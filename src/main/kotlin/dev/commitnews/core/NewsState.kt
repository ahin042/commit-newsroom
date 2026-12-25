package dev.commitnews.core

/**
 * 문구를 고르고 채우는 데 쓰는 한 시점의 커밋 상태. 저장소가 여러 개면 합산한 값이다.
 *
 * @property lines 커밋 안 한 줄 수(추가+삭제). 바이너리는 세지 않는다.
 * @property hours 커밋 안 한 변경이 처음 생긴 뒤 지난 시간(내림).
 * @property commits 푸시 안 한 커밋 수. 업스트림이 하나도 없으면 null.
 * @property clean 커밋 안 한 변경이 전혀 없는지. 바이너리만 바뀌면 lines는 0이지만 clean은 false다.
 * @property synced 모든 저장소에 업스트림이 있고 푸시할 커밋이 없는지.
 * @property noCommitSinceChange 변경이 처음 생긴 뒤 커밋이 한 번도 없었는지. 일부만 커밋하면 false다.
 */
data class NewsState(
    val lines: Int = 0,
    val hours: Int = 0,
    val commits: Int? = null,
    val clean: Boolean = false,
    val synced: Boolean = false,
    val noCommitSinceChange: Boolean = false,
) {
    init {
        require(lines >= 0) { "lines는 0 이상이어야 합니다: $lines" }
        require(hours >= 0) { "hours는 0 이상이어야 합니다: $hours" }
        require(commits == null || commits >= 0) { "commits는 0 이상이어야 합니다: $commits" }
    }
}

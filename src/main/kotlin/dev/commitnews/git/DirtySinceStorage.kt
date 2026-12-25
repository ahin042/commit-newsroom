package dev.commitnews.git

import com.intellij.openapi.components.SerializablePersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.StoragePathMacros

/**
 * 커밋 안 한 변경이 처음 생긴 시각을 IDE를 껐다 켜도 기억한다.
 * 프로젝트 폴더가 아니라 IDE 설정 폴더에 저장되므로 사용자의 파일을 건드리지 않는다.
 */
@Service(Service.Level.PROJECT)
@State(name = "CommitNewsDirtySince", storages = [Storage(StoragePathMacros.PRODUCT_WORKSPACE_FILE)])
class DirtySinceStorage : SerializablePersistentStateComponent<DirtySinceStorage.Saved>(Saved()) {

    data class Saved(@JvmField val sinceByRoot: Map<String, Long> = emptyMap())

    /** 새 상태를 반영하고 갱신된 시각을 돌려준다. */
    fun update(repositories: Map<String, RepoSnapshot>, now: Long, firstSeen: Set<String>): Map<String, Long> =
        updateState { Saved(NewsSnapshot.updateDirtySince(it.sinceByRoot, repositories, now, firstSeen)) }.sinceByRoot
}

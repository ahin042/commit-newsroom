package dev.commitnews.core

/** 심한 정도 순서로 적는다. */
enum class Stage { CALM, CAUTION, WARNING, DISASTER }

/** 이 줄 수 또는 시간에 닿으면 해당 단계가 된다. */
data class Threshold(val lines: Int, val hours: Int) {
    fun isReachedBy(state: NewsState): Boolean = state.lines >= lines || state.hours >= hours
}

data class StageRules(
    val caution: Threshold = Threshold(lines = 100, hours = 1),
    val warning: Threshold = Threshold(lines = 300, hours = 3),
    val disaster: Threshold = Threshold(lines = 500, hours = 6),
) {
    /** 심한 단계부터 확인하므로 줄 수와 시간 중 더 심한 쪽이 적용된다. */
    fun judge(state: NewsState): Stage = when {
        disaster.isReachedBy(state) -> Stage.DISASTER
        warning.isReachedBy(state) -> Stage.WARNING
        caution.isReachedBy(state) -> Stage.CAUTION
        else -> Stage.CALM
    }
}

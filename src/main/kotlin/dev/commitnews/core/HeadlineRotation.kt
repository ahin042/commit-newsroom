package dev.commitnews.core

import kotlin.random.Random

/**
 * 문구를 섞어서 순환한다. 한 바퀴를 돌기 전에는 같은 문구를 다시 고르지 않고,
 * 새 바퀴의 첫 문구도 직전 문구와 겹치지 않게 한다.
 */
class HeadlineRotation(private val random: Random = Random.Default) {
    private val shown = mutableSetOf<Headline>()
    private var last: Headline? = null

    /** 지금 사실인 문구가 하나도 없으면 null. 하나뿐이면 어쩔 수 없이 그 문구를 다시 고른다. */
    fun next(headlines: List<Headline>, state: NewsState): Headline? {
        val usable = headlines.filter { it.isTrueIn(state) }
        if (usable.isEmpty()) return null

        if (shown.containsAll(usable)) shown.removeAll(usable.toSet())
        val fresh = usable.filter { it !in shown }
        val picked = (fresh - setOfNotNull(last)).ifEmpty { usable - setOfNotNull(last) }.ifEmpty { usable }.random(random)

        shown += picked
        last = picked
        return picked
    }
}

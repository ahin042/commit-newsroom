package dev.commitnews.core

import kotlin.math.ceil

/**
 * 제목 하나가 떠 있는 동안의 움직임. 폭보다 길면 잠깐 멈췄다가 왼쪽으로 밀어 끝까지 보여준다.
 *
 * @param overflow 제목이 폭을 넘는 길이. 넘지 않으면 0.
 * @param minimumMillis 짧은 제목이 떠 있는 시간. 긴 제목은 끝까지 보여줄 때까지 더 오래 떠 있다.
 * @param speed 1초에 미는 길이.
 */
class TitleTimeline(private val overflow: Float, minimumMillis: Long, private val speed: Float) {
    private val scrollEnd = if (overflow > 0) PAUSE_MILLIS + ceil(overflow / speed * 1000).toLong() else 0L

    val totalMillis: Long = if (overflow > 0) maxOf(minimumMillis, scrollEnd + PAUSE_MILLIS) else minimumMillis

    fun isMovingAt(elapsed: Long): Boolean = overflow > 0 && elapsed in PAUSE_MILLIS until scrollEnd

    fun offsetAt(elapsed: Long): Float =
        if (overflow <= 0) 0f else ((elapsed - PAUSE_MILLIS) * speed / 1000).coerceIn(0f, overflow)

    /** 움직임이 시작되거나 끝날 때까지 남은 시간. 이만큼은 타이머 없이 기다려도 된다. */
    fun restMillisAt(elapsed: Long): Long =
        (if (overflow > 0 && elapsed < PAUSE_MILLIS) PAUSE_MILLIS else totalMillis) - elapsed

    companion object {
        const val PAUSE_MILLIS = 1000L
    }
}

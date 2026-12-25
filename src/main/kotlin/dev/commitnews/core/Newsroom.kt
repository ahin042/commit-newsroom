package dev.commitnews.core

import kotlin.random.Random

/** 순서를 기다리지 않고 끼어드는 소식. [state]의 값으로 문구를 채운다. */
data class Flash(val section: Section, val state: NewsState)

/** @property breaking 순환 중인 문구가 아니라 단계 변경, 커밋, 푸시를 알리는 소식인지. */
data class Broadcast(val item: NewsItem, val stage: Stage, val breaking: Boolean)

/**
 * 다음에 내보낼 뉴스를 정한다.
 *
 * @property book 언어를 바꾸면 도중에 바꿔 끼운다.
 */
class Newsroom(var book: HeadlineBook, random: Random = Random.Default) {
    private val headlines = HeadlineRotation(random)
    private val flashes = HeadlineRotation(random)
    private var pending: Flash? = null
    private var stageOnAir: Stage? = null

    /** 아직 내보내지 못한 소식이 있으면 새 소식으로 바꾼다. */
    fun interrupt(flash: Flash) {
        pending = flash
    }

    /** 지금 나가는 뉴스를 끊고 내보낼 소식이 있는지. */
    fun hasBreaking(state: NewsState, rules: StageRules): Boolean =
        pending != null || isStageChanged(rules.judge(state))

    /** 커밋으로 단계까지 바뀌었다면 커밋 소식 하나로 함께 알린 셈으로 친다. */
    fun next(state: NewsState, rules: StageRules): Broadcast? {
        val stage = rules.judge(state)
        val stageChanged = isStageChanged(stage)
        val flash = pending.also { pending = null }
        stageOnAir = stage

        flash?.let { flashes.pick(it.section, it.state) }?.let { return Broadcast(it, stage, breaking = true) }
        return headlines.pick(Section.of(stage), state)?.let { Broadcast(it, stage, breaking = stageChanged) }
    }

    /** 처음 켰을 때는 비교할 단계가 없으므로 바뀐 것으로 보지 않는다. */
    private fun isStageChanged(stage: Stage): Boolean = stageOnAir != null && stageOnAir != stage

    private fun HeadlineRotation.pick(section: Section, state: NewsState): NewsItem? =
        next(book.headlines(section), state)?.render(state)
}

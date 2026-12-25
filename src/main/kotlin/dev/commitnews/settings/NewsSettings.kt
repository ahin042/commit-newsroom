package dev.commitnews.settings

import com.intellij.openapi.components.SerializablePersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.util.xmlb.annotations.Property
import dev.commitnews.core.StageRules
import dev.commitnews.core.Threshold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** 모든 프로젝트가 함께 쓰는 설정. */
@Service(Service.Level.APP)
@State(name = "CommitNewsSettings", storages = [Storage("commit-news.xml")])
class NewsSettings : SerializablePersistentStateComponent<NewsSettings.Options>(Options()) {

    /**
     * @property offAirDate "오늘 방송 종료"를 누른 날짜. 그날이 지나면 저절로 다시 켜진다.
     * @property languageCommandTime 마지막으로 따른 터미널 명령의 시각. 설정 화면에서 고른 언어를 옛 명령이 되돌리지 않게 한다.
     */
    data class Options(
        @Property val enabled: Boolean = true,
        @Property val width: Int = 360,
        @Property val intervalSeconds: Int = 6,
        @Property val cautionLines: Int = 100,
        @Property val cautionHours: Int = 1,
        @Property val warningLines: Int = 300,
        @Property val warningHours: Int = 3,
        @Property val disasterLines: Int = 500,
        @Property val disasterHours: Int = 6,
        @Property val animateTransition: Boolean = true,
        @Property val blinkInDisaster: Boolean = true,
        @Property val offAirDate: String? = null,
        @Property val language: LanguageChoice = LanguageChoice.SAME_AS_IDE,
        @Property val languageCommandTime: Long = 0,
    ) {
        val rules: StageRules
            get() = StageRules(
                caution = Threshold(cautionLines, cautionHours),
                warning = Threshold(warningLines, warningHours),
                disaster = Threshold(disasterLines, disasterHours),
            )

        /** 뒤 단계의 기준이 앞 단계보다 작으면 앞 단계가 나올 수 없다. */
        val areStagesInOrder: Boolean
            get() = cautionLines <= warningLines && warningLines <= disasterLines &&
                cautionHours <= warningHours && warningHours <= disasterHours

        fun isOffAirOn(date: LocalDate): Boolean = offAirDate == date.toString()

        /** 설정 파일을 직접 고쳐 엉뚱한 값이 들어와도 화면이 깨지지 않게 한다. */
        fun sanitized(): Options = copy(
            width = width.coerceIn(WIDTH_RANGE),
            intervalSeconds = intervalSeconds.coerceIn(INTERVAL_RANGE),
            cautionLines = cautionLines.coerceIn(LINES_RANGE),
            cautionHours = cautionHours.coerceIn(HOURS_RANGE),
            warningLines = warningLines.coerceIn(LINES_RANGE),
            warningHours = warningHours.coerceIn(HOURS_RANGE),
            disasterLines = disasterLines.coerceIn(LINES_RANGE),
            disasterHours = disasterHours.coerceIn(HOURS_RANGE),
        )
    }

    private val current = MutableStateFlow(Options())

    /** 지금 설정과 앞으로 바뀔 설정. */
    val options: StateFlow<Options> = current.asStateFlow()

    override fun loadState(state: Options) {
        super.loadState(state.sanitized())
        current.value = this.state
    }

    fun change(transform: (Options) -> Options) {
        current.value = updateState { transform(it).sanitized() }
    }

    companion object {
        val WIDTH_RANGE = 200..1000
        val INTERVAL_RANGE = 3..600
        val LINES_RANGE = 1..1_000_000
        val HOURS_RANGE = 1..10_000

        fun getInstance(): NewsSettings = service()
    }
}

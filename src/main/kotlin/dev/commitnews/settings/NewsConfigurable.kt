package dev.commitnews.settings

import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.Cell
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.RightGap
import com.intellij.ui.dsl.builder.Row
import com.intellij.ui.dsl.builder.bindIntValue
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.selected
import com.intellij.ui.dsl.listCellRenderer.textListCellRenderer
import com.intellij.ui.components.JBCheckBox
import dev.commitnews.CommitNewsBundle.message
import dev.commitnews.settings.NewsSettings.Options
import java.time.LocalDate

/** 설정 > 도구에 나오는 화면. */
class NewsConfigurable : BoundConfigurable(message("plugin.name")) {
    private val settings = NewsSettings.getInstance()

    /** 화면의 값을 여기에 모았다가 [apply]에서 한 번에 저장한다. */
    private var draft = settings.options.value

    override fun createPanel(): DialogPanel = panel {
        lateinit var enabled: Cell<JBCheckBox>
        row {
            enabled = checkBox(message("settings.enabled")).bind({ it.enabled }) { copy(enabled = it) }
        }
        indent {
            row {
                checkBox(message("settings.off.air"))
                    .comment(message("settings.off.air.comment"))
                    .bind({ it.isOffAirOn(LocalDate.now()) }) { copy(offAirDate = if (it) LocalDate.now().toString() else null) }
            }
            row(message("settings.language")) {
                comboBox(LanguageChoice.entries, textListCellRenderer { it?.displayName })
                    .bindItem({ settings.options.value.language }, { draft = draft.copy(language = it ?: LanguageChoice.SAME_AS_IDE) })
            }
            row(message("settings.width")) {
                number(NewsSettings.WIDTH_RANGE, step = 10, message("settings.width.unit"), { it.width }) { copy(width = it) }
            }
            row(message("settings.interval")) {
                number(NewsSettings.INTERVAL_RANGE, step = 1, message("settings.interval.unit"), { it.intervalSeconds }) {
                    copy(intervalSeconds = it)
                }
            }
            row {
                checkBox(message("settings.animate")).bind({ it.animateTransition }) { copy(animateTransition = it) }
            }
            row {
                checkBox(message("settings.blink")).bind({ it.blinkInDisaster }) { copy(blinkInDisaster = it) }
            }
            group(message("settings.stages")) {
                row { comment(message("settings.stages.comment")) }
                stage("settings.stage.caution", { it.cautionLines }, { copy(cautionLines = it) }, { it.cautionHours }, { copy(cautionHours = it) })
                stage("settings.stage.warning", { it.warningLines }, { copy(warningLines = it) }, { it.warningHours }, { copy(warningHours = it) })
                stage("settings.stage.disaster", { it.disasterLines }, { copy(disasterLines = it) }, { it.disasterHours }, { copy(disasterHours = it) })
            }
        }.enabledIf(enabled.selected)
    }

    override fun apply() {
        draft = settings.options.value
        super.apply()
        if (!draft.areStagesInOrder) throw ConfigurationException(message("settings.stages.error"))
        settings.change { draft }
    }

    private fun Panel.stage(
        key: String,
        lines: (Options) -> Int,
        setLines: Options.(Int) -> Options,
        hours: (Options) -> Int,
        setHours: Options.(Int) -> Options,
    ) = row(message(key)) {
        number(NewsSettings.LINES_RANGE, step = 50, message("settings.stage.lines"), lines, setLines)
        number(NewsSettings.HOURS_RANGE, step = 1, message("settings.stage.hours"), hours, setHours)
    }

    private fun Row.number(range: IntRange, step: Int, unit: String, get: (Options) -> Int, set: Options.(Int) -> Options) {
        spinner(range, step)
            .bindIntValue({ get(settings.options.value) }, { draft = draft.set(it) })
            .gap(RightGap.SMALL)
        label(unit)
    }

    private fun Cell<JBCheckBox>.bind(get: (Options) -> Boolean, set: Options.(Boolean) -> Options): Cell<JBCheckBox> =
        bindSelected({ get(settings.options.value) }, { draft = draft.set(it) })
}

package dev.commitnews.ui

import com.intellij.ide.DataManager
import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.actionSystem.Separator
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.application.ApplicationActivationListener
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.asContextElement
import com.intellij.openapi.components.service
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.wm.CustomStatusBarWidget
import com.intellij.openapi.wm.IdeFrame
import com.intellij.util.ui.JBUI
import dev.commitnews.CommitNewsBundle
import dev.commitnews.core.Broadcast
import dev.commitnews.core.BundledHeadlines
import dev.commitnews.core.Newsroom
import dev.commitnews.core.Stage
import dev.commitnews.core.TitleTimeline
import dev.commitnews.git.GitNewsService
import dev.commitnews.git.NewsSnapshot
import dev.commitnews.settings.LanguageCommand
import dev.commitnews.settings.NewsConfigurable
import dev.commitnews.settings.NewsSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.AWTEvent
import java.awt.Point
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.time.LocalDate
import javax.swing.JComponent
import javax.swing.SwingUtilities

/**
 * 상태바에 뉴스 자막을 내보낸다.
 *
 * 구독, 타이머, 애니메이션이 모두 [job] 아래에서 돌기 때문에 위젯이 사라지거나
 * 프로젝트가 닫히면 한꺼번에 멈춘다.
 */
class NewsWidget(
    private val project: Project,
    scope: CoroutineScope,
    private val languageCommand: LanguageCommand = LanguageCommand(),
) : CustomStatusBarWidget {
    private val settings = NewsSettings.getInstance()
    private val newsroom = Newsroom(currentBook())
    private val view = TickerView()

    private val snapshot = MutableStateFlow<NewsSnapshot?>(null)
    private val stageOnAir = MutableStateFlow<Stage?>(null)
    private val hovered = MutableStateFlow(false)
    private val windowActive = MutableStateFlow(ApplicationManager.getApplication().isActive)

    /** 끼어들 소식이 있는지 다시 확인해야 할 때마다 올린다. */
    private val revision = MutableStateFlow(0)
    private val skips = Channel<Unit>(Channel.CONFLATED)

    /** 창이 비활성 상태이거나 마우스를 올려 두면 멈춘다. */
    private val running: Flow<Boolean> = combine(windowActive, hovered) { active, hover -> active && !hover }

    init {
        view.isVisible = false
        view.addMouseListener(HoverAndClick())
    }

    private val job = scope.launch(Dispatchers.EDT + ModalityState.any().asContextElement()) { run() }

    override fun ID(): String = ID
    override fun getComponent(): JComponent = view
    override fun dispose() = job.cancel()

    private suspend fun run() {
        val subscriptions = Disposer.newDisposable(ID)
        try {
            // 상태바가 위젯보다 먼저 우클릭을 가로채 기본 메뉴를 띄우므로 그보다 앞에서 받는다.
            IdeEventQueue.getInstance().addPreprocessor(::handleRightClick, subscriptions)
            val connection = ApplicationManager.getApplication().messageBus.connect(subscriptions)
            connection.subscribe(ApplicationActivationListener.TOPIC, object : ApplicationActivationListener {
                override fun applicationActivated(ideFrame: IdeFrame) {
                    windowActive.value = true
                }

                override fun applicationDeactivated(ideFrame: IdeFrame) {
                    windowActive.value = false
                }
            })
            coroutineScope {
                launch {
                    settings.options.collect {
                        view.baseWidth = it.width
                        revision.update { count -> count + 1 }
                    }
                }
                launch {
                    settings.options.map { currentBook() }.distinctUntilChanged().collect { book ->
                        if (newsroom.book === book) return@collect
                        newsroom.book = book
                        // 이전 언어로 된 제목이 남지 않게 바로 다음 뉴스로 넘긴다.
                        skips.trySend(Unit)
                    }
                }
                launch { blink() }
                settings.options.map { it.enabled to it.offAirDate }.distinctUntilChanged().collectLatest { (enabled, _) ->
                    if (!enabled) return@collectLatest
                    // 컴퓨터가 잠들었다 깨도 날짜를 놓치지 않도록 1분마다 확인한다.
                    while (settings.options.value.isOffAirOn(LocalDate.now())) delay(60_000)
                    broadcastWhileGitIsAvailable()
                }
            }
        } finally {
            Disposer.dispose(subscriptions)
        }
    }

    private suspend fun broadcastWhileGitIsAvailable() = try {
        coroutineScope {
            launch { followLanguageCommand() }
            launch {
                project.service<GitNewsService>().updates.withIndex().collect { (index, update) ->
                    // 처음 받는 것은 이미 지나간 소식일 수 있어 끼어들지 않는다.
                    if (index > 0) update.flashAt(System.currentTimeMillis())?.let(newsroom::interrupt)
                    snapshot.value = update.snapshot.takeIf { it.repositories.isNotEmpty() }
                    revision.update { it + 1 }
                }
            }
            snapshot.map { it != null }.distinctUntilChanged().collectLatest { available ->
                view.isVisible = available
                if (available) broadcast() else stageOnAir.value = null
            }
        }
    } finally {
        view.isVisible = false
        hovered.value = false
        stageOnAir.value = null
        snapshot.value = null
    }

    private suspend fun followLanguageCommand() {
        while (true) {
            val handled = settings.options.value.languageCommandTime
            withContext(Dispatchers.IO) { languageCommand.read(handled) }?.let { request ->
                settings.change { it.copy(language = request.language, languageCommandTime = request.time) }
            }
            delay(COMMAND_CHECK_MILLIS)
        }
    }

    private fun currentBook() = BundledHeadlines.book(settings.options.value.language.language)

    private suspend fun broadcast() {
        // 자막이 꺼져 있는 동안 쌓인 넘기기 요청은 버린다.
        skips.tryReceive()
        // 첫 제목은 교체가 아니므로 창이 비활성 상태여도 바로 보여준다.
        var immediately = true
        while (true) {
            if (!immediately) running.first { it }
            immediately = false

            val next = nextBroadcast()
            if (next == null) {
                delay(RETRY_MILLIS)
                continue
            }
            stageOnAir.value = next.stage
            coroutineScope {
                val airing = launch { air(next) }
                launch {
                    combine(running, revision) { canChange, _ -> canChange }.first { it && hasBreaking() }
                    airing.cancel()
                }
                launch {
                    skips.receive()
                    immediately = true
                    airing.cancel()
                }
                airing.join()
                coroutineContext.cancelChildren()
            }
        }
    }

    private fun nextBroadcast(): Broadcast? =
        snapshot.value?.let { newsroom.next(it.stateAt(System.currentTimeMillis()), settings.options.value.rules) }

    private fun hasBreaking(): Boolean =
        snapshot.value?.let { newsroom.hasBreaking(it.stateAt(System.currentTimeMillis()), settings.options.value.rules) } == true

    private suspend fun air(broadcast: Broadcast) {
        val options = settings.options.value
        view.show(broadcast.item)
        try {
            if (options.animateTransition) slideUp()
        } finally {
            view.progress = 1f
        }

        val timeline = TitleTimeline(
            overflow = view.overflow,
            minimumMillis = if (broadcast.breaking) BREAKING_MILLIS else options.intervalSeconds * 1000L,
            speed = JBUI.scale(SCROLL_SPEED).toFloat(),
        )
        var elapsed = 0L
        while (elapsed < timeline.totalMillis) {
            running.first { it }
            val started = System.nanoTime()
            if (timeline.isMovingAt(elapsed)) delay(FRAME_MILLIS)
            else withTimeoutOrNull(timeline.restMillisAt(elapsed)) { running.first { !it } }
            elapsed += (System.nanoTime() - started) / 1_000_000
            view.offset = timeline.offsetAt(elapsed)
        }
    }

    private suspend fun slideUp() {
        val started = System.nanoTime()
        while (true) {
            val passed = (System.nanoTime() - started) / 1_000_000f / SLIDE_MILLIS
            if (passed >= 1f) return
            // 끝으로 갈수록 느려진다.
            view.progress = 1 - (1 - passed) * (1 - passed)
            delay(FRAME_MILLIS)
        }
    }

    private suspend fun blink() =
        combine(stageOnAir, windowActive, settings.options) { stage, active, options ->
            stage == Stage.DISASTER && active && options.blinkInDisaster
        }.distinctUntilChanged().collectLatest { blinking ->
            try {
                while (blinking) {
                    delay(BLINK_MILLIS)
                    view.dimmed = !view.dimmed
                }
            } finally {
                view.dimmed = false
            }
        }

    private fun openCommitWindow(event: MouseEvent) {
        val action = ActionManager.getInstance().getAction(IdeActions.ACTION_CHECKIN_PROJECT) ?: return
        val context = DataManager.getInstance().getDataContext(view)
        ActionUtil.performAction(
            action,
            AnActionEvent.createEvent(action, context, null, ActionPlaces.STATUS_BAR_PLACE, ActionUiKind.NONE, event),
        )
    }

    private fun handleRightClick(event: AWTEvent): Boolean {
        if (event !is MouseEvent || !event.isPopupTrigger || event.isConsumed || !view.isShowing) return false
        if (SwingUtilities.getDeepestComponentAt(event.component, event.x, event.y) !== view) return false

        val point = SwingUtilities.convertPoint(event.component, event.point, view)
        event.consume()
        ApplicationManager.getApplication().invokeLater({ showMenu(point) }, ModalityState.any())
        return true
    }

    private fun showMenu(point: Point) {
        val group = DefaultActionGroup(
            DumbAwareAction.create(CommitNewsBundle.message("menu.next")) { skips.trySend(Unit) },
            DumbAwareAction.create(CommitNewsBundle.message("menu.off.air")) {
                settings.change { it.copy(offAirDate = LocalDate.now().toString()) }
            },
            Separator.getInstance(),
            DumbAwareAction.create(CommitNewsBundle.message("menu.settings")) {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, NewsConfigurable::class.java)
            },
        )
        ActionManager.getInstance().createActionPopupMenu(ActionPlaces.STATUS_BAR_PLACE, group).component.show(view, point.x, point.y)
    }

    private inner class HoverAndClick : MouseAdapter() {
        override fun mouseEntered(event: MouseEvent) {
            hovered.value = true
        }

        override fun mouseExited(event: MouseEvent) {
            hovered.value = false
        }

        override fun mouseClicked(event: MouseEvent) {
            if (SwingUtilities.isLeftMouseButton(event) && !event.isPopupTrigger) openCommitWindow(event)
        }
    }

    companion object {
        /** plugin.xml에 적은 id와 같아야 한다. */
        const val ID = "dev.commitnews.ticker"

        private const val FRAME_MILLIS = 16L
        private const val SLIDE_MILLIS = 300
        private const val BREAKING_MILLIS = 10_000L
        private const val BLINK_MILLIS = 900L
        private const val RETRY_MILLIS = 1_000L
        private const val COMMAND_CHECK_MILLIS = 1_000L

        /** 긴 제목을 1초에 미는 길이(px). */
        private const val SCROLL_SPEED = 40
    }
}

package dev.commitnews.ui

import com.intellij.openapi.application.ApplicationActivationListener
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.wm.IdeFrame
import com.intellij.testFramework.PlatformTestUtil
import dev.commitnews.core.BundledHeadlines
import dev.commitnews.core.Language
import dev.commitnews.core.NewsItem
import dev.commitnews.core.Section
import dev.commitnews.git.GitIdeTestCase
import dev.commitnews.git.GitNewsService
import dev.commitnews.settings.LanguageChoice
import dev.commitnews.settings.LanguageCommand
import dev.commitnews.settings.NewsSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import java.awt.event.MouseEvent
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.time.LocalDate

/** 테스트용 IDE에서 진짜 저장소를 바꿔 가며 화면에 나오는 뉴스를 확인한다. */
class NewsWidgetTest : GitIdeTestCase() {
    private val scope = CoroutineScope(SupervisorJob())
    private lateinit var widget: NewsWidget
    private val commandFile get() = root.resolveSibling("${root.fileName}-language")
    private val view get() = widget.component as TickerView

    override fun setUp() {
        super.setUp()
        NewsSettings.getInstance().change { NewsSettings.Options(intervalSeconds = 3, language = LanguageChoice.KOREAN) }
        initRepository()
        registerRepository()
        widget = NewsWidget(project, scope, LanguageCommand(commandFile))
        Disposer.register(testRootDisposable, widget)
    }

    override fun tearDown() {
        try {
            scope.cancel()
            Files.deleteIfExists(commandFile)
            NewsSettings.getInstance().change { NewsSettings.Options() }
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    private fun waitForNews() = waitUntil("첫 뉴스") { view.isVisible && view.item != null }

    private fun isFrom(section: Section, item: NewsItem?) = item != null && BundledHeadlines.book(Language.KOREAN).headlines(section).any {
        it.label == item.label && it.template.replace(Regex("""\{\w+}"""), "0") == item.title.replace(Regex("""\d+(?=(줄|시간|개))"""), "0")
    }

    private fun mouse(id: Int) = view.dispatchEvent(MouseEvent(view, id, System.currentTimeMillis(), 0, 5, 5, 0, false))

    fun `test 뉴스를 계속 바꾸고 커밋하면 끼어든다`() {
        waitForNews()
        val first = view.item
        assertTrue("$first", isFrom(Section.CALM, first))
        waitUntil("다음 뉴스") { view.item != first }

        Files.writeString(root.resolve("a.txt"), "줄\n".repeat(400))
        refresh()
        waitUntil("경고 단계") { isFrom(Section.WARNING, view.item) }

        commitAll()
        refresh()
        waitUntil("커밋 소식") { isFrom(Section.COMMITTED, view.item) }
    }

    fun `test 마우스를 올리면 멈추고 내리면 다시 바뀐다`() {
        waitForNews()
        mouse(MouseEvent.MOUSE_ENTERED)
        val held = view.item
        val until = System.currentTimeMillis() + 4_500
        waitUntil("4.5초") { System.currentTimeMillis() > until }
        assertEquals(held, view.item)

        mouse(MouseEvent.MOUSE_EXITED)
        waitUntil("다시 바뀜") { view.item != held }
    }

    // 테스트용 IDE에는 창이 없어서 아무 일도 하지 않는 창을 대신 넘긴다.
    private val frame =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(IdeFrame::class.java)) { _, _, _ -> null } as IdeFrame
    private val activation
        get() = ApplicationManager.getApplication().messageBus.syncPublisher(ApplicationActivationListener.TOPIC)

    fun `test 창이 비활성 상태로 시작해도 첫 제목은 나온다`() {
        // 위젯이 창 상태를 구독한 뒤, 첫 제목이 나오기 전에 비활성으로 만든다.
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        assertNull(view.item)
        activation.applicationDeactivated(frame)
        waitForNews()
    }

    fun `test 창이 비활성 상태면 멈추고 돌아오면 다시 바뀐다`() {
        waitForNews()
        activation.applicationDeactivated(frame)
        val held = view.item
        val until = System.currentTimeMillis() + 4_500
        waitUntil("4.5초") { System.currentTimeMillis() > until }
        assertEquals(held, view.item)

        activation.applicationActivated(frame)
        waitUntil("다시 바뀜") { view.item != held }
    }

    fun `test 언어를 바꾸면 마우스를 올려 두었어도 바로 바뀐다`() {
        waitForNews()
        mouse(MouseEvent.MOUSE_ENTERED)
        val hangul = Regex("[가-힣]")
        assertTrue(hangul.containsMatchIn(view.item!!.title))

        NewsSettings.getInstance().change { it.copy(language = LanguageChoice.ENGLISH) }
        waitUntil("영어 뉴스") { !hangul.containsMatchIn(view.item!!.title) }
    }

    fun `test 언어를 터미널 명령으로 바꿔도 바로 바뀐다`() {
        waitForNews()
        Files.writeString(commandFile, "english\n")
        waitUntil("영어 뉴스") { !Regex("[가-힣]").containsMatchIn(view.item!!.title) }

        // 이미 따른 명령이 나중에 설정에서 고른 언어를 되돌리면 안 된다.
        NewsSettings.getInstance().change { it.copy(language = LanguageChoice.KOREAN) }
        val until = System.currentTimeMillis() + 2_500
        waitUntil("2.5초") { System.currentTimeMillis() > until }
        assertEquals(LanguageChoice.KOREAN, NewsSettings.getInstance().options.value.language)
    }

    fun `test 오늘 방송을 끝내면 숨고 되돌리면 다시 나온다`() {
        waitForNews()
        NewsSettings.getInstance().change { it.copy(offAirDate = LocalDate.now().toString()) }
        waitUntil("방송 종료") { !view.isVisible }
        waitUntil("수집 중단") { project.service<GitNewsService>().updates.replayCache.isEmpty() }

        NewsSettings.getInstance().change { it.copy(offAirDate = null) }
        waitForNews()
    }

    fun `test 위젯을 없애면 타이머와 구독이 모두 끝난다`() {
        waitForNews()
        assertEquals(1, scope.coroutineContext.job.children.count { it.isActive })

        Disposer.dispose(widget)

        waitUntil("작업 종료") { scope.coroutineContext.job.children.none() }
        waitUntil("수집 중단") { project.service<GitNewsService>().updates.replayCache.isEmpty() }
        assertFalse(view.isVisible)
    }
}

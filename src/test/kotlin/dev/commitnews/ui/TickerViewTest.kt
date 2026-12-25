package dev.commitnews.ui

import com.intellij.testFramework.LightPlatformTestCase
import com.intellij.util.ui.ImageUtil
import com.intellij.util.ui.JBUI
import dev.commitnews.core.NewsItem
import java.awt.image.BufferedImage

class TickerViewTest : LightPlatformTestCase() {
    private val short = NewsItem("속보", "짧은 제목")
    private val long = NewsItem("날씨", "아주 긴 제목 ".repeat(20))

    private fun view() = TickerView().apply {
        baseWidth = 360
        setSize(preferredSize)
    }

    private fun TickerView.paintToImage(): BufferedImage =
        ImageUtil.createImage(width, height, BufferedImage.TYPE_INT_ARGB).also { image ->
            image.createGraphics().let { paint(it); it.dispose() }
        }

    fun `test 제목 길이가 달라도 크기가 같다`() {
        val view = view()
        val empty = view.preferredSize
        view.show(short)
        assertEquals(empty, view.preferredSize)
        view.show(long)
        assertEquals(empty, view.preferredSize)
        assertEquals(JBUI.scale(360), empty.width)
        assertEquals(empty.width, view.minimumSize.width)
        assertEquals(empty.width, view.maximumSize.width)
    }

    fun `test 폭을 넘는 제목만 밀어야 한다`() {
        val view = view()
        view.show(short)
        assertEquals(0f, view.overflow)
        view.show(long)
        assertTrue(view.overflow > 0)
    }

    fun `test 딱지는 배경 없이 외곽선만 있고 깜빡일 때 흐려진다`() {
        val view = view()
        view.show(NewsItem("속보", "제목"))
        view.progress = 1f
        fun alphaAt(x: Int) = view.paintToImage().getRGB(x, view.height / 2) ushr 24

        val outline = alphaAt(0)
        assertTrue("$outline", outline > 200)
        assertEquals("딱지 안쪽 여백", 0, alphaAt(JBUI.scale(3)))

        view.dimmed = true
        assertTrue(alphaAt(0) in 1 until outline)
    }

    fun `test 전체 제목을 툴팁으로 보여준다`() {
        val view = view()
        view.show(long)
        assertEquals("[날씨] ${long.title}", view.toolTipText)
    }
}

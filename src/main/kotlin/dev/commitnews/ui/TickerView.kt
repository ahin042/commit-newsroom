package dev.commitnews.ui

import com.intellij.ui.JBColor
import com.intellij.util.ui.GraphicsUtil
import com.intellij.util.ui.JBUI
import dev.commitnews.core.NewsItem
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Dimension
import java.awt.FontMetrics
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import javax.accessibility.AccessibleContext
import javax.accessibility.AccessibleRole
import javax.swing.JComponent
import kotlin.reflect.KProperty

/** 딱지와 제목을 그리기만 한다. 언제 바꾸고 움직일지는 [NewsWidget]이 정한다. */
class TickerView : JComponent() {
    var item: NewsItem? = null
        private set
    private var previous: NewsItem? = null

    /** 새 제목이 올라온 정도. 0이면 이전 제목만, 1이면 새 제목만 보인다. */
    var progress by Repainting(1f)

    /** 긴 제목을 왼쪽으로 민 길이. */
    var offset by Repainting(0f)

    /** 깜빡일 때 딱지를 흐리게 그릴지. */
    var dimmed by Repainting(false)

    /** 제목 길이와 상관없이 항상 같은 폭을 쓴다. */
    var baseWidth: Int = 0
        set(value) {
            if (field == value) return
            field = value
            revalidate()
            repaint()
        }

    /** 제목이 보이는 폭을 넘는 길이. 넘지 않으면 0. */
    val overflow: Float
        get() {
            val shown = item ?: return 0f
            val metrics = getFontMetrics(statusBarFont())
            return (metrics.stringWidth(shown.title) - (preferredSize.width - titleX(shown, metrics))).coerceAtLeast(0).toFloat()
        }

    init {
        border = JBUI.Borders.empty()
    }

    fun show(next: NewsItem) {
        previous = item
        item = next
        offset = 0f
        progress = 0f
        toolTipText = "[${next.label}] ${next.title}"
    }

    override fun getPreferredSize(): Dimension {
        val metrics = getFontMetrics(statusBarFont())
        return Dimension(JBUI.scale(baseWidth), badgeHeight(metrics) + 2 * JBUI.scale(2))
    }

    override fun getMinimumSize(): Dimension = preferredSize
    override fun getMaximumSize(): Dimension = Dimension(preferredSize.width, Int.MAX_VALUE)

    override fun paintComponent(graphics: Graphics) {
        val g = graphics.create() as Graphics2D
        try {
            GraphicsUtil.setupAAPainting(g)
            GraphicsUtil.setupAntialiasing(g)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.font = statusBarFont()
            if (progress < 1f) previous?.let { paintItem(g, it, y = -progress * height, titleOffset = previousOffset(it)) }
            item?.let { paintItem(g, it, y = (1 - progress) * height, titleOffset = offset) }
        } finally {
            g.dispose()
        }
    }

    /** 밀려 나가는 긴 제목은 끝까지 민 모습 그대로 나간다. */
    private fun previousOffset(shown: NewsItem): Float {
        val metrics = getFontMetrics(statusBarFont())
        return (metrics.stringWidth(shown.title) - (width - titleX(shown, metrics))).coerceAtLeast(0).toFloat()
    }

    private fun paintItem(g: Graphics2D, shown: NewsItem, y: Float, titleOffset: Float) {
        val metrics = g.fontMetrics
        val badgeHeight = badgeHeight(metrics)
        // 멈춰 있을 때는 글자와 선이 픽셀에 딱 맞아야 또렷하다.
        val badgeY = y + (height - badgeHeight) / 2
        val baseline = y + (height - metrics.height) / 2 + metrics.ascent
        val arc = JBUI.scale(4).toFloat()

        val line = JBUI.scale(1).toFloat()
        val badgeGraphics = g.create() as Graphics2D
        if (dimmed) badgeGraphics.composite = AlphaComposite.SrcOver.derive(DIMMED_ALPHA)
        badgeGraphics.color = OUTLINE
        badgeGraphics.stroke = BasicStroke(line)
        // 선이 잘리지 않도록 굵기의 절반만큼 안쪽에 그린다.
        badgeGraphics.draw(
            RoundRectangle2D.Float(line / 2, badgeY + line / 2, badgeWidth(shown, metrics) - line, badgeHeight - line, arc, arc),
        )
        badgeGraphics.color = JBUI.CurrentTheme.StatusBar.Widget.FOREGROUND
        badgeGraphics.drawString(shown.label, JBUI.scale(BADGE_PADDING).toFloat(), baseline)
        badgeGraphics.dispose()

        val titleX = titleX(shown, metrics)
        val titleGraphics = g.create() as Graphics2D
        titleGraphics.clipRect(titleX, 0, width - titleX, height)
        titleGraphics.color = JBUI.CurrentTheme.StatusBar.Widget.FOREGROUND
        titleGraphics.drawString(shown.title, titleX - titleOffset, baseline)
        titleGraphics.dispose()
    }

    private fun statusBarFont() = JBUI.CurrentTheme.StatusBar.font()
    private fun badgeHeight(metrics: FontMetrics) = metrics.height + JBUI.scale(2)
    private fun badgeWidth(shown: NewsItem, metrics: FontMetrics) = metrics.stringWidth(shown.label) + 2 * JBUI.scale(BADGE_PADDING)
    private fun titleX(shown: NewsItem, metrics: FontMetrics) = badgeWidth(shown, metrics) + JBUI.scale(TITLE_GAP)

    override fun getAccessibleContext(): AccessibleContext {
        if (accessibleContext == null) {
            accessibleContext = object : AccessibleJComponent() {
                override fun getAccessibleRole(): AccessibleRole = AccessibleRole.LABEL
                override fun getAccessibleName(): String? = toolTipText
            }
        }
        return accessibleContext
    }

    private class Repainting<T>(private var value: T) {
        operator fun getValue(view: TickerView, property: KProperty<*>): T = value
        operator fun setValue(view: TickerView, property: KProperty<*>, next: T) {
            if (value == next) return
            value = next
            view.repaint()
        }
    }

    private companion object {
        const val BADGE_PADDING = 5
        const val TITLE_GAP = 6

        /** 깜빡일 때 딱지가 흐려지는 정도. */
        const val DIMMED_ALPHA = 0.35f

        val OUTLINE = JBColor(0x8C8F96, 0x868A91)
    }
}

package dev.commitnews.settings

import com.intellij.openapi.options.Configurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.ui.ComboBox
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.JBIntSpinner
import com.intellij.ui.components.JBCheckBox
import com.intellij.util.ui.UIUtil
import dev.commitnews.CommitNewsBundle.message
import java.time.LocalDate
import javax.swing.JComponent

class NewsConfigurableTest : BasePlatformTestCase() {
    private val settings get() = NewsSettings.getInstance()
    private lateinit var configurable: NewsConfigurable
    private lateinit var component: JComponent

    override fun setUp() {
        super.setUp()
        settings.change { NewsSettings.Options() }
        open()
    }

    override fun tearDown() {
        try {
            configurable.disposeUIResources()
            settings.change { NewsSettings.Options() }
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    private fun open() {
        configurable = NewsConfigurable()
        component = configurable.createComponent()
        configurable.reset()
    }

    private val numbers get() = UIUtil.findComponentsOfType(component, JBIntSpinner::class.java)

    private val language get() = UIUtil.findComponentsOfType(component, ComboBox::class.java).single()

    private fun checkBox(key: String) =
        UIUtil.findComponentsOfType(component, JBCheckBox::class.java).single { it.text == message(key) }

    fun `test 도구 설정에 등록되어 있다`() {
        val page = Configurable.APPLICATION_CONFIGURABLE.extensionList.single { it.id == "dev.commitnews.settings" }

        assertEquals("tools", page.parentId)
        assertEquals(message("plugin.name"), page.getDisplayName())
        assertInstanceOf(page.createConfigurable(), NewsConfigurable::class.java)
    }

    fun `test 처음에는 저장된 값을 보여주고 바뀐 것이 없다`() {
        assertEquals(listOf(360, 6, 100, 1, 300, 3, 500, 6), numbers.map { it.number })
        assertTrue(checkBox("settings.enabled").isSelected)
        assertFalse(checkBox("settings.off.air").isSelected)
        assertEquals(LanguageChoice.SAME_AS_IDE, language.selectedItem)
        assertFalse(configurable.isModified)
    }

    fun `test 모든 값을 바꿔 저장한다`() {
        listOf(500, 10, 50, 2, 200, 4, 800, 8).zip(numbers) { value, spinner -> spinner.number = value }
        language.selectedItem = LanguageChoice.ENGLISH
        checkBox("settings.animate").isSelected = false
        checkBox("settings.blink").isSelected = false
        checkBox("settings.enabled").isSelected = false
        assertTrue(configurable.isModified)
        assertEquals("적용 전에는 저장하지 않는다", NewsSettings.Options(), settings.options.value)

        configurable.apply()

        assertEquals(
            NewsSettings.Options(
                enabled = false, width = 500, intervalSeconds = 10,
                cautionLines = 50, cautionHours = 2, warningLines = 200, warningHours = 4, disasterLines = 800, disasterHours = 8,
                animateTransition = false, blinkInDisaster = false, language = LanguageChoice.ENGLISH,
            ),
            settings.options.value,
        )
        assertFalse(configurable.isModified)
    }

    fun `test 단계 순서가 뒤집히면 저장하지 않고 알린다`() {
        numbers[2].number = 400

        assertThrows(ConfigurationException::class.java, message("settings.stages.error")) { configurable.apply() }

        assertEquals(NewsSettings.Options(), settings.options.value)
        assertTrue(configurable.isModified)
    }

    fun `test 오늘 방송 종료를 되돌릴 수 있다`() {
        settings.change { it.copy(offAirDate = LocalDate.now().toString()) }
        configurable.reset()
        assertTrue(checkBox("settings.off.air").isSelected)

        checkBox("settings.off.air").isSelected = false
        configurable.apply()

        assertNull(settings.options.value.offAirDate)
    }
}

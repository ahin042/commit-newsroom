package dev.commitnews.settings

import com.intellij.util.xmlb.XmlSerializer
import dev.commitnews.core.StageRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NewsSettingsTest {
    @Test
    fun `기본값은 요청한 값과 같다`() {
        val options = NewsSettings.Options()

        assertEquals(360, options.width)
        assertEquals(6, options.intervalSeconds)
        assertEquals(StageRules(), options.rules)
    }

    @Test
    fun `바꾼 값을 알리고 저장했다가 그대로 읽는다`() {
        val settings = NewsSettings()
        settings.change { it.copy(width = 500, disasterHours = 9, blinkInDisaster = false, offAirDate = "2026-12-26", language = LanguageChoice.ENGLISH) }
        assertEquals(500, settings.options.value.width)

        val restored = NewsSettings()
        restored.loadState(XmlSerializer.deserialize(XmlSerializer.serialize(settings.state), NewsSettings.Options::class.java))

        assertEquals(settings.options.value, restored.options.value)
    }

    @Test
    fun `엉뚱한 값은 쓸 수 있는 범위로 고친다`() {
        val settings = NewsSettings()
        settings.loadState(NewsSettings.Options(width = -5, intervalSeconds = 0, cautionLines = 0))

        assertEquals(NewsSettings.WIDTH_RANGE.first, settings.options.value.width)
        assertEquals(NewsSettings.INTERVAL_RANGE.first, settings.options.value.intervalSeconds)
        assertEquals(1, settings.options.value.cautionLines)
    }

    @Test
    fun `방송 종료는 그날 하루만 적용된다`() {
        val options = NewsSettings.Options(offAirDate = "2026-12-26")

        assertTrue(options.isOffAirOn(LocalDate.of(2026, 12, 26)))
        assertFalse(options.isOffAirOn(LocalDate.of(2026, 12, 27)))
        assertFalse(NewsSettings.Options().isOffAirOn(LocalDate.of(2026, 12, 26)))
    }
}

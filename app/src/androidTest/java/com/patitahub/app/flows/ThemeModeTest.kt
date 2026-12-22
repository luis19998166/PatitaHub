package com.patitahub.app.flows

import android.content.res.Configuration
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.patitahub.app.MainActivity
import com.patitahub.app.core.theme.SharedThemeRepository
import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.ui.theme.AppColor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Selector de apariencia (D-038, D-039): el sistema y las preferencias quedan con lo elegido, y "Automática" vuelve atrás. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class ThemeModeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun Configuration.night() = uiMode and Configuration.UI_MODE_NIGHT_MASK

    @Test
    fun la_apariencia_elegida_se_aplica_y_se_recuerda() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun choose(mode: ThemeMode): Int {
                scenario.onActivity { it.themeRepository.setMode(mode) }
                Thread.sleep(1_500) // el sistema recrea la pantalla
                instrumentation.waitForIdleSync()
                assertEquals(mode, SharedThemeRepository(instrumentation.targetContext).mode.value)
                var night = 0
                scenario.onActivity { night = it.resources.configuration.night() }
                return night
            }
            val phone = choose(ThemeMode.SYSTEM)
            try {
                assertEquals(Configuration.UI_MODE_NIGHT_YES, choose(ThemeMode.DARK))
                assertEquals(Configuration.UI_MODE_NIGHT_NO, choose(ThemeMode.LIGHT))
            } finally {
                assertEquals(phone, choose(ThemeMode.SYSTEM))
            }
        }
    }

    @Test
    fun el_color_elegido_se_recuerda() {
        val context = instrumentation.targetContext
        val before = SharedThemeRepository(context).color.value
        try {
            SharedThemeRepository(context).setColor(AppColor.LILA)
            assertEquals(AppColor.LILA, SharedThemeRepository(context).color.value)
        } finally {
            SharedThemeRepository(context).setColor(before)
        }
    }
}

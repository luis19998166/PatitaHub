package com.patitahub.app.core.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import com.patitahub.app.ui.theme.AppColor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tema elegido en Opciones (D-038, D-039), en el orden en que se muestra. */
enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Apariencia de la app; se guarda en el celular, no en la cuenta. */
interface ThemeRepository {
    val mode: StateFlow<ThemeMode>
    val color: StateFlow<AppColor>
    fun setMode(mode: ThemeMode)
    fun setColor(color: AppColor)
}

@Singleton
class SharedThemeRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ThemeRepository {
    private val prefs = context.getSharedPreferences("theme", Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_MODE, null) } ?: ThemeMode.SYSTEM,
    )
    override val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    private val _color = MutableStateFlow(
        AppColor.entries.firstOrNull { it.name == prefs.getString(KEY_COLOR, null) } ?: AppColor.AZUL,
    )
    override val color: StateFlow<AppColor> = _color.asStateFlow()

    override fun setColor(color: AppColor) {
        prefs.edit().putString(KEY_COLOR, color.name).apply()
        _color.value = color
    }

    override fun setMode(mode: ThemeMode) {
        if (mode == _mode.value) return
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        _mode.value = mode
        // Desde Android 12 el sistema también lo recuerda, así la pantalla de arranque sale del mismo color.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
                when (mode) {
                    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO // sin preferencia propia: sigue al celular
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        }
    }

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_COLOR = "color"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ThemeModule {
    @Binds abstract fun bindThemeRepository(impl: SharedThemeRepository): ThemeRepository
}

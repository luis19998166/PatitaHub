package com.patitahub.app.testing

import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.core.theme.ThemeRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeThemeRepository(initial: ThemeMode = ThemeMode.SYSTEM) : ThemeRepository {
    override val mode = MutableStateFlow(initial)
    override fun setMode(mode: ThemeMode) {
        this.mode.value = mode
    }
}

package com.patitahub.app.testing

import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.core.theme.ThemeRepository
import com.patitahub.app.ui.theme.AppColor
import kotlinx.coroutines.flow.MutableStateFlow

class FakeThemeRepository(initial: ThemeMode = ThemeMode.SYSTEM) : ThemeRepository {
    override val mode = MutableStateFlow(initial)
    override val color = MutableStateFlow(AppColor.AZUL)
    override fun setMode(mode: ThemeMode) {
        this.mode.value = mode
    }
    override fun setColor(color: AppColor) {
        this.color.value = color
    }
}

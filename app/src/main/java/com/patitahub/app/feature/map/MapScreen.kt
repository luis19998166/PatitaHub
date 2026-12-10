package com.patitahub.app.feature.map

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.ui.components.PlaceholderContent

@Composable
fun MapScreen() {
    PlaceholderContent(title = stringResource(R.string.screen_map), icon = Icons.Filled.Map, phase = 5)
}

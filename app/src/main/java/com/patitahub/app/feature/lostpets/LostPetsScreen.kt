package com.patitahub.app.feature.lostpets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.ui.components.PlaceholderContent

@Composable
fun LostPetsScreen() {
    PlaceholderContent(
        title = stringResource(R.string.screen_lost_pets),
        icon = Icons.Filled.Search,
        phase = 8,
    )
}

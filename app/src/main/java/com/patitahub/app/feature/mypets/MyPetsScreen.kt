package com.patitahub.app.feature.mypets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.ui.components.PlaceholderContent

@Composable
fun MyPetsScreen() {
    PlaceholderContent(
        title = stringResource(R.string.screen_my_pets),
        icon = Icons.Filled.Pets,
        phase = 9,
    )
}

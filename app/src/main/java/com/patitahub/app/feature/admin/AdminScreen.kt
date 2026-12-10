package com.patitahub.app.feature.admin

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.PlaceholderContent

@Composable
fun AdminScreen(onBack: () -> Unit) {
    val title = stringResource(R.string.screen_admin)
    Scaffold(topBar = { BackTopAppBar(title, onBack) }) { padding ->
        PlaceholderContent(
            title = title,
            icon = Icons.Filled.AdminPanelSettings,
            phase = 10,
            modifier = Modifier.padding(padding),
        )
    }
}

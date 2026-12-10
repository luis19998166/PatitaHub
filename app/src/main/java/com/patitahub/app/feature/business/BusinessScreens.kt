package com.patitahub.app.feature.business

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.ui.components.PlaceholderContent

private const val BUSINESS_PHASE = 6

@Composable
fun MyBusinessScreen() {
    PlaceholderContent(
        title = stringResource(R.string.screen_my_business),
        icon = Icons.Filled.Storefront,
        phase = BUSINESS_PHASE,
    )
}

@Composable
fun StockScreen() {
    PlaceholderContent(
        title = stringResource(R.string.screen_stock),
        icon = Icons.Filled.Inventory2,
        phase = BUSINESS_PHASE,
    )
}

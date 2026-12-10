package com.patitahub.app.feature.business

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.Product
import com.patitahub.app.ui.components.message

@Composable
fun StockScreen(
    onAddProduct: () -> Unit,
    onEditProduct: (productId: String) -> Unit,
    viewModel: StockViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    when {
        state.isLoading -> CenteredLoading()
        state.error != null && !state.loaded -> ErrorWithRetry(state.error!!, viewModel::refresh)
        !state.loaded -> CenteredLoading()
        state.business == null -> MessageBlock(null, stringResource(R.string.biz_stock_no_business))
        !state.hasPro -> MessageBlock(
            stringResource(R.string.biz_stock_not_pro_title),
            stringResource(R.string.biz_stock_not_pro_body),
        )
        else -> Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                state.actionError?.let { ErrorText(it.message(), Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }
                if (state.products.isEmpty()) {
                    MessageBlock(
                        stringResource(R.string.biz_stock_empty_title),
                        stringResource(R.string.biz_stock_empty_body),
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                    ) {
                        items(state.products, key = { it.id }) { product ->
                            ProductRow(
                                product = product,
                                photoUrl = product.photoKey?.let(viewModel::mediaUrl),
                                onClick = { onEditProduct(product.id) },
                                onAvailableChange = { viewModel.setAvailable(product.id, it) },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = onAddProduct,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.biz_stock_add)) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}

@Composable
private fun ProductRow(
    product: Product,
    photoUrl: String?,
    onClick: () -> Unit,
    onAvailableChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(product.name, style = MaterialTheme.typography.titleMedium)
            product.brand?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(R.string.biz_price_format, formatPrice(product.priceBs)), style = MaterialTheme.typography.bodyLarge)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Switch(checked = product.available, onCheckedChange = onAvailableChange)
            Text(
                stringResource(if (product.available) R.string.biz_stock_available else R.string.biz_stock_sold_out),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

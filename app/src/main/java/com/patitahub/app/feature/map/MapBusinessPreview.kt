package com.patitahub.app.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.core.model.Product
import com.patitahub.app.core.model.PublicBusiness
import com.patitahub.app.feature.business.PhotoUploader
import com.patitahub.app.feature.businessdetail.formatBs
import com.patitahub.app.ui.theme.LocalMarkerColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Cuántos productos se muestran en la vista previa del mapa. */
const val PREVIEW_PRODUCTS = 8

data class BusinessPreviewState(
    val isLoading: Boolean = true,
    val business: PublicBusiness? = null,
    /** Stock disponible primero (solo negocios Pro). */
    val products: List<Product> = emptyList(),
)

/** Vista previa de un negocio tocado en el mapa: los Pro muestran logo, descripción y stock. */
@HiltViewModel
class BusinessPreviewViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val photos: PhotoUploader,
) : ViewModel() {

    private val _state = MutableStateFlow(BusinessPreviewState())
    val state: StateFlow<BusinessPreviewState> = _state.asStateFlow()
    private var loadedId: String? = null

    fun load(id: String, isPro: Boolean) {
        if (id == loadedId) return
        loadedId = id
        _state.value = BusinessPreviewState()
        viewModelScope.launch {
            val products = if (isPro) async { repository.publicProducts(id) } else null
            val business = (repository.publicBusiness(id) as? DataResult.Success)?.value
            val stock = (products?.await() as? DataResult.Success)?.value.orEmpty()
                .sortedByDescending { it.available }
                .take(PREVIEW_PRODUCTS)
            _state.value = BusinessPreviewState(isLoading = false, business = business, products = stock)
        }
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)
}

@Composable
fun BusinessPreviewCard(
    point: MapPoint,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    viewModel: BusinessPreviewViewModel = hiltViewModel(),
) {
    LaunchedEffect(point.id) { viewModel.load(point.id, point.isPro) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val business = state.business
    val accent = point.accentArgb?.let { Color(it) } ?: LocalMarkerColors.current.strong

    Card(
        Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (point.isPro) 6.dp else 3.dp),
    ) {
        if (point.isPro) Box(Modifier.fillMaxWidth().height(4.dp).background(accent))
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                business?.logoKey?.takeIf { point.isPro }?.let { key ->
                    AsyncImage(
                        model = viewModel.mediaUrl(key),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(CircleShape),
                    )
                    Box(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            point.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (point.isPro) ProBadge(accent)
                    }
                    Text(
                        stringResource(if (point.businessType == BusinessType.VET) R.string.admin_type_vet else R.string.admin_type_shop),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            if (point.isPro) {
                business?.openingHours?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp, end = 12.dp))
                }
                business?.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp, end = 12.dp),
                    )
                }
                if (state.isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp, end = 12.dp))
                } else if (state.products.isNotEmpty()) {
                    Text(
                        stringResource(R.string.map_preview_stock),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 12.dp)) {
                        items(state.products, key = { it.id }) { product -> ProductChip(product, viewModel::mediaUrl) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, end = 12.dp)) {
                if (point.isPro) {
                    Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.map_preview_open_pro))
                    }
                } else {
                    OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.map_preview_open))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProBadge(accent: Color) {
    Surface(color = accent, contentColor = Color.White, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(12.dp))
            Text(
                stringResource(R.string.map_preview_pro),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun ProductChip(product: Product, mediaUrl: (String) -> String) {
    Column(Modifier.width(104.dp)) {
        Box(
            Modifier.size(104.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            product.photoKey?.let { key ->
                AsyncImage(
                    model = mediaUrl(key),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(104.dp),
                )
            }
            if (!product.available) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(bottomEnd = 12.dp),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Text(
                        stringResource(R.string.map_preview_sold_out),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(product.name, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(formatBs(product.priceBs), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

package com.patitahub.app.feature.businessdetail

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.core.model.Product
import com.patitahub.app.core.model.PublicBusiness
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.feature.reports.ReportIconButton
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

@Composable
fun BusinessDetailScreen(
    businessId: String,
    onBack: () -> Unit,
    viewModel: BusinessDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(businessId) { viewModel.load(businessId) }

    Scaffold(
        topBar = {
            BackTopAppBar(stringResource(R.string.detail_title), onBack) {
                if (state is BusinessDetailState.Content) ReportIconButton(ReportTarget.BUSINESS, businessId)
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                BusinessDetailState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                BusinessDetailState.Unavailable -> Text(
                    stringResource(R.string.detail_unavailable),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is BusinessDetailState.Failed -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(s.error.message(), color = MaterialTheme.colorScheme.error)
                    Button(onClick = viewModel::retry) { Text(stringResource(R.string.detail_retry)) }
                }
                is BusinessDetailState.Content -> DetailContent(s.business, s.products, viewModel::photoUrl)
            }
        }
    }
}

@Composable
private fun DetailContent(business: PublicBusiness, products: List<Product>, photoUrl: (String) -> String) {
    val context = LocalContext.current
    // Los colores de la paleta son oscuros (texto blanco); sin color, se usa el par primario del tema,
    // que en modo oscuro es claro y necesita texto oscuro.
    val custom = business.accentColor?.let { Color(it.argb) }
    val accent = custom ?: MaterialTheme.colorScheme.primary
    val onAccent = if (custom != null) Color.White else MaterialTheme.colorScheme.onPrimary
    val buttonColors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        item {
            business.coverKey?.let {
                AsyncImage(
                    model = photoUrl(it),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(accent).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                business.logoKey?.let {
                    AsyncImage(
                        model = photoUrl(it),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        business.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = onAccent,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(
                                if (business.type == BusinessType.VET) R.string.detail_type_vet else R.string.detail_type_shop,
                            ),
                            color = onAccent,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (business.isPro) {
                            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.25f)) {
                                Text(
                                    stringResource(R.string.detail_pro_badge),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                    color = onAccent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { context.launchUri(geoUri(business.lat, business.lng, business.name)) },
                    colors = buttonColors,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.detail_directions)) }

                if (business.isPro) {
                    val dial = dialUri(business.contactPhone)
                    val wa = whatsappUrl(business.contactPhone)
                    if (dial != null || wa != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (dial != null) {
                                Button(
                                    onClick = { context.launchUri(dial, Intent.ACTION_DIAL) },
                                    colors = buttonColors,
                                    modifier = Modifier.weight(1f),
                                ) { Text(stringResource(R.string.detail_call)) }
                            }
                            if (wa != null) {
                                Button(
                                    onClick = { context.launchUri(wa) },
                                    colors = buttonColors,
                                    modifier = Modifier.weight(1f),
                                ) { Text(stringResource(R.string.detail_whatsapp)) }
                            }
                        }
                    }
                    val facebook = normalizeWebUrl(business.facebookUrl)
                    val instagram = normalizeWebUrl(business.instagramUrl)
                    if (facebook != null || instagram != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (facebook != null) {
                                OutlinedButton(onClick = { context.launchUri(facebook) }, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.detail_facebook))
                                }
                            }
                            if (instagram != null) {
                                OutlinedButton(onClick = { context.launchUri(instagram) }, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.detail_instagram))
                                }
                            }
                        }
                    }
                }
            }
        }

        business.description?.takeIf { it.isNotBlank() }?.let { text ->
            item { InfoBlock(stringResource(R.string.detail_description), text) }
        }
        business.openingHours?.takeIf { it.isNotBlank() }?.let { text ->
            item { InfoBlock(stringResource(R.string.detail_hours), text) }
        }

        if (products.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.detail_stock),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(products, key = { it.id }) { product ->
                ProductRow(product, photoUrl)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
private fun InfoBlock(title: String, body: String) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProductRow(product: Product, photoUrl: (String) -> String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (product.available) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        product.photoKey?.let {
            AsyncImage(
                model = photoUrl(it),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(product.name, style = MaterialTheme.typography.bodyLarge)
            product.brand?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!product.available) {
                Text(
                    stringResource(R.string.detail_sold_out),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Text(formatBs(product.priceBs), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

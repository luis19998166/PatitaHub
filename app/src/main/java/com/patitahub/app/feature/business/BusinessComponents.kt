package com.patitahub.app.feature.business

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.ui.components.message

@Composable
internal fun CenteredLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
internal fun ErrorWithRetry(error: DataError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(error.message(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text(stringResource(R.string.biz_retry)) }
    }
}

@Composable
internal fun MessageBlock(title: String?, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun BusinessType.label(): String = stringResource(
    when (this) {
        BusinessType.VET -> R.string.biz_type_vet
        BusinessType.SHOP -> R.string.biz_type_shop
    },
)

@Composable
internal fun ErrorText(text: String, modifier: Modifier = Modifier) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = modifier)
}

/** Foto opcional: vista previa, elegir/cambiar con el Photo Picker y quitar. */
@Composable
internal fun PhotoField(
    label: String,
    photoUrl: String?,
    isUploading: Boolean,
    error: MediaError?,
    onPicked: (uri: String) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 9f,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onPicked(it.toString()) }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !isUploading,
            ) {
                Text(stringResource(if (photoUrl == null) R.string.biz_photo_pick else R.string.biz_photo_change))
            }
            if (photoUrl != null) {
                OutlinedButton(onClick = onRemove, enabled = !isUploading) {
                    Text(stringResource(R.string.biz_photo_remove))
                }
            }
            if (isUploading) {
                CircularProgressIndicator(Modifier.padding(start = 4.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.biz_photo_uploading), style = MaterialTheme.typography.bodySmall)
            }
        }
        error?.let { ErrorText(it.message()) }
    }
}

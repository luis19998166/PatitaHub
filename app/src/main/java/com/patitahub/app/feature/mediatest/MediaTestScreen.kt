package com.patitahub.app.feature.mediatest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

@Composable
fun MediaTestScreen(onBack: () -> Unit, viewModel: MediaTestViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onPhotoPicked)
    }

    Scaffold(topBar = { BackTopAppBar(stringResource(R.string.media_test_title), onBack) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.media_test_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !state.isWorking,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.media_test_pick)) }

            if (state.isWorking) LinearProgressIndicator(Modifier.fillMaxWidth())

            state.compressedBytes?.let {
                Text(stringResource(R.string.media_test_size, it / 1024))
            }
            state.error?.let {
                Text(it.message(), color = MaterialTheme.colorScheme.error)
            }
            state.uploaded?.let { media ->
                AsyncImage(
                    model = media.url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp)),
                )
                Text(media.key, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = viewModel::deleteUploaded,
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.media_test_delete)) }
            }
        }
    }
}

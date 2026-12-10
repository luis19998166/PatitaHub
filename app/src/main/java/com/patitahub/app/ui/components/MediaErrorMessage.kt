package com.patitahub.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.core.media.MediaError

@Composable
fun MediaError.message(): String = stringResource(
    when (this) {
        MediaError.NOT_CONFIGURED -> R.string.media_error_not_configured
        MediaError.NOT_SIGNED_IN -> R.string.media_error_not_signed_in
        MediaError.INVALID_IMAGE -> R.string.media_error_invalid_image
        MediaError.TOO_LARGE -> R.string.media_error_too_large
        MediaError.FORBIDDEN -> R.string.media_error_forbidden
        MediaError.NOT_FOUND -> R.string.media_error_not_found
        MediaError.NETWORK -> R.string.auth_error_network
        MediaError.SERVER -> R.string.auth_error_unknown
    },
)

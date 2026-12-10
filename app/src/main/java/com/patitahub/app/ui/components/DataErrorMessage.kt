package com.patitahub.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.core.data.DataError

@Composable
fun DataError.message(): String = stringResource(
    when (this) {
        DataError.OUTSIDE_ZONE -> R.string.data_error_outside_zone
        DataError.REQUIRES_PRO -> R.string.data_error_requires_pro
        DataError.INSUFFICIENT_CREDITS -> R.string.data_error_insufficient_credits
        DataError.POST_CLOSED -> R.string.data_error_post_closed
        DataError.LIMIT_REACHED -> R.string.data_error_limit_reached
        DataError.ALREADY_EXISTS -> R.string.data_error_already_exists
        DataError.NOT_ALLOWED -> R.string.data_error_not_allowed
        DataError.INVALID -> R.string.data_error_invalid
        DataError.NOT_FOUND -> R.string.data_error_not_found
        DataError.NETWORK -> R.string.auth_error_network
        DataError.UNKNOWN -> R.string.auth_error_unknown
    },
)

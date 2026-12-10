package com.patitahub.app.feature.businessdetail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.patitahub.app.R

/**
 * Lanza un intent sin usar `resolveActivity` (que pide `<queries>` en Android 11+):
 * si no hay app que lo atienda, avisa con un Toast.
 */
fun Context.launchUri(uri: String, action: String = Intent.ACTION_VIEW) {
    val intent = Intent(action, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.admin_no_app_for_action, Toast.LENGTH_SHORT).show()
    }
}

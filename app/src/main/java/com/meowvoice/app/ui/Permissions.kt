package com.meowvoice.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.meowvoice.app.R

fun Context.granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/**
 * 録音を始める前のマイクの許可。通知の許可も、まだなら一緒に聞く。
 * 返る関数を呼ぶと、許可があれば [onGranted]。断られて聞き直せないときは、設定を開く案内を出す
 */
@Composable
fun rememberMicAccess(onGranted: () -> Unit, onDenied: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    var blocked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.granted(Manifest.permission.RECORD_AUDIO)) {
            onGranted()
        } else if ((context as Activity).shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            onDenied()
        } else {
            blocked = true
        }
    }
    if (blocked) {
        AlertDialog(
            onDismissRequest = { blocked = false; onDenied() },
            text = { Text(stringResource(R.string.mic_needed)) },
            confirmButton = {
                TextButton({
                    blocked = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                    onDenied()
                }) { Text(stringResource(R.string.open_settings)) }
            },
            dismissButton = { TextButton({ blocked = false; onDenied() }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    return {
        if (context.granted(Manifest.permission.RECORD_AUDIO)) {
            onGranted()
        } else {
            launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
        }
    }
}

/** 通知の許可を確かめてから実行する。断られても実行する（通知が出ないだけ） */
@Composable
fun rememberNotificationAccess(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.invoke()
        pending = null
    }
    return { action ->
        if (context.granted(Manifest.permission.POST_NOTIFICATIONS)) {
            action()
        } else {
            pending = action
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

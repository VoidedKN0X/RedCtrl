package com.vknxworks.redctrl.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vknxworks.redctrl.BuildConfig
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.settings.BackupFormatException
import com.vknxworks.redctrl.data.settings.SettingsBackups
import com.vknxworks.redctrl.ui.components.CtrlAlertDialog
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Saving the settings to a file you pick and restoring them, the same file as RedCtrl for Linux. Never the
 * sign-in, the app lock or its PIN; restoring says what it replaces and asks first; privacy only gets stricter.
 */
@Composable
fun BackupGroup() {
    val context = LocalContext.current
    val c = context.container
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<SettingsBackups.Restored?>(null) }

    fun toast(id: Int) = Toast.makeText(context, id, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = SettingsBackups.write(c.settings.settings.value, PulseAccent.enabled, PulseAccent.reduceTransparency, BuildConfig.VERSION_NAME, OffsetDateTime.now().withNano(0).toString())
        val app = context.applicationContext
        c.appScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream")
                }
            }.isSuccess
            withContext(Dispatchers.Main) { Toast.makeText(app, if (ok) R.string.backup_saved else R.string.backup_save_failed, Toast.LENGTH_LONG).show() }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { readSmall(context, uri) } ?: throw BackupFormatException(newer = false)
                SettingsBackups.read(text, c.settings.settings.value)
            }
            result.onSuccess { r ->
                if (r.settings == c.settings.settings.value && (r.wallpaperColour ?: PulseAccent.enabled) == PulseAccent.enabled && (r.reduceTransparency ?: PulseAccent.reduceTransparency) == PulseAccent.reduceTransparency) {
                    toast(R.string.backup_same)
                } else {
                    pending = r
                }
            }.onFailure { e -> toast(if (e is BackupFormatException && e.newer) R.string.backup_too_new else R.string.backup_not_valid) }
        }
    }

    Group(stringResource(R.string.backup_title), footer = stringResource(R.string.backup_footer)) {
        GroupRow(stringResource(R.string.backup_save), stringResource(R.string.backup_save_sub), icon = Icons.Outlined.FileDownload, onClick = { AppLock.expectReturn(); save.launch("redctrl-settings-${LocalDate.now()}.json") })
        GroupRow(stringResource(R.string.backup_restore), stringResource(R.string.backup_restore_sub), icon = Icons.Outlined.FileUpload, onClick = { AppLock.expectReturn(); open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })
    }

    pending?.let { r ->
        CtrlAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.backup_restore_body, r.createdAt?.take(10) ?: "?"), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    val app = context.applicationContext
                    c.appScope.launch {
                        c.settings.update { cur -> r.settings.copy(deviceId = cur.deviceId, lockTimeout = cur.lockTimeout, testApi = cur.testApi) }
                        c.reddit.clientChanged()
                        withContext(Dispatchers.Main) {
                            r.wallpaperColour?.let { PulseAccent.set(it) }
                            r.reduceTransparency?.let { PulseAccent.changeReduceTransparency(it) }
                            Toast.makeText(app, R.string.backup_restored, Toast.LENGTH_LONG).show()
                        }
                        c.applyBackground()
                    }
                }) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
        )
    }
}

private fun readSmall(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > SettingsBackups.MAX_BYTES) return@use null
        }
        out.toString(Charsets.UTF_8.name())
    }

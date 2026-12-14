package com.example.astralite.ui.screens.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import com.example.astralite.background.ForecastNotifications

@Composable
fun NotificationSettings(uid: String, profileComplete: Boolean) {
    val context = LocalContext.current
    var enabled by remember(uid) { mutableStateOf(ForecastNotifications.enabled(context, uid)) }
    var message by remember(uid) { mutableStateOf<String?>(null) }
    val flow = remember(uid, context) { ForecastNotifications.observeNow(context, uid) }
    val infos by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val current = infos.firstOrNull { !it.state.isFinished } ?: infos.firstOrNull()
    val busy = current?.state == WorkInfo.State.RUNNING || current?.state == WorkInfo.State.ENQUEUED || current?.state == WorkInfo.State.BLOCKED

    fun enable() {
        if (ForecastNotifications.allowed(context)) {
            ForecastNotifications.setEnabled(context, uid, true)
            enabled = true
            message = "Daily forecast alerts enabled."
        } else message = "Allow notifications in Android Settings to receive alerts."
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable() else message = "Notification permission denied. You can enable it in Android Settings."
    }

    LaunchedEffect(uid) {
        ForecastNotifications.createChannel(context)
        ForecastNotifications.ensureScheduled(context, uid)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Daily forecast alerts", style = MaterialTheme.typography.titleMedium)
                    Text("Update in the background when internet and battery allow.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = enabled, enabled = profileComplete || enabled, onCheckedChange = { checked ->
                    if (!checked) {
                        ForecastNotifications.setEnabled(context, uid, false)
                        enabled = false
                        message = "Daily alerts disabled."
                    } else if (Build.VERSION.SDK_INT >= 33 && !ForecastNotifications.allowed(context)) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else enable()
                })
            }
            if (!profileComplete) Text("Save your birth profile first.", style = MaterialTheme.typography.bodySmall)
            if (enabled && !ForecastNotifications.allowed(context)) Text("Notifications are blocked in Android Settings.")
            if (enabled) OutlinedButton(onClick = { ForecastNotifications.refreshNow(context, uid) }, enabled = profileComplete && !busy && ForecastNotifications.allowed(context)) { Text("Check forecast now") }
            if (enabled && busy) Text("Background check queued or running…")
            if (enabled && current?.state?.isFinished == true) current.outputData.getString("message")?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

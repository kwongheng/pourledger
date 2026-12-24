package com.pourledger.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pourledger.sync.Sync
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@Composable
fun SyncSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var linked by remember { mutableStateOf(Sync.location(context) != null) }
    var last by remember { mutableStateOf(Sync.lastSync(context)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun sync() {
        busy = true
        message = null
        scope.launch {
            val result = Sync.run(context)
            message = result.fold({ "Synced." }, { "Sync failed: ${it.message}" })
            last = Sync.lastSync(context)
            busy = false
        }
    }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            Sync.setLocation(context, uri)
            linked = true
            sync()
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Sync.setLocation(context, uri)
            linked = true
            sync()
        }
    }

    Section("Backup and sync") {
        if (!linked) {
            Text("Keep a backup file in Google Drive (pick Drive in the file window) and use it on your other devices.")
            Button(onClick = { create.launch("PourLedger-backup.zip") }) { Text("Create a new backup file") }
            OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }) { Text("Use an existing backup file") }
        } else {
            Text(
                if (last == 0L) "Backup file chosen, not synced yet."
                else "Last synced ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last))}"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = ::sync) { Text(if (busy) "Syncing..." else "Sync now") }
                TextButton(enabled = !busy, onClick = {
                    Sync.forget(context)
                    linked = false
                    message = null
                }) { Text("Change file") }
            }
        }
        message?.let { Text(it) }
    }
}

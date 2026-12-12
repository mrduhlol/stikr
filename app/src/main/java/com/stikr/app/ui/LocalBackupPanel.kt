package com.stikr.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stikr.app.ui.neo.Neo
import com.stikr.app.ui.neo.NeoButton
import com.stikr.app.ui.neo.NeoDialog
import com.stikr.app.ui.neo.NeoOutlinedButton

@Composable
fun LocalBackupPanel(busy: Boolean, onExport: () -> Unit, onRestore: () -> Unit, onDismiss: () -> Unit) {
    val palette = Neo.palette
    val typography = MaterialTheme.typography
    NeoDialog(
        onDismiss = onDismiss,
        title = "Local backup",
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (busy) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Backup transfer in progress. You can close this window while it finishes.",
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = typography.bodyMedium,
                            color = palette.ink,
                        )
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                Text(
                    "A backup ZIP includes your packs, stickers, original photos, edits and thumbnails.",
                    style = typography.bodyMedium,
                    color = palette.muted,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoButton("Save backup file", onExport, Modifier.fillMaxWidth(), enabled = !busy)
                    Text(
                        "Save to Downloads to keep the file if you uninstall Stikr. Save a new copy after making changes.",
                        style = typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoOutlinedButton("Restore from file", onRestore, Modifier.fillMaxWidth(), enabled = !busy)
                    Text(
                        "Choose a Stikr backup ZIP to bring back missing packs and keep newer versions.",
                        style = typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        },
        actions = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close", color = palette.muted)
            }
        },
    )
}

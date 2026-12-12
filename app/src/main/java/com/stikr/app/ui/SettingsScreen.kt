package com.stikr.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stikr.app.ui.neo.Neo
import com.stikr.app.ui.neo.NeoIconButton
import com.stikr.app.ui.neo.NeoOutlinedButton
import com.stikr.app.ui.theme.AppearanceMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    mode: AppearanceMode,
    onSelect: (AppearanceMode) -> Unit,
    onBack: () -> Unit,
    onPrivacy: () -> Unit,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val palette = Neo.palette
    val colors = MaterialTheme.colorScheme
    val optionShape = RoundedCornerShape(15.dp)

    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().collectionBackground().systemBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeoIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                    Text(
                        "Settings",
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.ink,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSection("Appearance", "Choose how stikr looks on this device.")
                    Column(
                        Modifier.selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppearanceMode.entries.forEach { option ->
                            val selected = mode == option
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(optionShape)
                                    .background(if (selected) colors.secondaryContainer else colors.surface)
                                    .border(1.dp, if (selected) colors.outline else colors.outlineVariant, optionShape)
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { onSelect(option) },
                                    ).padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Column {
                                    Text(option.label, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                                    Text(option.description, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSection("Privacy", "How stikr handles your photos.")
                    NeoOutlinedButton(text = "How it works & privacy", onClick = onPrivacy)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSection("Android settings", "Manage stikr notifications and storage.")
                    NeoOutlinedButton(
                        text = "Open app info",
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                scope.launch { snackbar.showSnackbar("Android app info is unavailable.") }
                            }
                        },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun SettingsSection(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = Neo.palette.ink,
        )
        Text(description, style = MaterialTheme.typography.bodyMedium, color = Neo.palette.muted)
    }
}

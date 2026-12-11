package com.zaod.receipt.go.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zaod.receipt.go.R
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import com.zaod.receipt.go.util.BackupMergeMode
import com.zaod.receipt.go.util.FeatureGate
import com.zaod.receipt.go.viewmodel.BackupDialogState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
    onCreateBackup: (Uri, String?) -> Unit,
    onInspectBackup: (Uri) -> Unit,
    onBack: () -> Unit
) {
    var encryptWithPassword by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val pwd = if (encryptWithPassword && backupPassword.isNotBlank()) backupPassword else null
            onCreateBackup(uri, pwd)
            backupPassword = ""
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectBackup(uri)
        }
    }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(
            title = stringResource(R.string.backup_title),
            subtitle = "Portable encrypted .zaod archive",
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CrispCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = BrandTealSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = BrandTeal)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Export Shop Backup", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Includes shop profile, logo, products, receipts & printer settings", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }

                        if (FeatureGate.isEncryptedBackupEnabled()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Password Protect (AES-256)", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                        Text("Encrypts data & logo inside .zaod", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                }
                                Switch(
                                    checked = encryptWithPassword,
                                    onCheckedChange = {
                                        encryptWithPassword = it
                                        if (!it) passwordError = false
                                    }
                                )
                            }

                            if (encryptWithPassword) {
                                OutlinedTextField(
                                    value = backupPassword,
                                    onValueChange = {
                                        backupPassword = it
                                        if (it.length >= 4) passwordError = false
                                    },
                                    label = { Text("Backup Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    isError = passwordError,
                                    supportingText = if (passwordError) {
                                        { Text("Enter at least 4 characters") }
                                    } else null,
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("backup_password_input")
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (encryptWithPassword && backupPassword.length < 4) {
                                    passwordError = true
                                    return@Button
                                }
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                exportLauncher.launch("ReceiptGo_$stamp.zaod")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_zaod_backup_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.create_zaod_backup))
                        }
                    }
                }

                CrispCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = BrandTealSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Restore, contentDescription = null, tint = BrandTeal)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Restore from .zaod File", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Merge with existing receipts or replace all data. You can also tap any .zaod file in WhatsApp or Files.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }

                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("restore_zaod_backup_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.restore_zaod_backup), color = InkPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ZaodBackupGlobalDialogs(
    state: BackupDialogState,
    onConfirmRestore: (uri: Uri, password: String?, mode: BackupMergeMode) -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        BackupDialogState.Hidden -> Unit
        is BackupDialogState.Working -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = SurfaceWhite,
                title = { Text("Working") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = BrandTeal, modifier = Modifier.size(28.dp))
                        Text(state.message, style = MaterialTheme.typography.bodyMedium)
                    }
                },
                confirmButton = {}
            )
        }
        is BackupDialogState.ReadyToRestore -> {
            var password by remember(state.uri) { mutableStateOf("") }
            var selectedMode by remember(state.uri) { mutableStateOf(BackupMergeMode.MERGE) }
            var confirmReplace by remember(state.uri) { mutableStateOf(false) }

            val dateStr = remember(state.manifest.createdAt) {
                if (state.manifest.createdAt > 0) {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(state.manifest.createdAt))
                } else "Unknown date"
            }

            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = SurfaceWhite,
                title = { Text("Restore .zaod Backup") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Created: $dateStr • App v${state.manifest.appVersion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        if (state.manifest.encrypted) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Enter Backup Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text("Restore Mode:", style = MaterialTheme.typography.titleSmall)
                        listOf(
                            BackupMergeMode.MERGE to "Merge (keep current + add missing, newer wins)",
                            BackupMergeMode.REPLACE_ALL to "Replace All (overwrite current shop & receipts)"
                        ).forEach { (mode, desc) ->
                            val active = selectedMode == mode
                            Surface(
                                onClick = {
                                    selectedMode = mode
                                    confirmReplace = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) BrandTealSoft else BgLight,
                                border = BorderStroke(1.dp, if (active) BrandTeal else BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (selectedMode == BackupMergeMode.REPLACE_ALL && confirmReplace) {
                            Text(
                                text = "Warning: Replacing all data will delete existing local receipts before restoring. Tap Replace Now to confirm.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusDanger
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (selectedMode == BackupMergeMode.REPLACE_ALL && !confirmReplace) {
                                confirmReplace = true
                            } else {
                                onConfirmRestore(state.uri, password.ifBlank { null }, selectedMode)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedMode == BackupMergeMode.REPLACE_ALL && confirmReplace) StatusDanger else InkPrimary
                        )
                    ) {
                        Text(
                            if (selectedMode == BackupMergeMode.REPLACE_ALL && confirmReplace) "Replace Now"
                            else "Restore"
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            )
        }
        is BackupDialogState.ResultSummary -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = SurfaceWhite,
                title = { Text("Restore Complete") },
                text = {
                    Text(
                        "Successfully restored ${state.summary.receiptsCount} receipts/invoices and ${state.summary.productsCount} products."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandTeal)
                    ) { Text("Done") }
                }
            )
        }
        is BackupDialogState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = SurfaceWhite,
                title = { Text("Backup Error") },
                text = { Text(state.message, color = StatusDanger) },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text("OK") }
                }
            )
        }
    }
}

package com.zaod.receipt.go.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBluetooth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.PrinterSettingsEntity
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.StatusSuccess
import com.zaod.receipt.go.ui.theme.StatusSuccessSoft
import com.zaod.receipt.go.ui.theme.SurfaceSubtle
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import com.zaod.receipt.go.util.BluetoothPrinterManager
import com.zaod.receipt.go.util.DiscoveredPrinter
import com.zaod.receipt.go.util.PrinterConnectionStatus

@Composable
fun PrinterScreen(
    settings: PrinterSettingsEntity,
    connectionStatus: PrinterConnectionStatus,
    connectedName: String?,
    errorMessage: String?,
    printerManager: BluetoothPrinterManager,
    onConnectPrinter: (DiscoveredPrinter) -> Unit,
    onDisconnectPrinter: () -> Unit,
    onTestPrint: () -> Unit,
    onSaveSettings: (paperSize: String, autoCut: Boolean, copies: Int, includeLogo: Boolean, includeBarcode: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pairedPrinters by remember { mutableStateOf<List<DiscoveredPrinter>>(emptyList()) }
    var showGuideDialog by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
        }
    }

    var hasBtPermission by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val btLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasBtPermission = result.values.all { it }
        if (hasBtPermission) {
            pairedPrinters = printerManager.getPairedPrinters()
        }
    }

    LaunchedEffect(hasBtPermission) {
        if (hasBtPermission) {
            pairedPrinters = printerManager.getPairedPrinters()
        }
    }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(
            title = stringResource(R.string.nav_printer),
            subtitle = "Bluetooth ESC/POS Thermal",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { showGuideDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("printer_guide_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.HelpOutline,
                        contentDescription = stringResource(R.string.printer_guide_title),
                        tint = BrandTeal
                    )
                }
            }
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
                // Connection Status Card
                CrispCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null, tint = BrandTeal)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = when (connectionStatus) {
                                            PrinterConnectionStatus.CONNECTED -> connectedName ?: "Connected"
                                            PrinterConnectionStatus.CONNECTING -> "Connecting..."
                                            PrinterConnectionStatus.ERROR -> "Connection Failed"
                                            PrinterConnectionStatus.DISCONNECTED -> "No Printer Connected"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = if (connectionStatus == PrinterConnectionStatus.CONNECTED) {
                                            "Ready to print ${settings.paperSize} receipts"
                                        } else {
                                            errorMessage ?: "Select a paired thermal printer below"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (connectionStatus == PrinterConnectionStatus.ERROR) StatusDanger else InkSecondary
                                    )
                                }
                            }
                            if (connectionStatus == PrinterConnectionStatus.CONNECTED) {
                                Surface(color = StatusSuccessSoft, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "READY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusSuccess,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onTestPrint,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("printer_test_print_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Print")
                            }
                            if (connectionStatus == PrinterConnectionStatus.CONNECTED) {
                                OutlinedButton(
                                    onClick = onDisconnectPrinter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("printer_disconnect_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Disconnect", color = StatusDanger)
                                }
                            }
                        }
                    }
                }

                // Paper Size & Auto Cut
                CrispCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Paper & Feed Settings", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf("58mm", "80mm").forEach { size ->
                                val active = settings.paperSize == size
                                Surface(
                                    onClick = {
                                        onSaveSettings(size, settings.autoCut, settings.printCopies, settings.includeLogo, settings.includeBarcode)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) BrandTealSoft else SurfaceSubtle,
                                    border = BorderStroke(1.dp, if (active) BrandTeal else BorderHairline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("printer_size_$size")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$size Thermal",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) BrandTeal else InkPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Auto Paper Cut", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                Text("Send ESC/POS cut command after receipt", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            Switch(
                                checked = settings.autoCut,
                                onCheckedChange = {
                                    onSaveSettings(settings.paperSize, it, settings.printCopies, settings.includeLogo, settings.includeBarcode)
                                }
                            )
                        }
                    }
                }

                // Paired Printers List
                CrispCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Paired Printers", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Row {
                                IconButton(
                                    onClick = {
                                        if (hasBtPermission) {
                                            pairedPrinters = printerManager.getPairedPrinters()
                                        } else {
                                            btLauncher.launch(requiredPermissions)
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Printers", tint = BrandTeal)
                                }
                                IconButton(
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                        } catch (_: Exception) {}
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.SettingsBluetooth, contentDescription = "Bluetooth Settings", tint = InkSecondary)
                                }
                            }
                        }

                        if (!hasBtPermission) {
                            Text(
                                text = "Bluetooth permission is needed to list and connect to your paired thermal printer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Button(
                                onClick = { btLauncher.launch(requiredPermissions) },
                                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Allow Bluetooth Access")
                            }
                        } else if (pairedPrinters.isEmpty()) {
                            Text(
                                text = "No paired Bluetooth devices found. Pair your thermal printer in Android Bluetooth Settings first, then tap Refresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            OutlinedButton(
                                onClick = { showGuideDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(stringResource(R.string.printer_guide_title))
                            }
                        } else {
                            pairedPrinters.forEach { printer ->
                                Surface(
                                    onClick = { onConnectPrinter(printer) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceSubtle,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(printer.name, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                            Text(printer.address, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        }
                                        Text("Connect", style = MaterialTheme.typography.labelLarge, color = BrandTeal)
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline Quick Guide Card
                OutlinedButton(
                    onClick = { showGuideDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("printer_open_guide_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.HelpOutline, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.printer_guide_title), color = InkPrimary)
                }
            }
        }
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            containerColor = SurfaceWhite,
            title = { Text(stringResource(R.string.printer_guide_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Turn on your 58mm or 80mm Bluetooth thermal printer and make sure paper is loaded.", style = MaterialTheme.typography.bodyMedium)
                    Text("2. Open your phone's Bluetooth Settings and pair with the printer (default PIN is usually 0000 or 1234).", style = MaterialTheme.typography.bodyMedium)
                    Text("3. Return to this screen and tap Refresh, then tap your printer's name to connect.", style = MaterialTheme.typography.bodyMedium)
                    Text("4. Tap Test Print to verify alignment. If you have a USB/Wi-Fi printer, you can also use System Print from any receipt.", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { showGuideDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

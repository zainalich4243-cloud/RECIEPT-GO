package com.zaod.receipt.go.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.ShopProfile
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import java.io.File

@Composable
fun ShopProfileScreen(
    shopProfile: ShopProfile?,
    uiLanguage: String,
    onUiLanguageChange: (String) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onSave: (
        shopName: String,
        logoUri: String?,
        phone: String,
        address: String,
        currency: String,
        defaultTax: Double,
        defaultFooter: String,
        receiptPrefix: String,
        invoicePrefix: String,
        receiptLanguage: String,
        receiptBrandingFooter: String,
        showReceiptBrandingFooter: Boolean
    ) -> Unit,
    onBack: () -> Unit
) {
    val profile = shopProfile ?: ShopProfile()

    var shopName by remember(profile.shopName) { mutableStateOf(profile.shopName) }
    var logoUri by remember(profile.logoUri) { mutableStateOf(profile.logoUri) }
    var phone by remember(profile.phone) { mutableStateOf(profile.phone) }
    var address by remember(profile.address) { mutableStateOf(profile.address) }
    var currency by remember(profile.currency) { mutableStateOf(profile.currency) }
    var defaultTaxText by remember(profile.defaultTaxPercent) {
        mutableStateOf(
            if (profile.defaultTaxPercent > 0) profile.defaultTaxPercent.toString() else "0"
        )
    }
    var defaultFooter by remember(profile.defaultFooter) { mutableStateOf(profile.defaultFooter) }
    var receiptPrefix by remember(profile.receiptPrefix) { mutableStateOf(profile.receiptPrefix) }
    var invoicePrefix by remember(profile.invoicePrefix) { mutableStateOf(profile.invoicePrefix) }
    var receiptLang by remember(profile.receiptLanguage) { mutableStateOf(profile.receiptLanguage) }
    var brandingFooter by remember(profile.receiptBrandingFooter) { mutableStateOf(profile.receiptBrandingFooter) }
    var showBrandingFooter by remember(profile.showReceiptBrandingFooter) { mutableStateOf(profile.showReceiptBrandingFooter) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) logoUri = uri.toString()
    }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(
            title = stringResource(R.string.nav_shop_profile),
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Logo Picker
                Surface(
                    modifier = Modifier
                        .size(88.dp)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("profile_logo_picker"),
                    shape = CircleShape,
                    color = SurfaceWhite,
                    border = BorderStroke(1.5.dp, BorderHairline)
                ) {
                    if (!logoUri.isNullOrBlank()) {
                        val model = if (logoUri!!.startsWith("/")) File(logoUri!!) else Uri.parse(logoUri!!)
                        Image(
                            painter = rememberAsyncImagePainter(model),
                            contentDescription = "Shop Logo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = "Change Logo", tint = BrandTeal)
                        }
                    }
                }

                // Business Info
                CrispCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Business Details", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        OutlinedTextField(
                            value = shopName,
                            onValueChange = { shopName = it },
                            label = { Text("Shop Name *") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_shop_name_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address / Location") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Language Settings
                CrispCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(stringResource(R.string.language_ui), style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("en" to "English", "ur" to "اردو (Urdu)").forEach { (code, label) ->
                                FilterChip(
                                    selected = uiLanguage == code,
                                    onClick = { onUiLanguageChange(code) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandTealSoft,
                                        selectedLabelColor = BrandTeal
                                    ),
                                    modifier = Modifier.testTag("ui_lang_$code")
                                )
                            }
                        }

                        Text(stringResource(R.string.language_receipt), style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("EN" to "English", "UR" to "اردو (Urdu)").forEach { (code, label) ->
                                FilterChip(
                                    selected = receiptLang == code,
                                    onClick = { receiptLang = code },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandTealSoft,
                                        selectedLabelColor = BrandTeal
                                    ),
                                    modifier = Modifier.testTag("receipt_lang_$code")
                                )
                            }
                        }
                    }
                }

                // Numbering, Tax & Branding Footer
                CrispCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Receipt & Invoice Defaults", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = currency,
                                onValueChange = { currency = it },
                                label = { Text("Currency") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = defaultTaxText,
                                onValueChange = { defaultTaxText = it },
                                label = { Text("Default Tax %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = receiptPrefix,
                                onValueChange = { receiptPrefix = it },
                                label = { Text("Receipt Prefix") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = invoicePrefix,
                                onValueChange = { invoicePrefix = it },
                                label = { Text("Invoice Prefix") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = defaultFooter,
                            onValueChange = { defaultFooter = it },
                            label = { Text("Receipt Footer Note") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show Branding Footer", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                Text("Displayed neatly at the bottom of receipts", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            Switch(
                                checked = showBrandingFooter,
                                onCheckedChange = { showBrandingFooter = it }
                            )
                        }
                        if (showBrandingFooter) {
                            OutlinedTextField(
                                value = brandingFooter,
                                onValueChange = { brandingFooter = it },
                                label = { Text("Receipt Branding Text") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Quick Links: Backup & About
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenBackup,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.nav_backup), color = InkPrimary)
                    }
                    OutlinedButton(
                        onClick = onOpenAbout,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_about_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.nav_about), color = InkPrimary)
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            shopName,
                            logoUri,
                            phone,
                            address,
                            currency,
                            defaultTaxText.toDoubleOrNull() ?: 0.0,
                            defaultFooter,
                            receiptPrefix,
                            invoicePrefix,
                            receiptLang,
                            brandingFooter,
                            showBrandingFooter
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("profile_save_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text("Save Changes", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

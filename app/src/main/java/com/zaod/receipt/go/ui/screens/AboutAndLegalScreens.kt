package com.zaod.receipt.go.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaod.receipt.go.BuildConfig
import com.zaod.receipt.go.R
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.InkTertiary

@Composable
fun AboutScreen(
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(
            title = stringResource(R.string.about_title),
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CrispCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(72.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = InkPrimary
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_zaod_logo),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandTeal
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.powered_by_zaod),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = InkTertiary
                        )
                    }
                }

                CrispCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutActionRow(
                            icon = Icons.Default.PrivacyTip,
                            title = stringResource(R.string.privacy_policy),
                            subtitle = "Local storage, camera, voice & Google services",
                            testTag = "about_privacy_row",
                            onClick = onOpenPrivacy
                        )
                        HorizontalDivider(color = BorderHairline)
                        AboutActionRow(
                            icon = Icons.Default.Description,
                            title = stringResource(R.string.terms_of_service),
                            subtitle = "Usage terms, backups, and shop responsibility",
                            testTag = "about_terms_row",
                            onClick = onOpenTerms
                        )
                        HorizontalDivider(color = BorderHairline)
                        AboutActionRow(
                            icon = Icons.Default.Email,
                            title = stringResource(R.string.contact_support),
                            subtitle = "support@zaod.app",
                            testTag = "about_contact_row",
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:support@zaod.app")
                                        putExtra(Intent.EXTRA_SUBJECT, "Receipt Go v${BuildConfig.VERSION_NAME} Support")
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Contact: support@zaod.app", Toast.LENGTH_LONG).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = InkTertiary)
        }
    }
}

@Composable
fun LegalScreen(
    isPrivacyPolicy: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    BackHandler { onBack() }

    val title = if (isPrivacyPolicy) {
        stringResource(R.string.privacy_policy)
    } else {
        stringResource(R.string.terms_of_service)
    }
    val hostedUrl = if (isPrivacyPolicy) {
        "https://zaod.app/receipt-go/privacy"
    } else {
        "https://zaod.app/receipt-go/terms"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(title = title, onBack = onBack)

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
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hostedUrl)))
                        } catch (_: Exception) {
                            Toast.makeText(context, "No browser found. Offline copy displayed below.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("legal_open_online_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Hosted Policy Online")
                }

                CrispCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isPrivacyPolicy) {
                            LegalSection(
                                heading = "1. Local-First Data Storage",
                                body = "Receipt Go stores your shop profile, product catalog, receipts, invoices, and thermal printer preferences strictly on your device using local database storage. Device cloud auto-backup is disabled (allowBackup=false) so shop records are never copied silently."
                            )
                            LegalSection(
                                heading = "2. .zaod Backups",
                                body = "When you export a .zaod backup, data is saved only to the destination you choose via the Android file picker. If you enable password protection, your archive is encrypted using AES-256-GCM (PBKDF2WithHmacSHA256, 600,000 iterations). ZAOD cannot recover lost backup passwords."
                            )
                            LegalSection(
                                heading = "3. Camera Usage (Barcode Scanning)",
                                body = "Camera access is requested only when you scan a barcode. Barcode recognition runs 100% on-device using Google ML Kit. Camera frames are processed in memory and are never saved as photos or uploaded to any server."
                            )
                            LegalSection(
                                heading = "4. Microphone & Google AI Services",
                                body = "Microphone permission is requested only if you consent and tap Voice Receipt. Device speech recognition converts your audio to text. Only the short text transcript (never raw audio) is sent securely over HTTPS via Google Firebase AI Logic and Firebase App Check to structure line items into your editable draft."
                            )
                            LegalSection(
                                heading = "5. Bluetooth & Exports",
                                body = "Bluetooth permissions are used solely to connect with your paired 58mm/80mm ESC/POS thermal printer. PDF/PNG receipts are shared only when you explicitly press Share, Print, or WhatsApp."
                            )
                        } else {
                            LegalSection(
                                heading = "1. License & Business Use",
                                body = "Receipt Go by ZAOD is provided for retail billing, invoicing, and receipt printing. You retain full ownership of all shop records, customer entries, and exported documents."
                            )
                            LegalSection(
                                heading = "2. Accuracy of Receipts & AI Drafts",
                                body = "Voice Receipt drafts and barcode lookups are assistive tools. The shopkeeper is responsible for reviewing all item names, quantities, taxes, discounts, and prices before saving, printing, or issuing any receipt or invoice."
                            )
                            LegalSection(
                                heading = "3. Backups & Device Loss",
                                body = "Because Receipt Go stores business records locally on your device without mandatory cloud accounts, we strongly recommend creating regular .zaod backups and storing them safely."
                            )
                            LegalSection(
                                heading = "4. Contact",
                                body = "For support, policy inquiries, or feedback, contact ZAOD at support@zaod.app."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSection(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = heading, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
    }
}

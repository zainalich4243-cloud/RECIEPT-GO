package com.zaod.receipt.go.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.SurfaceSubtle
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import com.zaod.receipt.go.util.FeatureGate
import com.zaod.receipt.go.viewmodel.VoiceParseUiState
import kotlinx.coroutines.delay

@Composable
fun VoiceConsentDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = SurfaceWhite,
        title = { Text("Voice Receipt Assistant") },
        text = {
            Text(
                "Receipt Go uses your device microphone to convert spoken items into text, then sends only the text transcript to Google Gemini AI to fill your receipt draft. No audio recordings are uploaded, and drafts are never auto-saved.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                modifier = Modifier.testTag("voice_consent_accept")
            ) {
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun VoiceReceiptDialog(
    selectedLocale: String,
    requestsUsedToday: Int,
    voiceUiState: VoiceParseUiState,
    onLocaleChange: (String) -> Unit,
    onSubmitTranscript: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var isListening by remember { mutableStateOf(false) }
    var transcript by remember { mutableStateOf("") }
    var speechError by remember { mutableStateOf<String?>(null) }
    var secondsLeft by remember { mutableIntStateOf((FeatureGate.VOICE_MAX_DURATION_MS / 1000L).toInt()) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {}
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    LaunchedEffect(isListening) {
        if (isListening) {
            secondsLeft = (FeatureGate.VOICE_MAX_DURATION_MS / 1000L).toInt()
            while (isListening && secondsLeft > 0) {
                delay(1000L)
                secondsLeft--
            }
            if (isListening && secondsLeft <= 0) {
                isListening = false
                speechRecognizer?.stopListening()
            }
        }
    }

    LaunchedEffect(voiceUiState) {
        if (voiceUiState is VoiceParseUiState.Success) {
            onDismiss()
        }
    }

    fun startListening() {
        if (!hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (speechRecognizer == null) {
            speechError = "Speech recognition service is not available on this device. You can type or paste items below."
            return
        }
        speechError = null
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                speechError = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No clear speech heard. Please try again."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network unavailable for speech recognition."
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    else -> "Speech recognition stopped (code $error). Try again or type below."
                }
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim() ?: ""
                if (text.isNotBlank()) {
                    transcript = text.take(FeatureGate.VOICE_MAX_CHARS)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim() ?: ""
                if (partial.isNotBlank()) {
                    transcript = partial.take(FeatureGate.VOICE_MAX_CHARS)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer.startListening(intent)
    }

    fun stopListening() {
        isListening = false
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
    }

    AlertDialog(
        onDismissRequest = {
            stopListening()
            onDismiss()
        },
        containerColor = SurfaceWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Voice Receipt")
                Surface(color = SurfaceSubtle, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "$requestsUsedToday/${FeatureGate.VOICE_DAILY_REQUEST_CAP} today",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Select speaking language:",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ur-PK" to "Urdu",
                        "en-US" to "English",
                        "hi-IN" to "Hindi",
                        "pa-PK" to "Punjabi",
                        "ps-AF" to "Pashto"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = selectedLocale == code,
                            onClick = { onLocaleChange(code) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandTealSoft,
                                selectedLabelColor = BrandTeal
                            )
                        )
                    }
                }

                if (!hasMicPermission) {
                    Surface(
                        color = SurfaceSubtle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Microphone access is required to dictate receipts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Allow Mic") }
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Settings") }
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = { if (isListening) stopListening() else startListening() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) StatusDanger else BrandTeal
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("voice_mic_toggle_button")
                    ) {
                        Icon(
                            imageVector = when {
                                isListening -> Icons.Default.Stop
                                else -> Icons.Default.Mic
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isListening) "Listening... (${secondsLeft}s) Tap to Stop"
                            else "Tap to Speak Items"
                        )
                    }
                }

                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it.take(FeatureGate.VOICE_MAX_CHARS) },
                    label = { Text("Transcript (editable)") },
                    placeholder = { Text("e.g., 2 kilo sugar 320, 1 liter milk, Ali") },
                    minLines = 2,
                    maxLines = 4,
                    supportingText = {
                        Text("${transcript.length}/${FeatureGate.VOICE_MAX_CHARS}")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_transcript_input")
                )

                if (speechError != null) {
                    Text(speechError!!, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                }

                when (voiceUiState) {
                    VoiceParseUiState.Parsing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = BrandTeal, modifier = Modifier.size(20.dp))
                            Text("Understanding items...", style = MaterialTheme.typography.bodySmall, color = BrandTeal, fontWeight = FontWeight.Medium)
                        }
                    }
                    is VoiceParseUiState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(16.dp))
                            Text(voiceUiState.message, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                        }
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    stopListening()
                    onSubmitTranscript(transcript)
                },
                enabled = transcript.isNotBlank() && voiceUiState !is VoiceParseUiState.Parsing,
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                modifier = Modifier.testTag("voice_parse_button")
            ) {
                Text(if (voiceUiState is VoiceParseUiState.Error) "Retry" else "Fill Draft")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    stopListening()
                    onDismiss()
                }
            ) {
                Text("Close")
            }
        }
    )
}

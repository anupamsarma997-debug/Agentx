package com.example.ui.screens.reel

import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.media.LocalReelRenderer
import java.io.File
import java.util.Locale

@Composable
fun ReelStudioScreen() {
    val context = LocalContext.current
    var selectedVideos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var caption by remember { mutableStateOf("MyThikana — Apna stay, seedha owner se baat.") }
    var voiceover by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose one or more clips. The editor will join them into a vertical Reel.") }
    var outputPath by remember { mutableStateOf<String?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedVideos = uris
            outputPath = null
            status = "${uris.size} clip(s) selected. Add a caption or optional voice-over."
        }
    }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            if (!ttsReady) status = "Phone text-to-speech is unavailable. You can still export with captions only."
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            tts = null
        }
    }

    fun exportWithVoiceover(audioUri: Uri?) {
        val movieDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.cacheDir
        val output = File(movieDir, "mythikana_reel_${System.currentTimeMillis()}.mp4")
        LocalReelRenderer(context).exportVerticalReel(
            inputUris = selectedVideos,
            caption = caption.trim(),
            voiceoverUri = audioUri,
            outputFile = output,
            onCompleted = { file ->
                exporting = false
                outputPath = file.absolutePath
                status = "Reel exported. It contains ${selectedVideos.size} clip(s) and is saved in the app's Movies folder."
            },
            onFailure = { message ->
                exporting = false
                status = "Export failed: $message"
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("MyThikana Reel Studio", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Free-first editor • Processing on this Android phone",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Automatic Reel editing", style = MaterialTheme.typography.titleMedium)
                Text("• Join multiple video clips in selection order")
                Text("• Format to vertical 9:16 (1080 × 1920)")
                Text("• Burn in your caption")
                Text("• Optional Hindi/English phone-generated voice-over")
                Text("• Export MP4 locally; no video-generation subscription")
            }
        }
        OutlinedButton(
            onClick = { picker.launch(arrayOf("video/*")) },
            enabled = !exporting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Movie, contentDescription = null)
            Text(if (selectedVideos.isEmpty()) "Choose video clips" else "Choose clips again")
        }
        if (selectedVideos.isNotEmpty()) {
            Text("${selectedVideos.size} clip(s) selected", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it },
            label = { Text("On-screen caption") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
        OutlinedTextField(
            value = voiceover,
            onValueChange = { voiceover = it },
            label = { Text("Voice-over script (optional)") },
            placeholder = { Text("Yahan apna Hindi ya English dialogue likhein…") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
        Button(
            onClick = {
                if (voiceover.isBlank()) {
                    exporting = true
                    status = "Creating your Reel on this phone… Keep the app open."
                    exportWithVoiceover(null)
                } else {
                    val engine = tts
                    if (engine == null || !ttsReady) {
                        status = "Phone text-to-speech is not ready. Clear the voice-over or try again."
                        return@Button
                    }
                    val movieDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.cacheDir
                    movieDir.mkdirs()
                    val audioFile = File(movieDir, "mythikana_voice_${System.currentTimeMillis()}.wav")
                    engine.language = Locale("hi", "IN")
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) {
                            Handler(Looper.getMainLooper()).post {
                                exporting = true
                                status = "Voice-over ready. Combining clips and audio…"
                                exportWithVoiceover(Uri.fromFile(audioFile))
                            }
                        }
                        override fun onError(utteranceId: String?) {
                            Handler(Looper.getMainLooper()).post {
                                exporting = false
                                status = "Voice-over generation failed. Try shorter text or export without voice-over."
                            }
                        }
                    })
                    exporting = true
                    status = "Generating voice-over with your phone's speech engine…"
                    val result = engine.synthesizeToFile(
                        voiceover,
                        Bundle(),
                        audioFile,
                        "mythikana_voiceover"
                    )
                    if (result == TextToSpeech.ERROR) {
                        exporting = false
                        status = "Phone could not create the voice-over file."
                    }
                }
            },
            enabled = selectedVideos.isNotEmpty() && !exporting,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (exporting) CircularProgressIndicator()
            else Text("Create Reel (Free)")
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        outputPath?.let {
            Text("Saved file: $it", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "AI script generation and AI text-to-video are separate services. This editor never claims to generate AI footage. Use only footage and music you own or are licensed to use.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

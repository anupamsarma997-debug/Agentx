package com.example.ui.screens.reel

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.remote.ai.AIResult
import com.example.data.remote.ai.GeminiClient
import com.example.domain.media.LocalReelRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

@Composable
fun ReelStudioScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedVideos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var topicPrompt by remember { mutableStateOf("Guwahati mein direct-owner accommodation discovery") }
    var caption by remember { mutableStateOf("MyThikana — Apna stay, seedha owner se baat.") }
    var voiceover by remember { mutableStateOf("") }
    var generatedScenes by remember { mutableStateOf("") }
    var aiGenerating by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Generate a script, then choose your own video clips.") }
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
                scope.launch(Dispatchers.IO) {
                    val galleryUri = saveReelToGallery(context, file)
                    withContext(Dispatchers.Main) {
                        exporting = false
                        outputPath = galleryUri?.toString() ?: file.absolutePath
                        status = if (galleryUri != null) {
                            "Reel exported and saved to Gallery → Movies → MyThikana (${selectedVideos.size} clips)."
                        } else {
                            "Reel exported to the app's private Movies folder. Gallery copy was unavailable."
                        }
                    }
                }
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
        OutlinedTextField(
            value = topicPrompt,
            onValueChange = { topicPrompt = it },
            label = { Text("Reel topic / idea") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
        Button(
            onClick = {
                scope.launch {
                    aiGenerating = true
                    status = "Gemini is preparing a MyThikana Reel script…"
                    val system = """You are MyThikana's truthful social video creative director. Create an original short Reel plan in natural Hinglish. MyThikana is an India-wide accommodation discovery platform that helps travellers contact property owners directly. Never claim verified safety, guaranteed availability, lowest price, a booking/payment service, or a real viral trend unless supplied as verified facts. Return JSON only with keys: title, hook, caption, voiceover, scenes. scenes is an array of 3 to 5 objects with durationSeconds, visualDescription, onScreenText, voiceoverText. Total duration should be 20 to 30 seconds. Keep dialogue natural and concise."""
                    val result = GeminiClient().generateContent(
                        system,
                        "Create an original MyThikana Reel for this topic: ${topicPrompt.trim()}. Brand URL: https://mythikana.vercel.app/. Do not invent facts or claim a trend is viral."
                    )
                    when (result) {
                        is AIResult.Success -> {
                            try {
                                val raw = result.jsonText
                                val start = raw.indexOf('{')
                                val end = raw.lastIndexOf('}')
                                require(start >= 0 && end > start) { "AI did not return a JSON Reel plan." }
                                val json = JSONObject(raw.substring(start, end + 1))
                                caption = json.optString("caption", caption)
                                voiceover = json.optString("voiceover", "")
                                val scenes = json.optJSONArray("scenes")
                                generatedScenes = if (scenes == null) "" else (0 until scenes.length()).joinToString("\n") { index ->
                                    val scene = scenes.optJSONObject(index) ?: JSONObject()
                                    "${index + 1}. ${scene.optString("visualDescription")} — ${scene.optString("onScreenText")}"
                                }
                                status = "AI script ready. Review the wording, select matching clips and create your Reel."
                            } catch (error: Exception) {
                                status = "Could not read AI Reel plan: ${error.localizedMessage ?: "Invalid response"}"
                            }
                        }
                        is AIResult.ConfigurationRequired -> status = result.message
                        is AIResult.Error -> status = "AI script failed: ${result.message}"
                    }
                    aiGenerating = false
                }
            },
            enabled = !aiGenerating && topicPrompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (aiGenerating) CircularProgressIndicator() else Text("Generate Reel Script with AI")
        }
        if (generatedScenes.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("AI scene plan", style = MaterialTheme.typography.titleSmall)
                    Text(generatedScenes, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(
            "Free-first editor • processing on this Android phone",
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
                Text("• Optional phone-generated Hindi voice-over")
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
            placeholder = { Text("Yahan apna Hindi dialogue likhein…") },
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
                    val result = engine.synthesizeToFile(voiceover, Bundle(), audioFile, "mythikana_voiceover")
                    if (result == TextToSpeech.ERROR) {
                        exporting = false
                        status = "Phone could not create the voice-over file."
                    }
                }
            },
            enabled = selectedVideos.isNotEmpty() && !exporting && !aiGenerating,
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
            "AI script and scene planning use your configured Gemini API. The editor assembles your selected footage locally. Direct text-to-video model generation is not enabled; no paid provider is called. Use only footage and music you own or are licensed to use.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


private fun saveReelToGallery(context: android.content.Context, source: File): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, source.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MyThikana")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val destination = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
        resolver.openOutputStream(destination)?.use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
        } ?: throw IllegalStateException("Gallery output stream unavailable")
        val completed = ContentValues().apply {
            put(MediaStore.Video.Media.IS_PENDING, 0)
        }
        resolver.update(destination, completed, null, null)
        destination
    } catch (_: Exception) {
        resolver.delete(destination, null, null)
        null
    }
}

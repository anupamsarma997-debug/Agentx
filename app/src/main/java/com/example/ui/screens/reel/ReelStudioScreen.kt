package com.example.ui.screens.reel

import android.net.Uri
import android.os.Environment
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.media.LocalReelRenderer
import java.io.File

@Composable
fun ReelStudioScreen() {
    val context = LocalContext.current
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose a video from your phone to create a vertical Reel.") }
    var outputPath by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedVideo = uri
            outputPath = null
            status = "Video selected. Ready to create a 9:16 Reel."
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("MyThikana Reel Studio", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Free-first editor • Processing happens on this Android phone",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Automatic Reel formatting", style = MaterialTheme.typography.titleMedium)
                Text("• Convert landscape or portrait footage to vertical 9:16")
                Text("• Crop and scale to 1080 × 1920")
                Text("• Export MP4 locally without a video-generation subscription")
                Text("• Original audio is retained when supported by the source")
            }
        }
        OutlinedButton(
            onClick = { picker.launch(arrayOf("video/*")) },
            enabled = !exporting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Movie, contentDescription = null)
            Spacer(Modifier.height(0.dp))
            Text(if (selectedVideo == null) "Choose video" else "Choose another video")
        }
        selectedVideo?.let {
            Text("Source video selected", style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val input = selectedVideo ?: return@Button
                val movieDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: context.cacheDir
                val output = File(movieDir, "mythikana_reel_${System.currentTimeMillis()}.mp4")
                exporting = true
                status = "Creating vertical Reel on this phone… Keep the app open until export finishes."
                LocalReelRenderer(context).exportVerticalReel(
                    inputUri = input,
                    outputFile = output,
                    onCompleted = { file ->
                        exporting = false
                        outputPath = file.absolutePath
                        status = "Reel exported successfully. It is saved in the app's Movies folder."
                    },
                    onError = { message ->
                        exporting = false
                        status = "Export failed: $message"
                    }
                )
            },
            enabled = selectedVideo != null && !exporting,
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
            "AI video generation is a separate provider step. No paid provider is enabled by default; this editor never pretends that an AI clip was generated.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

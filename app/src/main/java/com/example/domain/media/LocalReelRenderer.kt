package com.example.domain.media

import android.content.Context
import android.net.Uri
import android.text.SpannableString
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

/**
 * Free-first on-device Reel renderer.
 * Joins selected clips, formats them to vertical 9:16, burns in a caption and
 * optionally mixes a locally synthesized voice-over. No cloud video API is used.
 */
@OptIn(UnstableApi::class)
class LocalReelRenderer(context: Context) {
    private val appContext = context.applicationContext

    fun exportVerticalReel(
        inputUris: List<Uri>,
        caption: String,
        voiceoverUri: Uri?,
        outputFile: File,
        onCompleted: (File) -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (inputUris.isEmpty()) {
            onFailure("Choose at least one video clip.")
            return
        }
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        try {
            val presentation = Presentation.createForWidthAndHeight(
                1080,
                1920,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
            val videoEffects = mutableListOf<androidx.media3.common.Effect>(presentation)
            if (caption.isNotBlank()) {
                videoEffects.add(OverlayEffect(listOf(TextOverlay.createStaticTextOverlay(SpannableString(caption)))))
            }

            val editedClips = inputUris.map { uri ->
                EditedMediaItem.Builder(MediaItem.fromUri(uri))
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()
            }
            val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedClips)
            val sequences = mutableListOf(videoSequence)

            if (voiceoverUri != null) {
                val voiceover = EditedMediaItem.Builder(MediaItem.fromUri(voiceoverUri)).build()
                sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(voiceover)))
            }

            val composition = Composition.Builder(sequences).build()
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (outputFile.exists() && outputFile.length() > 0L) {
                        onCompleted(outputFile)
                    } else {
                        onFailure("Export completed but no MP4 file was created.")
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    outputFile.delete()
                    onFailure(exportException.localizedMessage ?: "Video export failed.")
                }
            }

            Transformer.Builder(appContext)
                .addListener(listener)
                .build()
                .start(composition, outputFile.absolutePath)
        } catch (error: Exception) {
            outputFile.delete()
            onFailure(error.localizedMessage ?: "Could not start Reel export.")
        }
    }
}

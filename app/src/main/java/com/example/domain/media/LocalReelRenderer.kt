package com.example.domain.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Effects
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

/**
 * Free-first on-device Reel renderer.
 *
 * It performs real local media processing; it does not call a paid cloud video API.
 * AI-generated clips are supplied by a separate provider adapter when configured.
 */
@OptIn(UnstableApi::class)
class LocalReelRenderer(context: Context) {
    private val appContext = context.applicationContext

    fun exportVerticalReel(
        inputUri: Uri,
        outputFile: File,
        onCompleted: (File) -> Unit,
        onFailure: (String) -> Unit
    ) {
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val presentation = Presentation.createForWidthAndHeight(
            1080,
            1920,
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        )
        val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(inputUri))
            .setEffects(Effects(emptyList(), listOf(presentation)))
            .build()

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                if (outputFile.exists() && outputFile.length() > 0L) {
                    onCompleted(outputFile)
                } else {
                    onFailure("Export reported completion but no MP4 file was created.")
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

        try {
            Transformer.Builder(appContext)
                .addListener(listener)
                .build()
                .start(editedItem, outputFile.absolutePath)
        } catch (error: Exception) {
            outputFile.delete()
            onFailure(error.localizedMessage ?: "Could not start video export.")
        }
    }
}

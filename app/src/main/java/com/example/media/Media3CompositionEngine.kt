package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Spannable
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.RemixProject
import com.example.model.TimelineSlot
import com.example.model.ZoomEffect
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@OptIn(UnstableApi::class)
object Media3CompositionEngine {

    fun buildComposition(project: RemixProject): Composition {
        val validSlots = project.slots.filter { it.sourceUriString.isNotBlank() }
        val colorMood = project.colorMoodEnum
        val placement = project.captionPlacementEnum

        val editedItems = validSlots.map { slot ->
            buildEditedMediaItem(slot, colorMood, placement)
        }

        val sequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
        return Composition.Builder(sequence).build()
    }

    private fun buildEditedMediaItem(
        slot: TimelineSlot,
        colorMood: ColorMood,
        placement: CaptionPlacement,
    ): EditedMediaItem {
        val startMs = slot.trimStartMs.coerceAtLeast(0L)
        val endMs = slot.trimEndMs.coerceAtLeast(startMs + 350L)

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(slot.sourceUriString))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()

        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<androidx.media3.common.audio.AudioProcessor>()

        // Normalize every clip to 9:16 vertical aspect ratio and 1080p height
        videoEffects.add(
            Presentation.createForAspectRatio(
                9f / 16f,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        )

        // Motion effects
        val clipDurationUs = ((endMs - startMs).coerceAtLeast(350L)) * 1000f
        when (slot.zoomEnum) {
            ZoomEffect.ZOOM_IN -> {
                videoEffects.add(
                    MatrixTransformation { presentationTimeUs ->
                        val progress = (presentationTimeUs / clipDurationUs).coerceIn(0f, 1f)
                        val scale = 1.0f + (0.18f * progress)
                        Matrix().apply { postScale(scale, scale) }
                    }
                )
            }
            ZoomEffect.PUNCH_PULSE -> {
                videoEffects.add(
                    MatrixTransformation { presentationTimeUs ->
                        val progress = (presentationTimeUs / 350_000f).coerceIn(0f, 1f)
                        val scale = 1.14f - (0.14f * progress)
                        Matrix().apply { postScale(scale, scale) }
                    }
                )
            }
            ZoomEffect.SLOW_PAN -> {
                videoEffects.add(
                    MatrixTransformation { presentationTimeUs ->
                        val progress = (presentationTimeUs / clipDurationUs).coerceIn(0f, 1f)
                        val tx = -0.05f + (0.10f * progress)
                        Matrix().apply {
                            postScale(1.10f, 1.10f)
                            postTranslate(tx, 0f)
                        }
                    }
                )
            }
            ZoomEffect.NONE -> Unit
        }

        // Color mood grading
        when (colorMood) {
            ColorMood.WARM_POP -> {
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.08f)
                        .setGreenScale(1.02f)
                        .setBlueScale(0.92f)
                        .build()
                )
                videoEffects.add(Contrast(0.10f))
            }
            ColorMood.COOL_CINEMA -> {
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(0.93f)
                        .setGreenScale(1.0f)
                        .setBlueScale(1.10f)
                        .build()
                )
                videoEffects.add(Contrast(0.14f))
            }
            ColorMood.HIGH_CONTRAST -> {
                videoEffects.add(Contrast(0.24f))
            }
            ColorMood.NEUTRAL -> Unit
        }

        // Speed ramp if significantly different from 1.0x
        val speed = slot.speedMultiplier.coerceIn(0.5, 2.0).toFloat()
        if (abs(speed - 1.0f) > 0.05f) {
            val speedProvider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = speed
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
            }
            videoEffects.add(SpeedChangeEffect(speedProvider))
            audioProcessors.add(SpeedChangingAudioProcessor(speedProvider))
        }

        // Burned-in kinetic caption overlay
        if (slot.overlayCaption.isNotBlank()) {
            val anchorY = when (placement) {
                CaptionPlacement.TOP -> 0.56f
                CaptionPlacement.CENTER -> 0.0f
                CaptionPlacement.BOTTOM -> -0.56f
            }
            val captionSpan = SpannableString("  ${slot.overlayCaption.trim()}  ").apply {
                setSpan(
                    ForegroundColorSpan(AndroidColor.WHITE),
                    0,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                setSpan(
                    BackgroundColorSpan(AndroidColor.argb(185, 11, 13, 18)),
                    0,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                setSpan(
                    StyleSpan(Typeface.BOLD),
                    0,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                setSpan(
                    RelativeSizeSpan(1.45f),
                    0,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            val overlaySettings = StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(0f, anchorY)
                .setOverlayFrameAnchor(0f, 0f)
                .build()
            val textOverlay = TextOverlay.createStaticTextOverlay(captionSpan, overlaySettings)
            videoEffects.add(OverlayEffect(listOf(textOverlay)))
        }

        val totalSourceUs = max(slot.clipDurationMs, endMs).coerceAtLeast(500L) * 1000L
        return EditedMediaItem.Builder(mediaItem)
            .setDurationUs(totalSourceUs)
            .setEffects(Effects(audioProcessors, videoEffects))
            .build()
    }

    fun exportProjectToMp4(
        context: Context,
        project: RemixProject,
        onProgress: (Int) -> Unit,
        onComplete: (contentUri: String, displayName: String) -> Unit,
        onError: (String) -> Unit,
    ): Transformer? {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.title
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(28)
            .ifBlank { "CutSync_Reel" }
        val displayName = "${safeName}_${System.currentTimeMillis()}.mp4"
        val tempOutputFile = File(exportsDir, displayName)
        if (tempOutputFile.exists()) {
            tempOutputFile.delete()
        }

        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var isFinished = false

        val composition = buildComposition(project)

        lateinit var transformer: Transformer
        val progressRunnable = object : Runnable {
            override fun run() {
                if (isFinished) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED && !isFinished) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }

        transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    isFinished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    onProgress(100)
                    val publishedUri = publishToMediaStoreOrProvider(
                        context = context,
                        sourceFile = tempOutputFile,
                        displayName = displayName
                    )
                    onComplete(publishedUri.toString(), displayName)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    isFinished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    onError(
                        exportException.localizedMessage
                            ?: "Video export failed due to an unsupported clip format."
                    )
                }
            })
            .build()

        return try {
            transformer.start(composition, tempOutputFile.absolutePath)
            mainHandler.postDelayed(progressRunnable, 250L)
            transformer
        } catch (e: Exception) {
            isFinished = true
            mainHandler.removeCallbacks(progressRunnable)
            onError(e.localizedMessage ?: "Unable to start MP4 export for the selected clips.")
            null
        }
    }

    private fun publishToMediaStoreOrProvider(
        context: Context,
        sourceFile: File,
        displayName: String,
    ): Uri {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/CutSync")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    sourceFile
                )

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                sourceFile
            )
        }
    }
}

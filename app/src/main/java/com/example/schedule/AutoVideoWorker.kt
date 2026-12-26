package com.example.schedule

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.AiScriptRepository
import com.example.data.DailyTrendsRepository
import com.example.model.BackdropTheme
import com.example.model.DailyVariationEngine
import com.example.model.HookAngle
import com.example.model.ScriptFormatter
import com.example.model.StageLayout
import com.example.model.StudioPalettes
import com.example.model.VoiceoverProfile
import com.example.render.VideoExporter
import com.example.util.ExportShareHelper
import java.util.UUID

private const val TAG = "AutoVideoWorker"
private const val CHANNEL_ID = "trend_factory_auto_saved"

class AutoVideoWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val slotId = inputData.getString(KEY_SLOT_ID) ?: "scheduled"
        val slotLabel = inputData.getString(KEY_SLOT_LABEL) ?: "Scheduled"
        val shouldReschedule = inputData.getBoolean(KEY_RESCHEDULE_AFTER, false)

        val config = AutoScheduleStore.loadConfig(context)
        if (shouldReschedule && config.masterEnabled) {
            AutoVideoScheduler.syncSchedules(context, config)
        }

        val runIndex = AutoScheduleStore.incrementAndGetRotationIndex(context)
        val trendsRepo = DailyTrendsRepository()
        val pickedTrend = trendsRepo.pickFreshUnusedTopic(
            context = context,
            language = config.language,
            fixedCategory = config.fixedCategory,
            rotationIndex = runIndex
        )
        val recipe = if (config.dailyVarietyMode) {
            DailyVariationEngine.recipeForCategory(
                category = pickedTrend.category,
                nowMillis = System.currentTimeMillis(),
                slotSeed = runIndex,
                paletteCount = StudioPalettes.size
            )
        } else {
            null
        }

        val palette = StudioPalettes[(recipe?.paletteIndex ?: (runIndex % StudioPalettes.size)) % StudioPalettes.size]
        val activeStyle = recipe?.style ?: config.style
        val activeBackdrop = recipe?.backdropTheme ?: BackdropTheme.COSMIC_GLOW
        val activeLayout = recipe?.stageLayout ?: StageLayout.DUAL_HOSTS
        val activeAngle = recipe?.hookAngle ?: HookAngle.CURIOSITY_HOOK
        val appPrefs = com.example.settings.AppSettingsStore.load(context)
        val savedNouns = if (appPrefs.autoNouns) {
            com.example.model.VideoNouns.autoGenerate(
                category = pickedTrend.category,
                topic = pickedTrend.title,
                maxCount = 5,
                seed = runIndex
            )
        } else {
            com.example.settings.AppSettingsStore.loadCustomNouns(context)
        }
        val activeMotif = DailyVariationEngine.motifForCategoryAndTopic(
            pickedTrend.category,
            pickedTrend.title,
            savedNouns
        )

        val voiceProfile = when (config.voiceMode) {
            AutoVoiceMode.FRIENDLY_BOY -> VoiceoverProfile.FRIENDLY_BOY
            AutoVoiceMode.FRIENDLY_GIRL -> VoiceoverProfile.FRIENDLY_GIRL
            AutoVoiceMode.ALTERNATE -> if (recipe != null) {
                recipe.voiceoverProfile
            } else if (runIndex % 2 == 0) {
                VoiceoverProfile.FRIENDLY_BOY
            } else {
                VoiceoverProfile.FRIENDLY_GIRL
            }
        }

        val lookLabel = "${activeBackdrop.shortLabel} • ${activeMotif.label} • ${activeStyle.shortLabel} • ${activeAngle.label}"

        return try {
            setProgress(workDataOf(KEY_PROGRESS_PCT to 5, KEY_PROGRESS_LABEL to "Picking today's fresh topic…"))

            val script = if (config.scriptSource == AutoScriptSource.GEMINI_WITH_FALLBACK) {
                runCatching {
                    AiScriptRepository().generateScriptAndStoryboard(
                        category = pickedTrend.category,
                        topic = pickedTrend.title,
                        durationSeconds = config.durationSeconds,
                        language = config.language,
                        style = activeStyle,
                        voiceoverProfile = voiceProfile,
                        videoFormat = config.videoFormat,
                        hookAngle = activeAngle,
                        existingDraft = "",
                        customNouns = savedNouns,
                        onProgress = { }
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Gemini AI unavailable during scheduled run; using fast template fallback", err)
                }.getOrNull()
            } else {
                null
            } ?: ScriptFormatter.buildTemplateScript(
                topic = pickedTrend.title,
                durationSeconds = config.durationSeconds,
                language = config.language,
                style = activeStyle,
                voiceoverProfile = voiceProfile,
                hookAngle = activeAngle
            )

            setProgress(workDataOf(KEY_PROGRESS_PCT to 15, KEY_PROGRESS_LABEL to "Rendering fresh look…"))

            val outputFile = VideoExporter.exportMp4(
                context = context,
                title = script.title,
                category = pickedTrend.category,
                durationSeconds = config.durationSeconds,
                style = activeStyle,
                palette = palette,
                scenes = script.scenes,
                activeVoiceover = voiceProfile,
                videoFormat = config.videoFormat,
                backdropTheme = activeBackdrop,
                stageLayout = activeLayout,
                autoThemeChange = config.dailyVarietyMode,
                customNouns = savedNouns,
                onProgress = { progress ->
                    val pct = (15 + (progress * 80f).toInt()).coerceIn(15, 95)
                    setProgressAsync(workDataOf(KEY_PROGRESS_PCT to pct, KEY_PROGRESS_LABEL to "Rendering MP4… $pct%"))
                }
            )

            setProgress(workDataOf(KEY_PROGRESS_PCT to 97, KEY_PROGRESS_LABEL to "Saving to Gallery…"))

            val savedResult = ExportShareHelper.saveVideoToGallery(
                context = context,
                sourceFile = outputFile,
                formatSlug = "${config.videoFormat.name.lowercase()}_$slotId"
            )

            val savedLocation = savedResult?.locationLabel ?: outputFile.name
            val record = AutoRunRecord(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                slotLabel = slotLabel,
                topic = script.title,
                category = pickedTrend.category,
                formatLabel = "${config.videoFormat.shortLabel} (${config.videoFormat.ratioLabel})",
                voiceLabel = voiceProfile.label,
                usedAi = script.isAiGenerated,
                success = true,
                savedLocation = savedLocation,
                savedUri = savedResult?.uri?.toString(),
                lookLabel = lookLabel
            )
            AutoScheduleStore.appendHistory(context, record)
            postNotification(
                context = context,
                title = context.getString(R.string.auto_notif_saved_title),
                body = "${record.slotLabel} • ${record.topic} → $savedLocation",
                videoUri = savedResult?.uri
            )
            Result.success(workDataOf(KEY_PROGRESS_PCT to 100))
        } catch (e: Exception) {
            Log.e(TAG, "Scheduled auto video generation failed", e)
            val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Auto export failed"
            val record = AutoRunRecord(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                slotLabel = slotLabel,
                topic = pickedTrend.title,
                category = pickedTrend.category,
                formatLabel = "${config.videoFormat.shortLabel} (${config.videoFormat.ratioLabel})",
                voiceLabel = voiceProfile.label,
                usedAi = false,
                success = false,
                savedLocation = null,
                savedUri = null,
                lookLabel = lookLabel,
                errorMessage = errMsg
            )
            AutoScheduleStore.appendHistory(context, record)
            postNotification(
                context = context,
                title = context.getString(R.string.auto_notif_failed_title),
                body = "$slotLabel • $errMsg",
                videoUri = null
            )
            Result.failure(workDataOf(KEY_ERROR_MESSAGE to errMsg))
        }
    }

    private fun postNotification(
        context: Context,
        title: String,
        body: String,
        videoUri: Uri?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureNotificationChannel(context)

        val contentIntent = if (videoUri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(videoUri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            (System.currentTimeMillis() and 0x7FFF).toInt(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify((System.currentTimeMillis() and 0x7FFF).toInt(), notification)
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.auto_notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.auto_notif_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val KEY_SLOT_ID = "slot_id"
        const val KEY_SLOT_LABEL = "slot_label"
        const val KEY_RESCHEDULE_AFTER = "reschedule_after"
        const val KEY_PROGRESS_PCT = "progress_pct"
        const val KEY_PROGRESS_LABEL = "progress_label"
        const val KEY_ERROR_MESSAGE = "error_message"
    }
}

package com.example.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object AutoVideoScheduler {

    const val ACTION_AUTO_SLOT = "com.aistudio.trendvid.kpxqmw.ACTION_AUTO_SLOT"
    const val EXTRA_SLOT_ID = "extra_slot_id"
    const val EXTRA_SLOT_LABEL = "extra_slot_label"

    const val UNIQUE_WORK_IMMEDIATE = "auto_video_run_now"
    private const val UNIQUE_WORK_SAFETY_NET = "auto_video_next_slot_fallback"
    const val WORK_TAG_AUTO = "trend_factory_auto_video"

    /**
     * Schedules all enabled daily time slots using Play-policy compliant inexact wakeup alarms
     * (`setAndAllowWhileIdle`) plus a WorkManager safety-net task for the next upcoming slot.
     */
    fun syncSchedules(context: Context, config: AutoScheduleConfig = AutoScheduleStore.loadConfig(context)) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val workManager = WorkManager.getInstance(appContext)

        // Cancel existing slot alarms first
        config.slots.forEach { slot ->
            alarmManager?.cancel(buildSlotPendingIntent(appContext, slot))
        }

        if (!config.masterEnabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_SAFETY_NET)
            return
        }

        val now = System.currentTimeMillis()
        config.slots.filter { it.enabled }.forEach { slot ->
            val triggerAt = computeNextTriggerMillis(slot.hour, slot.minute, now)
            alarmManager?.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                buildSlotPendingIntent(appContext, slot)
            )
        }

        // Safety-net WorkManager request for the nearest enabled slot
        val next = findNextScheduledSlot(config, now)
        if (next != null) {
            val (nextSlot, nextMillis) = next
            val delayMs = (nextMillis - now).coerceAtLeast(15_000L)
            val fallbackRequest = OneTimeWorkRequestBuilder<AutoVideoWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        AutoVideoWorker.KEY_SLOT_ID to nextSlot.id,
                        AutoVideoWorker.KEY_SLOT_LABEL to nextSlot.formattedTime(),
                        AutoVideoWorker.KEY_RESCHEDULE_AFTER to true
                    )
                )
                .addTag(WORK_TAG_AUTO)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_WORK_SAFETY_NET,
                ExistingWorkPolicy.REPLACE,
                fallbackRequest
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_SAFETY_NET)
        }
    }

    fun enqueueSlotNow(context: Context, slotId: String, slotLabel: String) {
        val appContext = context.applicationContext
        val request = OneTimeWorkRequestBuilder<AutoVideoWorker>()
            .setInputData(
                workDataOf(
                    AutoVideoWorker.KEY_SLOT_ID to slotId,
                    AutoVideoWorker.KEY_SLOT_LABEL to slotLabel,
                    AutoVideoWorker.KEY_RESCHEDULE_AFTER to true
                )
            )
            .addTag(WORK_TAG_AUTO)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            "auto_video_slot_$slotId",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun runNow(context: Context) {
        val appContext = context.applicationContext
        val request = OneTimeWorkRequestBuilder<AutoVideoWorker>()
            .setInputData(
                workDataOf(
                    AutoVideoWorker.KEY_SLOT_ID to "manual_now",
                    AutoVideoWorker.KEY_SLOT_LABEL to "Manual Run",
                    AutoVideoWorker.KEY_RESCHEDULE_AFTER to false
                )
            )
            .addTag(WORK_TAG_AUTO)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            UNIQUE_WORK_IMMEDIATE,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    private fun buildSlotPendingIntent(context: Context, slot: ScheduleSlot): PendingIntent {
        val intent = Intent(context, AutoVideoAlarmReceiver::class.java).apply {
            action = ACTION_AUTO_SLOT
            putExtra(EXTRA_SLOT_ID, slot.id)
            putExtra(EXTRA_SLOT_LABEL, slot.formattedTime())
        }
        return PendingIntent.getBroadcast(
            context,
            slot.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

package com.example.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AutoVideoAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                AutoVideoScheduler.syncSchedules(appContext)
            }

            AutoVideoScheduler.ACTION_AUTO_SLOT -> {
                val config = AutoScheduleStore.loadConfig(appContext)
                if (!config.masterEnabled) return

                val slotId = intent.getStringExtra(AutoVideoScheduler.EXTRA_SLOT_ID) ?: return
                val slot = config.slots.firstOrNull { it.id == slotId }
                if (slot == null || !slot.enabled) {
                    AutoVideoScheduler.syncSchedules(appContext, config)
                    return
                }
                val slotLabel = intent.getStringExtra(AutoVideoScheduler.EXTRA_SLOT_LABEL)
                    ?: slot.formattedTime()

                // Trigger background MP4 render + Gallery save via WorkManager
                AutoVideoScheduler.enqueueSlotNow(appContext, slot.id, slotLabel)

                // Immediately arm the next day's alarm & safety-net job
                AutoVideoScheduler.syncSchedules(appContext, config)
            }
        }
    }
}

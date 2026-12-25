package com.github.nrfr

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Schedules a job to silently re-apply the saved value once Shizuku is up. */
class BootReapplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val value = context.getSharedPreferences("s", Context.MODE_PRIVATE).getInt("v", 0)
        if (value == 0) return
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val job = JobInfo.Builder(9001, ComponentName(context, ReapplyJobService::class.java))
            .setMinimumLatency(5_000L)
            .setOverrideDeadline(10 * 60_000L)
            .setPersisted(true)
            .build()
        scheduler.schedule(job)
    }
}

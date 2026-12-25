package com.github.nrfr

import android.app.job.JobParameters
import android.app.job.JobService
import com.github.nrfr.manager.ShizukuHelper
import com.github.nrfr.manager.SmsThreshold
import rikka.shizuku.Shizuku

/** Runs once per boot: waits for Shizuku, re-applies the saved value, then stops. */
class ReapplyJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val value = getSharedPreferences("s", MODE_PRIVATE).getInt("v", 0)
        if (value == 0) return false
        Shizuku.addBinderReceivedListenerSticky {
            Thread {
                runCatching {
                    if (ShizukuHelper.hasPermission() && SmsThreshold.read(this).value != value) {
                        SmsThreshold.apply(this, value)
                    }
                }
                jobFinished(params, false)
            }.start()
        }
        return true
    }

    override fun onStopJob(params: JobParameters?) = false
}

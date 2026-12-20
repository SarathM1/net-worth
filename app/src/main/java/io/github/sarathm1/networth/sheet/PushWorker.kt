package io.github.sarathm1.networth.sheet

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.sarathm1.networth.networthApp
import java.util.concurrent.TimeUnit

/** Pushes to the Sheet once the phone is online, retrying with back-off; saving never waits for it. */
class PushWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (applicationContext.networthApp.mirror.push()) {
        PushResult.Done -> Result.success()
        PushResult.TryAgain -> Result.retry()
        PushResult.SignInNeeded, PushResult.Stopped -> Result.success() // waits for the owner; the dashboard asks them
    }

    companion object {
        /** Queued after any run in progress, so the newest change is always pushed. */
        fun schedule(context: Context) {
            val work = OneTimeWorkRequestBuilder<PushWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("push-to-sheet", ExistingWorkPolicy.APPEND_OR_REPLACE, work)
        }
    }
}

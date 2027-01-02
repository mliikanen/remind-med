package com.mikonoma.remindmed.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mikonoma.remindmed.graph
import java.time.Duration

/** Syncs once. Android starts it, with the app if needed. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = if (applicationContext.graph.accounts?.sync?.now() != false) Result.success() else Result.retry()
}

class WorkManagerJobs(private val context: Context) : SyncJobs {
    private val manager get() = WorkManager.getInstance(context)
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun soon() {
        val work = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).build()
        // One that is running may have passed the newest change already. Sending something twice does no harm.
        manager.enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, work)
    }

    override fun regularly() {
        val work = PeriodicWorkRequestBuilder<SyncWorker>(Duration.ofHours(1)).setConstraints(online).build()
        manager.enqueueUniquePeriodicWork(REGULARLY, ExistingPeriodicWorkPolicy.KEEP, work)
    }

    override fun stop() {
        manager.cancelUniqueWork(SOON)
        manager.cancelUniqueWork(REGULARLY)
    }

    private companion object {
        const val SOON = "sync-soon"
        const val REGULARLY = "sync-regularly"
    }
}

package com.mikonoma.remindmed.sync

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo.State
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.mikonoma.remindmed.graph
import com.mikonoma.remindmed.screens.AppAtNoon
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

/** The jobs as Android gets them. What a sync does is in [SyncTest]. */
@RunWith(RobolectricTestRunner::class)
@Config(application = AppAtNoon::class, sdk = [36])
class WorkManagerJobsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val jobs = WorkManagerJobs(app)
    private val manager get() = WorkManager.getInstance(app)

    private fun jobs(name: String) = manager.getWorkInfosForUniqueWork(name).get(10, TimeUnit.SECONDS)

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())

    @After
    fun tearDown() = WorkManagerTestInitHelper.closeWorkDatabase()

    @Test
    fun `a sync after a change waits for a connection, and there is only one`() {
        repeat(3) { jobs.soon() }
        val job = jobs("sync-soon").single()
        assertEquals(State.ENQUEUED, job.state)
        assertEquals(NetworkType.CONNECTED, job.constraints.requiredNetworkType)
        checkNotNull(WorkManagerTestInitHelper.getTestDriver(app)).setAllConstraintsMet(job.id)
        val deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos()
        while (jobs("sync-soon").single().state != State.SUCCEEDED && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(State.SUCCEEDED, jobs("sync-soon").single().state)
    }

    @Test
    fun `the regular one is hourly, and keeps its rhythm`() {
        repeat(2) { jobs.regularly() }
        val job = jobs("sync-regularly").single()
        assertEquals(NetworkType.CONNECTED, job.constraints.requiredNetworkType)
        assertEquals(Duration.ofHours(1).toMillis(), job.periodicityInfo?.repeatIntervalMillis)
    }

    @Test
    fun `signing out cancels both`() {
        jobs.soon()
        jobs.regularly()
        jobs.stop()
        assertEquals(listOf(State.CANCELLED, State.CANCELLED), (jobs("sync-soon") + jobs("sync-regularly")).map { it.state })
    }

    @Test
    fun `the app itself starts without WorkManager's own initializer`() {
        assertEquals(true, app is Configuration.Provider)
        assertEquals(AccountState.SignedOut(), app.graph.accountsOnScreen.state.value)
    }
}

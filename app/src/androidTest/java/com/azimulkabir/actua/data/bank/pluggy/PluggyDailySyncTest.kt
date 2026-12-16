package com.azimulkabir.actua.data.bank.pluggy

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PluggyDailySyncTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    @Test fun scheduleCreatesOneDailyConnectedJobAndCancelRemovesIt() {
        PluggyDailySync.schedule(context)
        PluggyDailySync.schedule(context)

        val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork(PluggyDailySync.WORK_NAME).get()
        val info = work.single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
        assertEquals(TimeUnit.HOURS.toMillis(24), info.periodicityInfo!!.repeatIntervalMillis)

        PluggyDailySync.cancel(context)
        val after = WorkManager.getInstance(context).getWorkInfosForUniqueWork(PluggyDailySync.WORK_NAME).get()
        assertTrue(after.all { it.state == WorkInfo.State.CANCELLED })
    }
}

package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class BankSyncLockTest {
    @Test fun twoBankSyncsNeverOverlap() {
        val inside = AtomicInteger()
        val maxInside = AtomicInteger()
        val start = CountDownLatch(1)
        val workers = List(4) {
            thread {
                start.await()
                BankSyncLock.withLock {
                    maxInside.accumulateAndGet(inside.incrementAndGet(), ::maxOf)
                    Thread.sleep(50)
                    inside.decrementAndGet()
                }
            }
        }
        start.countDown()
        workers.forEach { it.join() }
        assertEquals(1, maxInside.get())
    }
}

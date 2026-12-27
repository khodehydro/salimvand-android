package com.hydro.salimvand

import com.hydro.salimvand.data.runCatchingSync
import com.hydro.salimvand.data.runIndependentSyncChains
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class SyncConcurrencyTest {

    @Test
    fun `دو زنجیره همزمان اجرا می‌شوند و سقف دو باقی می‌ماند`() = runBlocking {
        val active = AtomicInteger()
        val maximum = AtomicInteger()
        val completed = AtomicInteger()

        suspend fun chain() {
            val current = active.incrementAndGet()
            maximum.updateAndGet { previous -> maxOf(previous, current) }
            delay(80)
            completed.incrementAndGet()
            active.decrementAndGet()
        }

        runIndependentSyncChains(first = { chain() }, second = { chain() })

        assertEquals(2, maximum.get())
        assertEquals(2, completed.get())
    }

    @Test
    fun `خطای یک زنجیره زنجیره دیگر را متوقف نمی‌کند`() = runBlocking {
        var secondFinished = false
        val errors = mutableListOf<String>()

        runIndependentSyncChains(
            first = { error("first failed") },
            second = { secondFinished = true },
            onError = { chain, _ -> errors += chain }
        )

        assertTrue(secondFinished)
        assertEquals(listOf("first"), errors)
    }

    @Test
    fun `CancellationException داخل runCatchingSync بلعیده نمی‌شود`() = runBlocking {
        var caught: Throwable? = null
        try {
            runCatchingSync<Unit> { throw CancellationException() }
        } catch (e: CancellationException) {
            caught = e
        }
        assertTrue(caught != null)
    }
}

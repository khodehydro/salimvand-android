package com.hydro.salimvand.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** runCatching برای بلاک suspend؛ CancellationException هرگز به failure تبدیل نمی‌شود. */
suspend fun <T> runCatchingSync(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

/**
 * دو زنجیرهٔ مستقل sync با سقف دقیق دو coroutine.
 * خطای عادی یکی زنجیره با onError ثبت می‌شود و زنجیرهٔ دیگر را cancel نمی‌کند.
 */
suspend fun runIndependentSyncChains(
    first: suspend () -> Unit,
    second: suspend () -> Unit,
    onError: (String, Throwable) -> Unit = { _, _ -> }
) = coroutineScope {
    val firstChain = async {
        try {
            first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError("first", e)
        }
    }
    val secondChain = async {
        try {
            second()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError("second", e)
        }
    }
    firstChain.await()
    secondChain.await()
}

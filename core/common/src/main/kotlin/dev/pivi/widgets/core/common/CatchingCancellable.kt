package dev.pivi.widgets.core.common

import kotlin.coroutines.cancellation.CancellationException

/**
 * [runCatching] for suspending code at a source boundary: failures become a [Result], but
 * cancellation still propagates, which plain `runCatching` would swallow.
 */
public suspend fun <T> catchingCancellable(block: suspend () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (e: CancellationException) {
    throw e
  } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    Result.failure(e)
  }

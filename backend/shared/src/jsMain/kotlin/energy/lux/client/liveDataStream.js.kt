package energy.lux.client

import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import js.iterable.AsyncIterable
import js.symbol.Symbol
import kotlin.coroutines.cancellation.CancellationException
import kotlin.js.JsExport
import kotlin.js.Promise
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.promise

/**
 * Bridges [LiveClient.liveData]'s Kotlin `Flow` to a JavaScript `AsyncIterable` (`Symbol.asyncIterator`)
 * so TypeScript callers can consume the stream with `for await (const event of streamLiveData(...))`.
 *
 * Breaking out of the `for await` loop invokes `return()` on the iterator, which cancels the collecting
 * coroutine and closes the underlying SSE connection.
 */
@JsExport
fun streamLiveData(
    client: LiveClient,
    dataset: String,
    request: LiveDataRequest,
): AsyncIterable<LiveDataEvent> {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val channel = Channel<LiveDataEvent>(Channel.BUFFERED)

    val job = scope.launch {
        try {
            client.liveData(dataset, request).collect { event ->
                channel.send(event)
            }
            channel.close()
        } catch (e: CancellationException) {
            channel.close()
            throw e
        } catch (e: Throwable) {
            channel.close(e)
        }
    }

    val iterator: dynamic = object {}
    iterator.next = {
        scope.promise {
            val result = channel.receiveCatching()
            if (result.isClosed) {
                result.exceptionOrNull()?.let { throw it }
                doneResult()
            } else {
                yieldResult(result.getOrThrow())
            }
        }
    }
    iterator["return"] = {
        job.cancel()
        channel.close()
        scope.cancel()
        Promise.resolve<Any?>(doneResult())
    }
    iterator[Symbol.asyncIterator] = { iterator }

    return iterator.unsafeCast<AsyncIterable<LiveDataEvent>>()
}

private fun yieldResult(value: LiveDataEvent): dynamic {
    val result: dynamic = object {}
    result.done = false
    result.value = value
    return result
}

private fun doneResult(): dynamic {
    val result: dynamic = object {}
    result.done = true
    result.value = undefined
    return result
}

package com.appfitness.android.ai

import android.content.Context
import com.appfitness.android.data.AiKeys
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.Pending
import com.appfitness.android.logic.AiParser
import com.appfitness.android.logic.Retry
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** One running request per key. Cancel of await() does not cancel the request. */
class InFlight<T>(private val scope: CoroutineScope) {
    private val map = ConcurrentHashMap<String, Deferred<T>>()

    fun run(key: String, block: suspend () -> T): Deferred<T> {
        val d = map.computeIfAbsent(key) { scope.async(start = CoroutineStart.LAZY) { block() } }
        d.invokeOnCompletion { map.remove(key, d) }
        d.start()
        return d
    }
}

/** rowId - the pending row that holds this request, null for a cache hit. */
class Tracked(val rowId: Long?, val answer: AiAnswer?, val error: AiException?)

object AiRunner {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queued = InFlight<AiAnswer>(scope)
    private val screen = InFlight<Tracked>(scope)

    /** The Application class completes this after it cleaned old "sending" rows. */
    val ready = CompletableDeferred<Unit>()

    /** For AiQueueWorker: the worker owns its row. */
    fun ask(app: Context, keys: AiKeys, req: AiRequest, swapBusy: Boolean = false): Deferred<AiAnswer> =
        queued.run(req.cacheKey) {
            ready.await()
            AiQueue.ask(app, keys, req, swapBusy)
        }

    /** For the screen: the row is saved before the request, so a lost screen loses nothing. */
    fun askTracked(app: Context, keys: AiKeys, req: AiRequest, day: Long, meal: String): Deferred<Tracked> =
        screen.run(req.cacheKey) {
            ready.await()
            val dao = FoodDb.get(app).dao()
            val cached = if (req.useCache) dao.aiCached(req.cacheKey) else null
            if (cached != null) {
                return@run Tracked(null, AiAnswer(AiParser.parse(cached.json), cached.json, fromCache = true), null)
            }
            val now = System.currentTimeMillis()
            val id = dao.insertPending(
                Pending(
                    day = day, meal = meal, source = req.source.key, text = req.text, language = req.language,
                    cacheKey = req.cacheKey, useCache = req.useCache, state = "sending", attempts = 1,
                    since = now, nextTry = now, failure = null, detail = null, json = null,
                )
            )
            req.jpeg?.let { AiQueue.jpegFile(app, id).apply { parentFile?.mkdirs() }.writeBytes(it) }
            try {
                val a = AiQueue.ask(app, keys, req)
                if (a.result.items.isEmpty()) AiQueue.delete(app, id) else dao.pendingReady(id, a.json, null)
                Tracked(id, a, null)
            } catch (e: AiException) {
                when {
                    e.failure.retryable -> {
                        dao.pendingRetry(id, 1, System.currentTimeMillis() + Retry.delayMs(1), e.failure.name, e.message)
                        AiQueue.schedule(app)
                    }
                    e.failure.name == "NO_ANSWER" -> dao.pendingFailed(id, e.failure.name, e.message)
                    else -> AiQueue.delete(app, id)
                }
                Tracked(id, null, e)
            }
        }
}

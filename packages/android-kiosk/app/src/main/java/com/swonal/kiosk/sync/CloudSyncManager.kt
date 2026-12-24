package com.swonal.kiosk.sync

import com.swonal.kiosk.db.RestoreBundleDto
import com.swonal.kiosk.db.SwonalDatabase
import com.swonal.kiosk.db.applyPulledSync
import com.swonal.kiosk.db.TrainingProgram
import com.swonal.kiosk.db.SyncPushRequest
import com.swonal.kiosk.db.SyncPushResponse
import com.swonal.kiosk.db.collectSyncPushRequest
import com.swonal.kiosk.db.markAllLocalDataDirtyForInitialPush
import com.swonal.kiosk.db.countDirtySyncRows
import com.swonal.kiosk.db.markPushedClean
import com.swonal.kiosk.db.programTargetTemplateIds
import com.swonal.kiosk.db.queueProgramClockReplay
import com.swonal.kiosk.db.markProgramLinkedSessionsDirty
import com.swonal.kiosk.db.history.noteServerHistoryEditSync
import com.swonal.kiosk.engine.LocalWorkoutEngine
import com.swonal.kiosk.model.QueuedWorkoutPayload
import com.swonal.kiosk.model.SwonalJson
import com.swonal.kiosk.model.TelemetryFrame
import com.swonal.kiosk.net.SwonalPreferences
import com.swonal.kiosk.net.SwonalTlsConfig
import com.swonal.kiosk.net.SyncMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class ServerRestoreResult(val includesProgramState: Boolean)

/**
 * Optional Power-User Home / Cloud Server synchronization engine.
 * - Strictly background / non-blocking: local Kiosk workouts never stall when offline.
 * - Handles seamless legacy upgrade import, idempotent push, LWW/tombstone pull,
 *   24/7 offline MCP queued-workout retrieval, and live /ws/sync event forwarding.
 */
class CloudSyncManager(
    private val db: SwonalDatabase,
    private val engine: LocalWorkoutEngine,
    private val prefs: SwonalPreferences,
    private val scope: CoroutineScope,
    tlsConfig: SwonalTlsConfig? = null,
    httpClientOverride: OkHttpClient? = null,
    private val onStatusUpdate: (connected: Boolean, pendingCount: Int, lastSyncedAtMs: Long?, error: String?) -> Unit = { _, _, _, _ -> },
    private val onDataPulled: suspend () -> Unit = {},
    private val onWorkoutQueued: suspend (QueuedWorkoutPayload) -> Unit = {},
    private val catalogUnlocked: () -> Boolean = { true },
    private val onProtocolWarning: (String) -> Unit = { msg -> runCatching { android.util.Log.w(TAG, msg) } }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client: OkHttpClient = (httpClientOverride ?: OkHttpClient.Builder().apply {
        connectTimeout(5, TimeUnit.SECONDS)
        readTimeout(15, TimeUnit.SECONDS)
        writeTimeout(10, TimeUnit.SECONDS)
        pingInterval(20, TimeUnit.SECONDS)
        if (tlsConfig != null) {
            sslSocketFactory(tlsConfig.sslSocketFactory, tlsConfig.trustManager)
        }
    }.build()).newBuilder()
        .followRedirects(false).followSslRedirects(false)
        .addInterceptor { chain ->
            val request = chain.request()
            if (request.tag(Peer::class.java)?.current() != true) throw IOException("Sync settings changed")
            chain.proceed(request)
        }
        .addNetworkInterceptor { chain ->
            val request = chain.request()
            if (request.tag(Peer::class.java)?.current() != true) throw IOException("Sync settings changed")
            chain.proceed(request)
        }.build()

    // Catalog transfers run independently so a large download cannot delay workout or queue sync.
    private val catalogClient by lazy {
        client.newBuilder().followRedirects(false).followSslRedirects(false)
            .readTimeout(90, TimeUnit.SECONDS).writeTimeout(90, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.MINUTES).build()
    }
    @Volatile private var catalogJob: Job? = null
    private val syncMutex = Mutex()
    private val running = AtomicBoolean(false)
    private val lastTelemetrySentMs = AtomicLong(0L)

    @Volatile
    private var syncWs: WebSocket? = null
    @Volatile
    private var wsConnected = false
    @Volatile
    private var lastSyncedAtMs: Long? = null
    @Volatile
    private var periodicJob: Job? = null
    @Volatile
    private var wsLoopJob: Job? = null
    @Volatile
    private var debounceJob: Job? = null
    @Volatile
    private var warnedProtocolVersion: Int? = null

    private fun isEnabled(): Boolean =
        prefs.syncMode == SyncMode.SERVER_SYNC && prefs.syncServerUrl.trim().isNotBlank()

    private val lifecycle = AtomicLong()
    internal val lifecycleEpoch: Long get() = lifecycle.get()
    private fun capturePeer() = synchronized(prefs) { Peer() }

    // Reuse the paired, redirect-disabled client only for the selected server's catalog clip.
    internal fun catalogClipCalls(url: String): okhttp3.Call.Factory? {
        val peer = capturePeer()
        val path = url.removePrefix(peer.base)
        if (!peer.current() || !peer.safeTransport || path == url ||
            !path.matches(Regex("/media/program-[a-z0-9-]+[.]mp4"))) return null
        val clip = peer.pairedRequest(path).build()
        return object : okhttp3.Call.Factory {
            override fun newCall(request: Request): okhttp3.Call {
                // Keep range seeks, but pin every call to the original clip and credentials.
                val builder = clip.newBuilder()
                request.header("Range")?.let { builder.header("Range", it) }
                return catalogClient.newCall(builder.build())
            }
        }
    }

    // Never read live credentials while building a request for a captured URL.
    private inner class Peer {
        val base = prefs.syncServerUrl.trim().removeSuffix("/")
        private val generation = prefs.syncGeneration
        private val epoch = lifecycle.get()
        private val token = prefs.apiToken
        private val cookie = prefs.sessionCookie
        private val enabled = isEnabled()
        val safeTransport = base.toHttpUrlOrNull()?.let {
            it.isHttps || SwonalPreferences.isLoopbackOrPrivateHost(it.host)
        } == true

        fun sameConfiguration() = enabled && generation == prefs.syncGeneration
        fun current() = sameConfiguration() && epoch == lifecycle.get()
        fun verify() = check(current()) { "Sync settings changed" }

        fun request(path: String): Request.Builder {
            verify()
            return pairedRequest(path)
        }

        fun pairedRequest(path: String): Request.Builder {
            require(path.startsWith("/"))
            if (!safeTransport && (!token.isNullOrBlank() || !cookie.isNullOrBlank())) {
                throw IOException("Use HTTPS to send pairing credentials to a public Home Server")
            }
            val builder = Request.Builder().url(base + path).tag(Peer::class.java, this)
                .header("X-Swonal-Program-Targets", "1")
            if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
            if (!cookie.isNullOrBlank()) builder.header("Cookie", cookie)
            return builder
        }
    }

    fun startOrReconfigure() {
        stop()
        if (!isEnabled()) {
            scope.launch {
                val dirty = runCatching { db.countDirtySyncRows() }.getOrDefault(0)
                onStatusUpdate(false, dirty, lastSyncedAtMs, null)
            }
            return
        }
        running.set(true)
        periodicJob = scope.launch(Dispatchers.IO) {
            syncNow()
            while (isActive && running.get()) {
                delay(60_000L)
                if (isEnabled()) {
                    syncNow()
                }
            }
        }
        wsLoopJob = scope.launch(Dispatchers.IO) {
            var backoffMs = 2000L
            while (isActive && running.get()) {
                if (socketPeer?.current() == false) syncWs?.cancel()
                if (!wsConnected && syncWs == null && isEnabled()) {
                    openSyncSocket()
                    backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                } else {
                    backoffMs = 2000L
                }
                delay(backoffMs)
            }
        }
    }

    @Synchronized
    fun stop() {
        lifecycle.incrementAndGet()
        running.set(false)
        catalogJob?.cancel()
        debounceJob?.cancel()
        periodicJob?.cancel()
        wsLoopJob?.cancel()
        debounceJob = null
        periodicJob = null
        wsLoopJob = null
        wsConnected = false
        socketPeer = null
        syncWs?.cancel()
        syncWs = null
        warnedProtocolVersion = null
    }

    fun requestDebouncedSync() {
        if (!isEnabled()) return
        debounceJob?.cancel()
        debounceJob = scope.launch(Dispatchers.IO) {
            delay(1500L)
            syncNow()
        }
    }

    suspend fun syncNow(): Result<Unit> = syncMutex.withLock {
        if (!isEnabled()) {
            return Result.failure(IllegalStateException("Sync mode is Standalone"))
        }
        val peer = capturePeer()
        val base = peer.base
        val res = runCatching {
            val programTargets = checkRemoteHealthProtocol(peer)
            peer.verify()

            // First cloud sync: always push local data FIRST so real on-device profiles/history
            // are never lost or overwritten by an empty/newly-seeded server. Subsequent syncs use
            // standard delta push + pull where newer/cloud changes win.
            val isInitialSync = db.getSetting(LocalWorkoutEngine.SETTING_INITIAL_SERVER_IMPORT_DONE).isNullOrBlank()
            if (isInitialSync) {
                db.markAllLocalDataDirtyForInitialPush()
            }

            // 1. Push dirty local rows idempotently. The first push a server answers as edit-aware
            // (PR 14b) marks the history edits and deletions an older server dropped, and pushes them.
            val conflicts = mutableMapOf<String, Long>()
            val pushResp = pushDirtyRows(peer, programTargets, conflicts)
            // Program targets predate attribution. Only trust an explicit push acknowledgement.
            val clockPeer = pushResp.programClocksEpoch?.let { "$base\n$it" } ?: base
            val replayClocks = pushResp.programClocksSync && db.getSetting("program_clocks_sync_base") != clockPeer &&
                db.queueProgramClockReplay(clockPeer)
            val replayHistory = pushResp.historyEditSync && db.noteServerHistoryEditSync(true) > 0
            if (replayHistory || replayClocks) {
                pushDirtyRows(peer, programTargets, conflicts)
            }

            // 2. Pull from server (full pull on initial sync, delta cursor thereafter)
            val fullProgramPull = programTargets && db.getSetting("program_targets_sync_base") != base
            val cursor = if (isInitialSync || fullProgramPull || conflicts.isNotEmpty()) {
                0L
            } else {
                db.getSetting(LocalWorkoutEngine.SETTING_SYNC_CURSOR_MS)?.toLongOrNull() ?: 0L
            }
            val pulled = fetchPullBundle(peer, sinceMs = cursor)
            val protectedIds = if (programTargets) emptySet() else db.programTargetTemplateIds()
            val pull = pulled.copy(templates = pulled.templates.filterNot { it.id in protectedIds })
            // Stopping the scheduler alone does not invalidate a full pull already
            // received for this peer. URL, mode or credential changes still do.
            db.applyPulledSync(pull, preservePendingPrograms = true, conflictingRevisions = conflicts,
                authorized = peer::sameConfiguration, inProgress = ::inProgressSessionIds)
            check(peer.sameConfiguration()) { "Sync settings changed" }
            db.setSetting(LocalWorkoutEngine.SETTING_SYNC_CURSOR_MS, pull.serverTimeMs.toString())
            if (fullProgramPull) db.setSetting("program_targets_sync_base", base)
            if (isInitialSync) {
                db.setSetting(LocalWorkoutEngine.SETTING_INITIAL_SERVER_IMPORT_DONE, "true")
            }

            if (peer.current() && pull.pendingQueuedWorkout != null) {
                deliverAndAckQueuedWorkout(peer, pull.pendingQueuedWorkout)
            }
            onDataPulled()
            if (peer.current()) scheduleCatalogSync(peer, pull.programCatalogSha256)
        }

        val pending = runCatching { db.countDirtySyncRows() }.getOrDefault(0)
        res.onSuccess {
            val now = System.currentTimeMillis()
            lastSyncedAtMs = now
            onStatusUpdate(true, pending, now, null)
        }.onFailure { err ->
            onStatusUpdate(false, pending, lastSyncedAtMs, err.message ?: "Sync unreachable")
        }
        return res
    }

    private fun scheduleCatalogSync(peer: Peer, fingerprint: String?) {
        if (fingerprint == null || catalogJob?.isActive == true) return
        catalogJob = scope.launch(Dispatchers.IO) {
            val enabled = { isActive && peer.current() && catalogUnlocked() }
            try {
                db.syncCatalog(fingerprint, catalogClient, { path ->
                    check(enabled())
                    peer.request(path)
                }, enabled, onPartitionCommitted = {
                    if (enabled()) onDataPulled()
                })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                onProtocolWarning("Program catalog sync failed. Retrying on the next sync.")
            }
        }
    }

    /** Pushes dirty rows, retaining native templates until the peer can preserve their targets. */
    private suspend fun pushDirtyRows(
        peer: Peer, programTargets: Boolean, conflicts: MutableMap<String, Long>
    ): SyncPushResponse {
        val base = peer.base
        if (!programTargets) {
            // A legacy pull may skip native template updates while advancing its ordinary cursor.
            db.deleteSetting("program_targets_sync_base")
        } else if (db.getSetting("program_targets_sync_base") != base) {
            // History was synced during the legacy period without native template references.
            db.markProgramLinkedSessionsDirty(db.programTargetTemplateIds())
        }
        val warnings = mutableSetOf<String>()
        suspend fun sendBatch(rows: SyncPushRequest): SyncPushResponse {
            peer.verify()
            val result = pushBatch(peer, rows)
            if (result.conflictingPrograms.isNotEmpty()) {
                // A conflict can arrive in any batch, after the cursor passed the server edit.
                val rejected = result.conflictingPrograms.toSet()
                for (plan in rows.programs) {
                    if (plan.id in rejected) conflicts[plan.id] = plan.run?.revision ?: 0L
                }
                warnings.add("Program edits conflict with Home Server. Check the synced schedule before editing again.")
            }
            if (result.rejectedTemplates.isNotEmpty() ||
                result.rejectedPrograms.any { it !in result.conflictingPrograms }) {
                warnings.add("Some workouts need missing exercises or routines. Retry after restoring them.")
            }
            return result
        }
        try {
            return uploadRows(programTargets, warnings, ::sendBatch)
        } finally {
            if (warnings.isNotEmpty()) onProtocolWarning(warnings.joinToString(" "))
        }
    }

    private suspend fun uploadRows(
        programTargets: Boolean, warnings: MutableSet<String>, sendBatch: suspend (SyncPushRequest) -> SyncPushResponse
    ): SyncPushResponse {
        var bundle = dirtyBundle(programTargets)
        // If a parent is rejected, sending its session in the same POST would
        // repeatedly notify peers of an unlinked session on every retry.
        val pendingParents = bundle.templates.mapTo(mutableSetOf()) { it.id }
        val pendingLinks = pendingParents.filterTo(mutableSetOf()) { db.getSetting("pending_session_link:$it") != null }
        if (bundle.programs.switchOwners().isEmpty() &&
            pendingLinks.isEmpty() && bundle.sessions.none { it.templateId in pendingParents } && bundle.fitsServer()) {
            return sendBatch(bundle)
        }

        // Parents must exist before templates. A server can canonicalize exercise IDs,
        // so read the rewritten references before sending dependent rows.
        val envelope = SyncPushRequest(deviceId = bundle.deviceId, pushedAtMs = bundle.pushedAtMs)
        val available = PUSH_LIMIT - envelope.wireBytes() - 256
        if (bundle.users.isNotEmpty() || bundle.exercises.isNotEmpty()) {
            for (rows in bundle.users.batches(available) { it.wireBytes() }) {
                sendBatch(envelope.copy(users = rows))
            }
            for (rows in bundle.exercises.batches(available) { it.wireBytes() }) {
                sendBatch(envelope.copy(exercises = rows))
            }
            bundle = dirtyBundle(programTargets)
            if (bundle.users.isNotEmpty() || bundle.exercises.isNotEmpty()) {
                throw IOException("Profiles or exercises changed during sync. Retry to include those changes.")
            }
        }
        // A rollback can remove a clean profile. Restore it create-only before
        // any template or session can reference it, including on a retry.
        for (rows in bundle.lifterProfiles.batches(available) { it.wireBytes() }) {
            sendBatch(envelope.copy(lifterProfiles = rows))
        }
        bundle = bundle.copy(lifterProfiles = emptyList())
        val deferred = mutableSetOf<String>()
        val sendable = bundle.templates.filter { row ->
            val fits = row.wireBytes() <= available
            if (!fits) {
                deferred.add(row.id)
                warnings.add("Workout '${row.name.take(100)}' exceeds 2 MiB. Shorten or split it to restore its history links.")
            }
            fits
        }
        for (rows in sendable.batches(available) { it.wireBytes() }) {
            val response = sendBatch(envelope.copy(templates = rows))
            response.rejectedTemplates.mapTo(deferred) { it.getValue("id").jsonPrimitive.content }
        }
        // A rejected prescription must not withhold otherwise valid history.
        // Send the original link in a separate request. The server can still
        // use its prior template revision, or store null if none exists.
        // Schedule link repair before the independent history is acknowledged.
        if (deferred.isNotEmpty()) {
            val held = bundle.sessions.mapNotNull { it.templateId }.toSet().intersect(deferred)
            for (id in held) db.setSetting("pending_session_link:$id", "1")
            bundle = bundle.copy(
                programs = bundle.programs.readyPrograms { !it.referencesAny(deferred) }
            )
        }
        val repaired = pendingLinks - deferred
        if (repaired.isNotEmpty()) {
            val linked = dirtyBundle(programTargets).sessions.filter { it.templateId in repaired }
            bundle = bundle.copy(sessions = linked + bundle.sessions.filterNot { it.templateId in repaired })
        }
        // Preserve dependency order across requests, including profiles for partner sets.
        bundle = bundle.copy(
            programShelves = bundle.programShelves.filter {
                val fits = it.wireBytes() <= available
                if (!fits) warnings.add("Program shelf exceeds 2 MiB. Remove some favorites.")
                fits
            },
            programs = bundle.programs.readyPrograms {
                val fits = it.wireBytes() <= available
                if (!fits) warnings.add("Program exceeds 2 MiB. Shorten it to sync.")
                fits
            }
        )
        // Send the activation first, even across the byte limit or to an older server.
        // Once durable, it supersedes the outgoing run even if the second POST is lost.
        bundle = bundle.copy(templates = emptyList(), programs = bundle.programs.activateBeforeClosing(available) {
            sendBatch(envelope.copy(programs = it))
        })
        if (bundle.fitsServer()) return sendBatch(bundle)
        var last: SyncPushResponse? = null
        suspend fun <T> send(rows: List<T>, size: (T) -> Int, request: (List<T>) -> SyncPushRequest) {
            for (batch in rows.batches(available, size)) last = sendBatch(request(batch))
        }
        val parents = bundle.sessions.associateBy { it.id }
        val logs = bundle.setLogs.groupBy { it.sessionId }
        send(bundle.sessions.filterNot { it.id in logs }, { it.wireBytes() }) { envelope.copy(sessions = it) }
        // Keep each log with its session, including the last batch of a very long workout.
        // Older servers otherwise return OK even when the session is absent after rollback.
        for ((id, rows) in logs) {
            val session = parents[id] ?: throw IOException("Cannot back up sets without their workout.")
            val request = envelope.copy(sessions = listOf(session))
            for (batch in rows.batches(PUSH_LIMIT - request.wireBytes() - 256) { it.wireBytes() }) {
                last = sendBatch(request.copy(setLogs = batch))
            }
        }
        send(bundle.personalRecords, { it.wireBytes() }) { envelope.copy(personalRecords = it) }
        send(bundle.friends, { it.wireBytes() }) { envelope.copy(friends = it) }
        send(bundle.programShelves, { it.wireBytes() }) { envelope.copy(programShelves = it) }
        send(bundle.programs, { it.wireBytes() }) { envelope.copy(programs = it) }
        send(bundle.programDeletions, { it.wireBytes() }) { envelope.copy(programDeletions = it) }
        return checkNotNull(last)
    }

    private fun com.swonal.kiosk.db.TrainingProgram.referencesAny(ids: Set<String>) =
        weeks.any { week -> week.any { it in ids } } || run?.overrides?.values.orEmpty().any { it in ids } ||
            run?.extraTemplates?.values.orEmpty().any { it in ids }

    private suspend fun dirtyBundle(programTargets: Boolean): SyncPushRequest {
        val dirty = db.collectSyncPushRequest("tonal-kiosk", includeLogParents = true)
        val protectedIds = if (programTargets) emptySet() else db.programTargetTemplateIds()
        return dirty.copy(
            templates = dirty.templates.filterNot { it.id in protectedIds },
            programs = dirty.programs.readyPrograms { !it.referencesAny(protectedIds) },
            sessions = dirty.sessions.map { session ->
                if (session.templateId in protectedIds) session.copy(templateId = null) else session
            }
        )
    }

    private suspend fun pushBatch(peer: Peer, pushBundle: SyncPushRequest): SyncPushResponse {
        if (pushBundle.wireBytes() > PUSH_LIMIT) throw IOException("Sync batch exceeds 2 MiB")
        val request = peer.request("/api/sync/push")
        if (pushBundle.programs.any { !it.activating }) {
            // A clean replacement may have been acknowledged by a different server incarnation.
            val marker = db.getSetting("program_clocks_sync_base")
            val epoch = marker?.takeIf { it.startsWith("${peer.base}\n") }?.substringAfter('\n')
            request.header("X-Swonal-Program-Epoch", epoch ?: "unconfirmed")
        }
        val pushReq = request.post(SwonalJson.encodeToString(pushBundle).toRequestBody(jsonMediaType))
            .build()
        val pushRespText = withContext(Dispatchers.IO) {
            client.newCall(pushReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException("Sync push HTTP ${resp.code}: ${body.take(160)}")
                body
            }
        }
        val pushResp = SwonalJson.decodeFromString(
            com.swonal.kiosk.db.SyncPushResponse.serializer(),
            pushRespText
        )
        checkRemoteProtocolVersion(pushResp.syncProtocolVersion)
        check(pushResp.ok && peer.current()) { "Sync declined or settings changed" }
        val rejected = pushResp.rejectedTemplates.map { it.getValue("id").jsonPrimitive.content }.toSet()
        val missing = pushResp.rejectedTemplates.flatMap { row ->
            (row["unknownExerciseIds"] as? JsonArray).orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull }
        }.toSet()
        val acknowledged = pushBundle.copy(
            templates = pushBundle.templates.filterNot { it.id in rejected },
            sessions = pushBundle.sessions.filterNot { it.templateId in rejected },
            programs = if ("programs" in pushResp.acceptedCounts || pushResp.rejectedPrograms.isNotEmpty())
                pushBundle.programs.filterNot { it.id in pushResp.rejectedPrograms || it.referencesAny(rejected) } else emptyList(),
            programShelves = if ("programShelves" in pushResp.acceptedCounts) pushBundle.programShelves else emptyList(),
            // A server that predates deletions leaves this out: keep them queued until it is updated.
            programDeletions = if ("programDeletions" in pushResp.acceptedCounts) pushBundle.programDeletions else emptyList()
        )
        // Requeue before acknowledging the parent. If interrupted, either the
        // parent remains dirty or the session is already queued for repair.
        val repaired = acknowledged.templates.map { it.id }.filterTo(mutableSetOf()) {
            db.getSetting("pending_session_link:$it") != null
        }
        if (repaired.isNotEmpty()) {
            db.markProgramLinkedSessionsDirty(repaired)
            for (id in repaired) db.deleteSetting("pending_session_link:$id")
        }
        // A rollback can occur between batches. Invalidate before any old response clears dirty rows.
        if (!pushResp.programClocksSync) db.deleteSetting("program_clocks_sync_base")
        if (!pushResp.historyEditSync) db.noteServerHistoryEditSync(false)
        db.markPushedClean(acknowledged, pushResp.exerciseIdRemap, missing, peer::current)
        return pushResp
    }

    /** The workouts in progress (active or being finished), which a pull never edits or deletes. */
    private fun inProgressSessionIds(): Set<String> = engine.inProgressSessionIds()

    suspend fun restoreFromServer(): Result<ServerRestoreResult> = syncMutex.withLock {
        if (!isEnabled()) {
            return Result.failure(IllegalStateException("Configure a Home Server URL first"))
        }
        val peer = capturePeer()
        val res = runCatching {
            val programTargets = checkRemoteHealthProtocol(peer)
            peer.verify()
            if (!programTargets) db.deleteSetting("program_targets_sync_base")
            val protectedIds = if (programTargets) emptySet() else db.programTargetTemplateIds()
            val req = peer.request("/api/sync/restore-bundle")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            val raw = withContext(Dispatchers.IO) {
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IOException("Restore failed HTTP ${resp.code}: ${body.take(160)}")
                    body
                }
            }
            val payload = SwonalJson.parseToJsonElement(raw).jsonObject
            val includesProgramState = payload["programs"] is JsonArray && payload["programShelves"] is JsonArray
            val bundle = SwonalJson.decodeFromString(RestoreBundleDto.serializer(), raw)
            val now = System.currentTimeMillis()
            db.applyPulledSync(
                com.swonal.kiosk.db.SyncPullResponse(
                    serverTimeMs = now,
                    users = bundle.users,
                    exercises = bundle.exercises,
                    programShelves = bundle.programShelves,
                    programs = bundle.programs,
                    programDeletions = bundle.programDeletions,
                    templates = bundle.templates.filterNot { it.id in protectedIds },
                    sessions = bundle.sessions,
                    setLogs = bundle.setLogs,
                    personalRecords = bundle.personalRecords,
                    friends = bundle.friends
                ),
                rebuildWholePrLog = true,
                authorized = peer::current,
                inProgress = ::inProgressSessionIds
            )
            peer.verify()
            db.setSetting(LocalWorkoutEngine.SETTING_SYNC_CURSOR_MS, now.toString())
            db.setSetting(LocalWorkoutEngine.SETTING_INITIAL_SERVER_IMPORT_DONE, "true")
            onDataPulled()
            ServerRestoreResult(includesProgramState)
        }
        val pending = runCatching { db.countDirtySyncRows() }.getOrDefault(0)
        res.onSuccess {
            val now = System.currentTimeMillis()
            lastSyncedAtMs = now
            onStatusUpdate(true, pending, now, null)
        }.onFailure { err ->
            onStatusUpdate(false, pending, lastSyncedAtMs, err.message ?: "Restore failed")
        }
        return res
    }

    fun forwardTelemetry(frame: TelemetryFrame) {
        val ws = syncWs ?: return
        if (!wsConnected || ws.request().tag(Peer::class.java)?.current() != true) return
        val now = System.currentTimeMillis()
        if (now - lastTelemetrySentMs.get() < 500L) return
        lastTelemetrySentMs.set(now)
        val frameObj = SwonalJson.encodeToJsonElement(TelemetryFrame.serializer(), frame).jsonObject
        val json = SwonalJson.encodeToString(
            buildJsonObject {
                put("type", "telemetry")
                put("timestamp", now / 1000.0)
                for ((k, v) in frameObj) {
                    put(k, v)
                }
            }
        )
        runCatching { ws.send(json) }
    }

    fun forwardSessionEvent(eventType: String, payload: JsonObject) {
        val ws = syncWs ?: return
        if (!wsConnected || ws.request().tag(Peer::class.java)?.current() != true) return
        val msg = SwonalJson.encodeToString(
            buildJsonObject {
                put("type", "session_event")
                put("eventType", eventType)
                put("payload", payload)
            }
        )
        runCatching { ws.send(msg) }
    }

    fun forwardHeartRate(snapshot: com.swonal.kiosk.heartrate.HeartRateLiveSnapshot?) {
        val ws = syncWs ?: return
        if (!wsConnected || ws.request().tag(Peer::class.java)?.current() != true) return
        val msg = SwonalJson.encodeToString(
            buildJsonObject {
                put("type", "heart_rate")
                if (snapshot != null) {
                    put(
                        "heartRate",
                        SwonalJson.encodeToJsonElement(
                            com.swonal.kiosk.heartrate.HeartRateLiveSnapshot.serializer(),
                            snapshot
                        )
                    )
                } else {
                    put("heartRate", kotlinx.serialization.json.JsonNull)
                }
            }
        )
        runCatching { ws.send(msg) }
    }

    private suspend fun fetchPullBundle(peer: Peer, sinceMs: Long): com.swonal.kiosk.db.SyncPullResponse {
        val req = peer.request("/api/sync/pull?since=$sinceMs").get().build()
        val raw = withContext(Dispatchers.IO) {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException("Sync pull HTTP ${resp.code}: ${body.take(160)}")
                body
            }
        }
        val pullResp = SwonalJson.decodeFromString(com.swonal.kiosk.db.SyncPullResponse.serializer(), raw)
        check(peer.sameConfiguration()) { "Sync settings changed" }
        checkRemoteProtocolVersion(pullResp.syncProtocolVersion)
        return pullResp
    }

    internal fun checkRemoteProtocolVersion(remoteVersion: Int?) {
        if (remoteVersion == null || remoteVersion <= SYNC_PROTOCOL_VERSION) return
        if (warnedProtocolVersion == remoteVersion) return
        warnedProtocolVersion = remoteVersion
        onProtocolWarning(
            "Remote sync server advertises syncProtocolVersion=$remoteVersion " +
                "(local kiosk supports $SYNC_PROTOCOL_VERSION). " +
                "Continuing sync in best-effort compatibility mode; consider updating the Swonal kiosk app."
        )
    }

    private suspend fun checkRemoteHealthProtocol(peer: Peer): Boolean {
        val req = peer.request("/api/health").get().build()
        return try {
            withContext(Dispatchers.IO) {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val body = resp.body?.string().orEmpty()
                    val obj = runCatching { SwonalJson.parseToJsonElement(body).jsonObject }.getOrNull()
                        ?: return@use false
                    val remoteVersion = obj["syncProtocolVersion"]?.jsonPrimitive?.intOrNull
                    checkRemoteProtocolVersion(remoteVersion)
                    obj["programTargetsSync"]?.jsonPrimitive?.booleanOrNull == true
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun deliverAndAckQueuedWorkout(peer: Peer, payload: QueuedWorkoutPayload) {
        peer.verify()
        onWorkoutQueued(payload)
        val ackJson = SwonalJson.encodeToString(
            buildJsonObject {
                put("templateId", payload.templateId)
                put("queuedAt", payload.queuedAt)
            }
        )
        val req = peer.request("/api/sync/ack-queued-workout")
            .post(ackJson.toRequestBody(jsonMediaType))
            .build()
        runCatching {
            withContext(Dispatchers.IO) {
                client.newCall(req).execute().close()
            }
        }
    }

    @Volatile private var socketPeer: Peer? = null

    @Synchronized
    private fun openSyncSocket() {
        val peer = capturePeer()
        if (!running.get() || !peer.current()) return
        // OkHttp uses the same HTTP(S) URL for a WebSocket upgrade.
        val req = runCatching { peer.request("/ws/sync").build() }.getOrNull() ?: return
        socketPeer = peer
        syncWs = client.newWebSocket(req, object : WebSocketListener() {
            private fun valid() = socketPeer === peer && peer.current() && running.get()

            override fun onOpen(webSocket: WebSocket, response: Response) {
                val accepted = synchronized(this@CloudSyncManager) {
                    if (!valid() || syncWs !== webSocket) false
                    else {
                        wsConnected = true
                        true
                    }
                }
                if (!accepted) {
                    webSocket.cancel()
                    return
                }
                scope.launch(Dispatchers.IO) {
                    val dirty = runCatching { db.countDirtySyncRows() }.getOrDefault(0)
                    if (valid()) onStatusUpdate(true, dirty, lastSyncedAtMs, null)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!valid()) return
                val obj = runCatching { SwonalJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                    "sync_poke" -> requestDebouncedSync()
                    "workout_queued" -> {
                        val wEl = obj["workout"] ?: return
                        val payload = runCatching {
                            SwonalJson.decodeFromJsonElement(QueuedWorkoutPayload.serializer(), wEl)
                        }.getOrNull() ?: return
                        scope.launch(Dispatchers.IO) {
                            if (!valid()) return@launch
                            onWorkoutQueued(payload)
                            val ackMsg = SwonalJson.encodeToString(
                                buildJsonObject {
                                    put("type", "ack_queued_workout")
                                    put("queuedAt", payload.queuedAt)
                                }
                            )
                            if (valid()) runCatching { webSocket.send(ackMsg) }
                        }
                    }
                }
            }

            private fun clearSocket(socket: WebSocket) = synchronized(this@CloudSyncManager) {
                if (syncWs === socket) {
                    wsConnected = false
                    socketPeer = null
                    syncWs = null
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                clearSocket(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                clearSocket(webSocket)
            }
        })
    }

    companion object {
        private const val TAG = "CloudSyncManager"

        /**
         * Monotonic sync wire protocol version shared with `packages/server-app` (`SYNC_PROTOCOL_VERSION`).
         * Additive fields remain backward-compatible within the same version; bump only on breaking changes.
         */
        const val SYNC_PROTOCOL_VERSION = 1
    }
}

private val TrainingProgram.activating get() = run == null || run.status == "active"

private fun List<TrainingProgram>.switchOwners(): Set<String> {
    val opening = filter { it.activating }.mapTo(mutableSetOf()) { it.userId }
    return filterNot { it.activating }.mapTo(mutableSetOf()) { it.userId }.intersect(opening)
}

// A blocked activation also blocks every earlier switch that depends on it.
private fun List<TrainingProgram>.withoutBlockedSwitches(blocked: MutableSet<String>): List<TrainingProgram> {
    if (blocked.isEmpty()) return this
    val dependents = groupBy { it.run?.activationDependency?.id }
    val pending = ArrayDeque(blocked)
    while (pending.isNotEmpty()) {
        for (plan in dependents[pending.removeFirst()].orEmpty()) {
            if (blocked.add(plan.id)) pending.addLast(plan.id)
        }
    }
    return filterNot { it.id in blocked }
}

// Apply the same dependency rule to legacy targets, deferred templates and oversized rows.
internal fun List<TrainingProgram>.readyPrograms(ready: (TrainingProgram) -> Boolean): List<TrainingProgram> {
    val (send, held) = partition(ready)
    val blocked = held.mapTo(mutableSetOf()) { it.id }
    return send.withoutBlockedSwitches(blocked)
}

internal suspend fun List<TrainingProgram>.activateBeforeClosing(
    available: Int, send: suspend (List<TrainingProgram>) -> SyncPushResponse
): List<TrainingProgram> {
    val switches = switchOwners()
    val (opening, rest) = partition { it.activating && it.userId in switches }
    val blocked = mutableSetOf<String>()
    for (rows in opening.batches(available) { it.wireBytes() }) {
        val result = send(rows)
        val supported = "programs" in result.acceptedCounts || result.rejectedPrograms.isNotEmpty()
        rows.filter { !supported || it.id in result.rejectedPrograms }.mapTo(blocked) { it.id }
    }
    return rest.withoutBlockedSwitches(blocked)
}

private const val PUSH_LIMIT = 2 * 1024 * 1024

private inline fun <reified T> T.wireBytes() = SwonalJson.encodeToString(this).toByteArray().size

private fun SyncPushRequest.fitsServer(): Boolean {
    val base = SyncPushRequest(deviceId = deviceId, pushedAtMs = pushedAtMs)
    var remaining = PUSH_LIMIT - base.wireBytes()
    fun <T> fits(rows: List<T>, size: (T) -> Int): Boolean {
        for ((index, row) in rows.withIndex()) {
            remaining -= size(row) + if (index == 0) 0 else 1
            if (remaining < 0) return false
        }
        return true
    }
    return remaining >= 0 && fits(users) { it.wireBytes() } && fits(exercises) { it.wireBytes() } &&
        fits(templates) { it.wireBytes() } && fits(lifterProfiles) { it.wireBytes() } &&
        fits(sessions) { it.wireBytes() } && fits(setLogs) { it.wireBytes() } &&
        fits(personalRecords) { it.wireBytes() } && fits(friends) { it.wireBytes() } &&
        fits(programShelves) { it.wireBytes() } && fits(programs) { it.wireBytes() } &&
        fits(programDeletions) { it.wireBytes() }
}

internal fun <T> List<T>.batches(available: Int, sizeOf: (T) -> Int): Sequence<List<T>> = sequence {
    var remaining = available
    var start = 0
    for ((index, row) in this@batches.withIndex()) {
        val bytes = sizeOf(row)
        if (bytes > available) throw IOException("An individual record exceeds the server sync limit.")
        if (index > start && bytes + 1 > remaining) {
            yield(subList(start, index))
            start = index
            remaining = available
        }
        remaining -= bytes + if (index == start) 0 else 1
    }
    if (start < size) yield(subList(start, size))
}

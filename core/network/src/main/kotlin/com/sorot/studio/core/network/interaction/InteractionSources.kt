package com.sorot.studio.core.network.interaction

import com.sorot.studio.core.domain.model.InteractionEvent
import com.sorot.studio.core.domain.model.InteractionMode
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.core.domain.repository.InteractionConnectionState
import com.sorot.studio.core.domain.repository.InteractionSource
import com.sorot.studio.core.domain.usecase.FilterCommentUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Serializable
private data class BridgeInboundEnvelope(
    val type: String,
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val body: String = "",
    val giftName: String = "",
    val coinValue: Int = 0,
    val quantity: Int = 1,
    val activeViewers: Int = 0,
    val reason: String = "",
    val appealUrl: String? = null,
)

class RtmpOnlyInteractionSource(
    filterCommentUseCase: FilterCommentUseCase,
) : InteractionSource {

    private val processor = CommentBatchProcessor(filterCommentUseCase)
    private val _connectionState = MutableStateFlow(InteractionConnectionState.DISCONNECTED)
    private val _events = MutableSharedFlow<InteractionEvent>(extraBufferCapacity = 16)
    private val _viewers = MutableStateFlow<List<ViewerMember>>(emptyList())

    override val mode: InteractionMode = InteractionMode.RTMP_ONLY
    override val connectionState: Flow<InteractionConnectionState> = _connectionState.asStateFlow()
    override val commentsFlow: Flow<List<LiveComment>> = processor.comments
    override val eventsFlow: Flow<InteractionEvent> = _events.asSharedFlow()
    override val viewersFlow: Flow<List<ViewerMember>> = _viewers.asStateFlow()

    override suspend fun connect(broadcastId: String, bridgeWssUrl: String?) {
        _connectionState.value = InteractionConnectionState.CONNECTED
    }

    override suspend fun disconnect() {
        processor.clear()
        _connectionState.value = InteractionConnectionState.DISCONNECTED
    }

    override suspend fun sendHostComment(body: String) {
        if (body.isBlank()) return
        processor.enqueueComment(
            LiveComment(
                id = UUID.randomUUID().toString(),
                authorId = "host",
                authorName = "Host",
                authorHandle = "host",
                body = body.trim(),
                timestampEpochMs = System.currentTimeMillis(),
                isModerator = true,
            ),
        )
        processor.flushNow()
    }

    override suspend fun pinComment(commentId: String?) = processor.pinComment(commentId)

    override suspend fun applyLocalModeration(viewerId: String, action: ModerationAction) {
        when (action) {
            ModerationAction.BLOCK -> processor.blockUser(viewerId)
            ModerationAction.UNBLOCK -> processor.unblockUser(viewerId)
            ModerationAction.MUTE -> processor.muteUser(viewerId)
            ModerationAction.UNMUTE -> processor.unmuteUser(viewerId)
            else -> Unit
        }
    }
}

class WebSocketBridgeInteractionSource(
    private val okHttpClient: OkHttpClient,
    filterCommentUseCase: FilterCommentUseCase,
) : InteractionSource {

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processor = CommentBatchProcessor(filterCommentUseCase)
    private val _connectionState = MutableStateFlow(InteractionConnectionState.DISCONNECTED)
    private val _events = MutableSharedFlow<InteractionEvent>(extraBufferCapacity = 64)
    private val _viewers = MutableStateFlow<List<ViewerMember>>(emptyList())

    private var activeSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var lastUrl: String? = null
    private var shouldReconnect = false
    private val backoffScheduleMs = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)

    override val mode: InteractionMode = InteractionMode.RELAY_BRIDGE_WSS
    override val connectionState: Flow<InteractionConnectionState> = _connectionState.asStateFlow()
    override val commentsFlow: Flow<List<LiveComment>> = processor.comments
    override val eventsFlow: Flow<InteractionEvent> = merge(_events, processor.coalescedJoins)
    override val viewersFlow: Flow<List<ViewerMember>> = _viewers.asStateFlow()

    fun updateBlockedKeywords(keywords: List<String>) {
        processor.updateBlockedKeywords(keywords)
    }

    override suspend fun connect(broadcastId: String, bridgeWssUrl: String?) {
        val target = bridgeWssUrl?.takeIf { it.isNotBlank() } ?: run {
            _connectionState.value = InteractionConnectionState.DISCONNECTED
            return
        }
        lastUrl = target
        shouldReconnect = true
        processor.start(scope)
        openSocket(target, attempt = 0)
    }

    private fun openSocket(url: String, attempt: Int) {
        _connectionState.value = if (attempt == 0) {
            InteractionConnectionState.CONNECTING
        } else {
            InteractionConnectionState.RECONNECTING
        }
        val pingClient = okHttpClient.newBuilder()
            .pingInterval(15, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url(url).build()
        activeSocket = pingClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _connectionState.value = InteractionConnectionState.CONNECTED
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleInboundMessage(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    scheduleReconnect(attempt)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (shouldReconnect) scheduleReconnect(attempt)
                }
            },
        )
    }

    private fun handleInboundMessage(text: String) {
        val envelope = runCatching { json.decodeFromString<BridgeInboundEnvelope>(text) }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        when (envelope.type.uppercase()) {
            "COMMENT" -> {
                processor.enqueueComment(
                    LiveComment(
                        id = envelope.id.ifBlank { UUID.randomUUID().toString() },
                        authorId = envelope.userId.ifBlank { envelope.username },
                        authorName = envelope.displayName.ifBlank { envelope.username },
                        authorHandle = envelope.username,
                        body = envelope.body,
                        timestampEpochMs = now,
                    ),
                )
                upsertViewer(envelope.userId, envelope.displayName, envelope.username, now)
            }
            "GIFT" -> _events.tryEmit(
                InteractionEvent.Gift(
                    id = envelope.id.ifBlank { UUID.randomUUID().toString() },
                    senderId = envelope.userId,
                    senderName = envelope.displayName,
                    giftName = envelope.giftName.ifBlank { "Mawar" },
                    coinValue = envelope.coinValue.coerceAtLeast(1),
                    quantity = envelope.quantity.coerceAtLeast(1),
                    timestampEpochMs = now,
                ),
            )
            "FOLLOW" -> _events.tryEmit(
                InteractionEvent.NewFollower(
                    id = envelope.id.ifBlank { UUID.randomUUID().toString() },
                    userId = envelope.userId,
                    displayName = envelope.displayName,
                    timestampEpochMs = now,
                ),
            )
            "JOIN" -> {
                processor.enqueueViewerJoin(envelope.displayName.ifBlank { "Penonton" })
                upsertViewer(envelope.userId, envelope.displayName, envelope.username, now)
            }
            "VIEWER_COUNT" -> _events.tryEmit(
                InteractionEvent.ViewerCountUpdated(
                    id = UUID.randomUUID().toString(),
                    activeViewers = envelope.activeViewers.coerceAtLeast(0),
                    timestampEpochMs = now,
                ),
            )
            "FORCE_STOP_BY_MODERATION" -> _events.tryEmit(
                InteractionEvent.ForceStoppedByModeration(
                    id = UUID.randomUUID().toString(),
                    reason = envelope.reason.ifBlank { "Pelanggaran Pedoman Komunitas" },
                    appealUrl = envelope.appealUrl,
                    timestampEpochMs = now,
                ),
            )
        }
    }

    private fun upsertViewer(userId: String, displayName: String, username: String, now: Long) {
        if (userId.isBlank()) return
        val existing = _viewers.value
        if (existing.none { it.userId == userId }) {
            _viewers.value = (existing + ViewerMember(userId, displayName, username, joinedAtEpochMs = now)).takeLast(200)
        }
    }

    private fun scheduleReconnect(attempt: Int) {
        if (!shouldReconnect) return
        val url = lastUrl ?: return
        _connectionState.value = InteractionConnectionState.RECONNECTING
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val baseDelay = backoffScheduleMs[attempt.coerceAtMost(backoffScheduleMs.lastIndex)]
            val jitter = Random.nextLong(0L, 450L)
            delay(baseDelay + jitter)
            if (shouldReconnect) {
                openSocket(url, attempt + 1)
            }
        }
    }

    override suspend fun disconnect() {
        shouldReconnect = false
        reconnectJob?.cancel()
        activeSocket?.close(1000, "Broadcast ended")
        activeSocket = null
        processor.stop()
        processor.clear()
        _viewers.value = emptyList()
        _connectionState.value = InteractionConnectionState.DISCONNECTED
    }

    override suspend fun sendHostComment(body: String) {
        if (body.isBlank()) return
        activeSocket?.send("""{"type":"HOST_COMMENT","body":"${body.replace("\"", "'")}"}""")
        processor.enqueueComment(
            LiveComment(
                id = UUID.randomUUID().toString(),
                authorId = "host",
                authorName = "Host",
                authorHandle = "host",
                body = body.trim(),
                timestampEpochMs = System.currentTimeMillis(),
                isModerator = true,
            ),
        )
        processor.flushNow()
    }

    override suspend fun pinComment(commentId: String?) = processor.pinComment(commentId)

    override suspend fun applyLocalModeration(viewerId: String, action: ModerationAction) {
        when (action) {
            ModerationAction.BLOCK -> processor.blockUser(viewerId)
            ModerationAction.UNBLOCK -> processor.unblockUser(viewerId)
            ModerationAction.MUTE -> processor.muteUser(viewerId)
            ModerationAction.UNMUTE -> processor.unmuteUser(viewerId)
            else -> Unit
        }
        _viewers.value = _viewers.value.map { viewer ->
            if (viewer.userId != viewerId) viewer else when (action) {
                ModerationAction.MUTE -> viewer.copy(isMuted = true)
                ModerationAction.UNMUTE -> viewer.copy(isMuted = false)
                ModerationAction.BLOCK -> viewer.copy(isBlocked = true)
                ModerationAction.UNBLOCK -> viewer.copy(isBlocked = false)
                ModerationAction.PROMOTE_MODERATOR -> viewer.copy(isModerator = true)
                ModerationAction.DEMOTE_MODERATOR -> viewer.copy(isModerator = false)
            }
        }
    }
}

class SimulatorInteractionSource(
    filterCommentUseCase: FilterCommentUseCase,
) : InteractionSource {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val processor = CommentBatchProcessor(filterCommentUseCase)
    private val _connectionState = MutableStateFlow(InteractionConnectionState.DISCONNECTED)
    private val _events = MutableSharedFlow<InteractionEvent>(extraBufferCapacity = 64)
    private val _viewers = MutableStateFlow<List<ViewerMember>>(emptyList())

    private var simJob: Job? = null

    override val mode: InteractionMode = InteractionMode.LOCAL_SIMULATOR
    override val connectionState: Flow<InteractionConnectionState> = _connectionState.asStateFlow()
    override val commentsFlow: Flow<List<LiveComment>> = processor.comments
    override val eventsFlow: Flow<InteractionEvent> = merge(_events, processor.coalescedJoins)
    override val viewersFlow: Flow<List<ViewerMember>> = _viewers.asStateFlow()

    fun updateBlockedKeywords(keywords: List<String>) {
        processor.updateBlockedKeywords(keywords)
    }

    override suspend fun connect(broadcastId: String, bridgeWssUrl: String?) {
        _connectionState.value = InteractionConnectionState.CONNECTED
        processor.start(scope)
        val seedViewers = listOf(
            ViewerMember("v1", "Dina Pratama", "dinaprt", joinedAtEpochMs = System.currentTimeMillis()),
            ViewerMember("v2", "Raka Gaming", "rakagm", isModerator = true, joinedAtEpochMs = System.currentTimeMillis()),
            ViewerMember("v3", "Salsa Nabila", "salsanb", joinedAtEpochMs = System.currentTimeMillis()),
            ViewerMember("v4", "Budi Santoso", "budisnts", joinedAtEpochMs = System.currentTimeMillis()),
        )
        _viewers.value = seedViewers

        val sampleLines = listOf(
            "Suaranya jernih banget kak!",
            "Ini pakai bitrate berapa kak? Lancar pisan",
            "Salam dari Bandung kak 🔥",
            "Coba zoom sedikit ke meja dong",
            "Keren layout studio-nya rapi banget",
            "Baru join, lagi bahas apa nih?",
            "Gas lanjut sampai malem kak!",
        )

        simJob?.cancel()
        simJob = scope.launch {
            var viewers = 24
            var tick = 0
            while (isActive) {
                delay(1_800L)
                tick++
                val v = seedViewers[tick % seedViewers.size]
                processor.enqueueComment(
                    LiveComment(
                        id = UUID.randomUUID().toString(),
                        authorId = v.userId,
                        authorName = v.displayName,
                        authorHandle = v.username,
                        body = sampleLines[tick % sampleLines.size],
                        timestampEpochMs = System.currentTimeMillis(),
                        isModerator = v.isModerator,
                        isVip = tick % 4 == 0,
                    ),
                )
                if (tick % 3 == 0) {
                    viewers += Random.nextInt(-2, 6).coerceAtLeast(-viewers + 5)
                    _events.tryEmit(
                        InteractionEvent.ViewerCountUpdated(
                            id = UUID.randomUUID().toString(),
                            activeViewers = viewers,
                            timestampEpochMs = System.currentTimeMillis(),
                        ),
                    )
                    processor.enqueueViewerJoin("Penonton_${100 + tick}")
                }
                if (tick % 5 == 0) {
                    _events.tryEmit(
                        InteractionEvent.Gift(
                            id = UUID.randomUUID().toString(),
                            senderId = v.userId,
                            senderName = v.displayName,
                            giftName = if (tick % 10 == 0) "Singa Mini" else "Mawar",
                            coinValue = if (tick % 10 == 0) 99 else 5,
                            quantity = 1,
                            timestampEpochMs = System.currentTimeMillis(),
                        ),
                    )
                }
                if (tick % 7 == 0) {
                    _events.tryEmit(
                        InteractionEvent.NewFollower(
                            id = UUID.randomUUID().toString(),
                            userId = v.userId,
                            displayName = v.displayName,
                            timestampEpochMs = System.currentTimeMillis(),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun disconnect() {
        simJob?.cancel()
        simJob = null
        processor.stop()
        processor.clear()
        _viewers.value = emptyList()
        _connectionState.value = InteractionConnectionState.DISCONNECTED
    }

    override suspend fun sendHostComment(body: String) {
        if (body.isBlank()) return
        processor.enqueueComment(
            LiveComment(
                id = UUID.randomUUID().toString(),
                authorId = "host",
                authorName = "Host",
                authorHandle = "host",
                body = body.trim(),
                timestampEpochMs = System.currentTimeMillis(),
                isModerator = true,
            ),
        )
        processor.flushNow()
    }

    override suspend fun pinComment(commentId: String?) = processor.pinComment(commentId)

    override suspend fun applyLocalModeration(viewerId: String, action: ModerationAction) {
        when (action) {
            ModerationAction.BLOCK -> processor.blockUser(viewerId)
            ModerationAction.UNBLOCK -> processor.unblockUser(viewerId)
            ModerationAction.MUTE -> processor.muteUser(viewerId)
            ModerationAction.UNMUTE -> processor.unmuteUser(viewerId)
            else -> Unit
        }
        _viewers.value = _viewers.value.map { viewer ->
            if (viewer.userId != viewerId) viewer else when (action) {
                ModerationAction.MUTE -> viewer.copy(isMuted = true)
                ModerationAction.UNMUTE -> viewer.copy(isMuted = false)
                ModerationAction.BLOCK -> viewer.copy(isBlocked = true)
                ModerationAction.UNBLOCK -> viewer.copy(isBlocked = false)
                ModerationAction.PROMOTE_MODERATOR -> viewer.copy(isModerator = true)
                ModerationAction.DEMOTE_MODERATOR -> viewer.copy(isModerator = false)
            }
        }
    }
}

@Singleton
class InteractionSourceFactory @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val filterCommentUseCase: FilterCommentUseCase,
) {
    fun create(mode: InteractionMode): InteractionSource = when (mode) {
        InteractionMode.RTMP_ONLY -> RtmpOnlyInteractionSource(filterCommentUseCase)
        InteractionMode.RELAY_BRIDGE_WSS -> WebSocketBridgeInteractionSource(okHttpClient, filterCommentUseCase)
        InteractionMode.LOCAL_SIMULATOR -> SimulatorInteractionSource(filterCommentUseCase)
    }
}

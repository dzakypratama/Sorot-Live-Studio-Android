package com.sorot.studio.core.network.interaction

import com.sorot.studio.core.domain.model.InteractionEvent
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.usecase.FilterCommentUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import java.util.UUID

class CommentBatchProcessor(
    private val filterCommentUseCase: FilterCommentUseCase,
    private val batchWindowMs: Long = 200L,
    private val maxBufferSize: Int = 200,
) {
    private val lock = Any()
    private val pendingComments = ArrayDeque<LiveComment>()
    private val pendingJoins = mutableListOf<String>()
    private val blockedUserIds = mutableSetOf<String>()
    private val mutedUserIds = mutableSetOf<String>()
    private var blockedKeywords: List<String> = emptyList()
    private var pinnedCommentId: String? = null

    private val _comments = MutableStateFlow<List<LiveComment>>(emptyList())
    val comments: StateFlow<List<LiveComment>> = _comments.asStateFlow()

    private val _coalescedJoins = MutableSharedFlow<InteractionEvent.ViewerJoined>(extraBufferCapacity = 32)
    val coalescedJoins: SharedFlow<InteractionEvent.ViewerJoined> = _coalescedJoins.asSharedFlow()

    private var flushJob: Job? = null

    fun start(scope: CoroutineScope) {
        flushJob?.cancel()
        flushJob = scope.launch {
            while (isActive) {
                delay(batchWindowMs)
                flushNow()
            }
        }
    }

    fun stop() {
        flushJob?.cancel()
        flushJob = null
    }

    fun updateBlockedKeywords(keywords: List<String>) {
        synchronized(lock) {
            blockedKeywords = keywords
        }
    }

    fun blockUser(userId: String) {
        synchronized(lock) {
            blockedUserIds.add(userId)
            _comments.value = _comments.value.filterNot { it.authorId == userId }
        }
    }

    fun unblockUser(userId: String) {
        synchronized(lock) {
            blockedUserIds.remove(userId)
        }
    }

    fun muteUser(userId: String) {
        synchronized(lock) {
            mutedUserIds.add(userId)
        }
    }

    fun unmuteUser(userId: String) {
        synchronized(lock) {
            mutedUserIds.remove(userId)
        }
    }

    fun pinComment(commentId: String?) {
        synchronized(lock) {
            pinnedCommentId = commentId
            _comments.value = _comments.value.map { it.copy(isPinned = it.id == commentId) }
        }
    }

    fun enqueueComment(comment: LiveComment) {
        synchronized(lock) {
            if (comment.authorId in blockedUserIds || comment.authorId in mutedUserIds) return
            if (filterCommentUseCase.isBlocked(comment.body, blockedKeywords)) return
            pendingComments.addLast(comment)
        }
    }

    fun enqueueViewerJoin(displayName: String) {
        synchronized(lock) {
            pendingJoins.add(displayName)
        }
    }

    fun flushNow() {
        val batch: List<LiveComment>
        val joinNames: List<String>
        synchronized(lock) {
            if (pendingComments.isEmpty() && pendingJoins.isEmpty()) return
            batch = buildList(pendingComments.size) {
                while (pendingComments.isNotEmpty()) {
                    add(pendingComments.removeFirst())
                }
            }
            joinNames = if (pendingJoins.isEmpty()) {
                emptyList()
            } else {
                pendingJoins.toList().also { pendingJoins.clear() }
            }
        }

        if (batch.isNotEmpty()) {
            synchronized(lock) {
                val combined = (_comments.value + batch)
                    .takeLast(maxBufferSize)
                    .map { it.copy(isPinned = it.id == pinnedCommentId) }
                _comments.value = combined
            }
        }

        if (joinNames.isNotEmpty()) {
            val lead = joinNames.last()
            _coalescedJoins.tryEmit(
                InteractionEvent.ViewerJoined(
                    id = UUID.randomUUID().toString(),
                    displayName = lead,
                    coalescedCount = joinNames.size,
                    timestampEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun clear() {
        synchronized(lock) {
            pendingComments.clear()
            pendingJoins.clear()
            pinnedCommentId = null
            _comments.value = emptyList()
        }
    }
}

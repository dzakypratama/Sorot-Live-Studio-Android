package com.sorot.studio.core.domain.state

import com.sorot.studio.core.domain.error.AppError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface BroadcastState {
    data object Idle : BroadcastState
    data object Previewing : BroadcastState
    data class Countdown(val secondsRemaining: Int) : BroadcastState
    data object Connecting : BroadcastState
    data class Live(val startedAtEpochMs: Long) : BroadcastState
    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : BroadcastState
    data class Ended(val summaryId: String) : BroadcastState
    data class FatalError(val error: AppError) : BroadcastState
}

sealed interface BroadcastEvent {
    data object StartPreview : BroadcastEvent
    data class BeginCountdown(val seconds: Int = 3) : BroadcastEvent
    data class TickCountdown(val secondsRemaining: Int) : BroadcastEvent
    data object CancelCountdown : BroadcastEvent
    data object ConnectStream : BroadcastEvent
    data class StreamConnected(val startedAtEpochMs: Long) : BroadcastEvent
    data class ConnectionDropped(val maxAttempts: Int = 5) : BroadcastEvent
    data class RetryReconnect(val attempt: Int, val maxAttempts: Int = 5) : BroadcastEvent
    data class EndBroadcast(val summaryId: String) : BroadcastEvent
    data class Fail(val error: AppError) : BroadcastEvent
    data object Reset : BroadcastEvent
}

data class TransitionOutcome(
    val previous: BroadcastState,
    val current: BroadcastState,
    val accepted: Boolean,
    val shouldCleanupResources: Boolean = false,
)

class BroadcastStateMachine(
    initialState: BroadcastState = BroadcastState.Idle,
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<BroadcastState> = _state.asStateFlow()

    @Synchronized
    fun dispatch(event: BroadcastEvent): TransitionOutcome {
        val current = _state.value
        val next: BroadcastState? = when (current) {
            is BroadcastState.Idle -> when (event) {
                is BroadcastEvent.StartPreview -> BroadcastState.Previewing
                is BroadcastEvent.Fail -> BroadcastState.FatalError(event.error)
                else -> null
            }

            is BroadcastState.Previewing -> when (event) {
                is BroadcastEvent.BeginCountdown -> BroadcastState.Countdown(event.seconds.coerceAtLeast(1))
                is BroadcastEvent.ConnectStream -> BroadcastState.Connecting
                is BroadcastEvent.Fail -> BroadcastState.FatalError(event.error)
                is BroadcastEvent.Reset -> BroadcastState.Idle
                else -> null
            }

            is BroadcastState.Countdown -> when (event) {
                is BroadcastEvent.TickCountdown -> if (event.secondsRemaining > 0) {
                    BroadcastState.Countdown(event.secondsRemaining)
                } else {
                    BroadcastState.Connecting
                }
                is BroadcastEvent.ConnectStream -> BroadcastState.Connecting
                is BroadcastEvent.CancelCountdown -> BroadcastState.Previewing
                is BroadcastEvent.Fail -> BroadcastState.FatalError(event.error)
                else -> null
            }

            is BroadcastState.Connecting -> when (event) {
                is BroadcastEvent.StreamConnected -> BroadcastState.Live(event.startedAtEpochMs)
                is BroadcastEvent.ConnectionDropped -> BroadcastState.Reconnecting(1, event.maxAttempts)
                is BroadcastEvent.EndBroadcast -> BroadcastState.Ended(event.summaryId)
                is BroadcastEvent.Fail -> BroadcastState.FatalError(event.error)
                else -> null
            }

            is BroadcastState.Live -> when (event) {
                is BroadcastEvent.ConnectionDropped -> BroadcastState.Reconnecting(1, event.maxAttempts)
                is BroadcastEvent.EndBroadcast -> BroadcastState.Ended(event.summaryId)
                is BroadcastEvent.Fail -> BroadcastState.FatalError(event.error)
                else -> null
            }

            is BroadcastState.Reconnecting -> when (event) {
                is BroadcastEvent.StreamConnected -> BroadcastState.Live(event.startedAtEpochMs)
                is BroadcastEvent.RetryReconnect -> if (event.attempt <= event.maxAttempts) {
                    BroadcastState.Reconnecting(event.attempt, event.maxAttempts)
                } else {
                    BroadcastState.FatalError(AppError.NetworkError.RtmpDropped)
                }
                is BroadcastEvent.EndBroadcast -> BroadcastState.Ended(event.summaryId)
                is BroadcastEvent.Fail -> BroadcastState.FatalError(event.error)
                else -> null
            }

            is BroadcastState.Ended -> when (event) {
                is BroadcastEvent.Reset -> BroadcastState.Idle
                is BroadcastEvent.StartPreview -> BroadcastState.Previewing
                else -> null
            }

            is BroadcastState.FatalError -> when (event) {
                is BroadcastEvent.Reset -> BroadcastState.Idle
                is BroadcastEvent.StartPreview -> BroadcastState.Previewing
                else -> null
            }
        }

        if (next == null) {
            return TransitionOutcome(
                previous = current,
                current = current,
                accepted = false,
                shouldCleanupResources = false,
            )
        }

        _state.value = next
        val needsCleanup = next is BroadcastState.Ended ||
            next is BroadcastState.FatalError ||
            next is BroadcastState.Idle
        return TransitionOutcome(
            previous = current,
            current = next,
            accepted = true,
            shouldCleanupResources = needsCleanup,
        )
    }
}

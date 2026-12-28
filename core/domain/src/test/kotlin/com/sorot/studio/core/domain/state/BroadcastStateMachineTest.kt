package com.sorot.studio.core.domain.state

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.error.AppError
import org.junit.jupiter.api.Test

class BroadcastStateMachineTest {

    @Test
    fun `executes complete happy path from Idle to Ended`() {
        val sm = BroadcastStateMachine()

        assertThat(sm.dispatch(BroadcastEvent.StartPreview).accepted).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Previewing)

        assertThat(sm.dispatch(BroadcastEvent.BeginCountdown(3)).accepted).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Countdown(3))

        assertThat(sm.dispatch(BroadcastEvent.TickCountdown(0)).accepted).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Connecting)

        assertThat(sm.dispatch(BroadcastEvent.StreamConnected(1000L)).accepted).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Live(1000L))

        val endOutcome = sm.dispatch(BroadcastEvent.EndBroadcast("summary-1"))
        assertThat(endOutcome.accepted).isTrue()
        assertThat(endOutcome.shouldCleanupResources).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Ended("summary-1"))
    }

    @Test
    fun `rejects illegal transition from Idle directly to Live`() {
        val sm = BroadcastStateMachine()
        val outcome = sm.dispatch(BroadcastEvent.StreamConnected(1000L))
        assertThat(outcome.accepted).isFalse()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Idle)
    }

    @Test
    fun `handles reconnect loop and escalates to FatalError after max attempts`() {
        val sm = BroadcastStateMachine(BroadcastState.Live(1000L))

        assertThat(sm.dispatch(BroadcastEvent.ConnectionDropped(maxAttempts = 3)).accepted).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.Reconnecting(1, 3))

        assertThat(sm.dispatch(BroadcastEvent.RetryReconnect(2, 3)).accepted).isTrue()
        assertThat(sm.dispatch(BroadcastEvent.RetryReconnect(3, 3)).accepted).isTrue()

        val failOutcome = sm.dispatch(BroadcastEvent.RetryReconnect(4, 3))
        assertThat(failOutcome.accepted).isTrue()
        assertThat(failOutcome.shouldCleanupResources).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.FatalError(AppError.NetworkError.RtmpDropped))
    }

    @Test
    fun `auth failure stops immediately without reconnect loop`() {
        val sm = BroadcastStateMachine(BroadcastState.Connecting)
        val outcome = sm.dispatch(BroadcastEvent.Fail(AppError.NetworkError.RtmpAuthFailed))

        assertThat(outcome.accepted).isTrue()
        assertThat(outcome.shouldCleanupResources).isTrue()
        assertThat(sm.state.value).isEqualTo(BroadcastState.FatalError(AppError.NetworkError.RtmpAuthFailed))
    }
}

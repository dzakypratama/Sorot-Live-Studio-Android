package com.sorot.studio.core.domain.state

import com.sorot.studio.core.domain.model.BroadcastConfig
import com.sorot.studio.core.domain.model.InteractionMode
import com.sorot.studio.core.domain.model.StreamDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActiveBroadcastConfigHolder @Inject constructor() {
    private val _config = MutableStateFlow(
        BroadcastConfig(
            title = "Siaran Langsung Sorot Studio",
            category = "Ngobrol Santai",
            destination = StreamDestination.LocalSimulator,
            interactionMode = InteractionMode.LOCAL_SIMULATOR,
        ),
    )
    val config: StateFlow<BroadcastConfig> = _config.asStateFlow()

    fun update(newConfig: BroadcastConfig) {
        _config.value = newConfig
    }
}

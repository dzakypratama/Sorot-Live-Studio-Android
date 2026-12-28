package com.sorot.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorot.studio.core.designsystem.theme.MotionTier
import com.sorot.studio.core.designsystem.theme.SorotStudioTheme
import com.sorot.studio.navigation.RootSessionViewModel
import com.sorot.studio.navigation.SorotNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val rootVm: RootSessionViewModel = hiltViewModel()
            val rootState by rootVm.state.collectAsStateWithLifecycle()
            val motionTier = if (rootState.reducedMotion) MotionTier.REDUCED else MotionTier.FULL

            SorotStudioTheme(motionTier = motionTier) {
                SorotNavHost(rootState = rootState)
            }
        }
    }
}

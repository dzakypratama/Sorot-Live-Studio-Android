package com.sorot.studio

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sorot.studio.databinding.ActivityMainBinding
import com.sorot.studio.feature.analytics.AnalyticsHistoryFragment
import com.sorot.studio.feature.analytics.BroadcastSummaryFragment
import com.sorot.studio.feature.auth.AccountSettingsFragment
import com.sorot.studio.feature.auth.TikTokAuthFragment
import com.sorot.studio.feature.broadcast.LiveBroadcastFragment
import com.sorot.studio.feature.onboarding.OnboardingFragment
import com.sorot.studio.feature.prelive.PreLiveStudioFragment
import com.sorot.studio.navigation.RootSessionViewModel
import com.sorot.studio.navigation.StudioHubFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity :
    AppCompatActivity(),
    TikTokAuthFragment.Host,
    OnboardingFragment.Host,
    PreLiveStudioFragment.Host,
    LiveBroadcastFragment.Host,
    BroadcastSummaryFragment.Host,
    AnalyticsHistoryFragment.Host,
    AccountSettingsFragment.Host {

    private lateinit var binding: ActivityMainBinding
    private val rootViewModel: RootSessionViewModel by viewModels()
    private var initialRouted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState != null) {
            initialRouted = true
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                rootViewModel.state.collect { state ->
                    if (!initialRouted && state.initialized) {
                        initialRouted = true
                        val initialFragment: Fragment = when {
                            state.session == null -> TikTokAuthFragment()
                            !state.onboardingCompleted -> OnboardingFragment()
                            else -> StudioHubFragment()
                        }
                        replaceRoot(initialFragment)
                    }
                }
            }
        }
    }

    private fun replaceRoot(fragment: Fragment) {
        supportFragmentManager.commit {
            replace(R.id.mainFragmentContainer, fragment)
        }
    }

    override fun onAuthenticated() {
        val next = if (rootViewModel.state.value.onboardingCompleted) {
            StudioHubFragment()
        } else {
            OnboardingFragment()
        }
        replaceRoot(next)
    }

    override fun onOnboardingFinished() {
        replaceRoot(StudioHubFragment())
    }

    override fun onGoLive() {
        replaceRoot(LiveBroadcastFragment())
    }

    override fun onRecoverUnfinished(summaryId: String) {
        replaceRoot(BroadcastSummaryFragment.newInstance(summaryId))
    }

    override fun onBroadcastEnded(summaryId: String) {
        replaceRoot(BroadcastSummaryFragment.newInstance(summaryId))
    }

    override fun onOpenSummary(summaryId: String) {
        replaceRoot(BroadcastSummaryFragment.newInstance(summaryId))
    }

    override fun onSummaryDone() {
        replaceRoot(StudioHubFragment())
    }

    override fun onSignedOut() {
        replaceRoot(TikTokAuthFragment())
    }
}

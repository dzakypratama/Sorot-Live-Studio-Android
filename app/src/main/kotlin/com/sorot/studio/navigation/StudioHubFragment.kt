package com.sorot.studio.navigation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.sorot.studio.R
import com.sorot.studio.databinding.FragmentStudioHubBinding
import com.sorot.studio.feature.analytics.AnalyticsHistoryFragment
import com.sorot.studio.feature.auth.AccountSettingsFragment
import com.sorot.studio.feature.prelive.PreLiveStudioFragment
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class StudioHubFragment : Fragment() {

    private var _binding: FragmentStudioHubBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentStudioHubBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (savedInstanceState == null) {
            showTab(R.id.nav_studio)
        }

        binding.bottomNavHub.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
    }

    private fun showTab(itemId: Int) {
        val tag = "tab_$itemId"
        val existing = childFragmentManager.findFragmentByTag(tag)
        val fragment = existing ?: when (itemId) {
            R.id.nav_analytics -> AnalyticsHistoryFragment()
            R.id.nav_account -> AccountSettingsFragment()
            else -> PreLiveStudioFragment()
        }
        childFragmentManager.commit {
            replace(R.id.hubTabContainer, fragment, tag)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

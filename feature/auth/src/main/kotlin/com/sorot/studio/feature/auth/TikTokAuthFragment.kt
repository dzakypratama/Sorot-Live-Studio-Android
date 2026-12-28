package com.sorot.studio.feature.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sorot.studio.feature.auth.databinding.FragmentTiktokAuthBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class TikTokAuthFragment : Fragment() {

    interface Host {
        fun onAuthenticated()
    }

    private var _binding: FragmentTiktokAuthBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()
    private var navigated = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentTiktokAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.cbAge18Plus.setOnCheckedChangeListener { _, isChecked ->
            if (viewModel.uiState.value.ageConfirmed18Plus != isChecked) {
                viewModel.toggleAgeConfirmed(isChecked)
            }
        }
        binding.cbGuidelines.setOnCheckedChangeListener { _, isChecked ->
            if (viewModel.uiState.value.guidelinesAccepted != isChecked) {
                viewModel.toggleGuidelinesAccepted(isChecked)
            }
        }
        binding.btnTikTokLogin.setOnClickListener {
            activity?.let(viewModel::startTikTokLogin)
        }
        binding.btnDemoLogin.setOnClickListener {
            viewModel.signInWithDemoAccount()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (state.session != null && !navigated) {
                        navigated = true
                        (activity as? Host)?.onAuthenticated()
                        return@collect
                    }
                    if (binding.cbAge18Plus.isChecked != state.ageConfirmed18Plus) {
                        binding.cbAge18Plus.isChecked = state.ageConfirmed18Plus
                    }
                    if (binding.cbGuidelines.isChecked != state.guidelinesAccepted) {
                        binding.cbGuidelines.isChecked = state.guidelinesAccepted
                    }
                    binding.tvErrorMessage.isVisible = state.errorMessage != null
                    binding.tvErrorMessage.text = state.errorMessage.orEmpty()
                    binding.btnTikTokLogin.isEnabled = !state.isLoading
                    binding.btnTikTokLogin.text = if (state.isLoading) "" else "Masuk dengan TikTok"
                    binding.pbLoading.isVisible = state.isLoading
                    binding.btnDemoLogin.isVisible = state.isDebugBuild
                    binding.btnDemoLogin.isEnabled = !state.isLoading
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

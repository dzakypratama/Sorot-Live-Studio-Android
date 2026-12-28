package com.sorot.studio.feature.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.sorot.studio.core.designsystem.theme.SorotColors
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
        binding.btnConfigureClientKey.setOnClickListener {
            showClientKeyDialog()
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
                    val feedback = state.errorMessage ?: state.infoMessage
                    binding.tvErrorMessage.isVisible = feedback != null
                    binding.tvErrorMessage.text = feedback.orEmpty()
                    binding.tvErrorMessage.setTextColor(
                        if (state.errorMessage != null) SorotColors.AccentPrimary else SorotColors.StatusGood,
                    )
                    binding.btnTikTokLogin.isEnabled = !state.isLoading
                    val hasRealKey = activity?.let(viewModel::hasValidTikTokClientKey) == true
                    binding.btnTikTokLogin.text = when {
                        state.isLoading -> ""
                        hasRealKey -> "Masuk dengan TikTok"
                        else -> "Mulai Sorot LIVE Studio"
                    }
                    binding.pbLoading.isVisible = state.isLoading
                    binding.btnDemoLogin.isVisible = true
                    binding.btnDemoLogin.isEnabled = !state.isLoading
                }
            }
        }
    }

    private fun showClientKeyDialog() {
        val act = activity ?: return
        val currentKey = viewModel.getCurrentClientKeyForDisplay(act)
        val container = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 20, 48, 8)
        }
        val input = EditText(act).apply {
            hint = "Tempel Client Key dari developers.tiktok.com"
            setText(if (currentKey.contains("placeholder", ignoreCase = true)) "" else currentKey)
            setTextColor(SorotColors.TextPrimary)
            setHintTextColor(SorotColors.TextSecondary)
        }
        container.addView(input)

        MaterialAlertDialogBuilder(act)
            .setTitle("Konfigurasi TikTok Client Key")
            .setMessage(
                "Untuk login OAuth resmi TikTok, masukkan Client Key aplikasi yang terdaftar di TikTok for Developers (Login Kit). " +
                    "Kosongkan jika ingin langsung memakai mode Studio RTMP/RTMPS tanpa OAuth.",
            )
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                viewModel.saveCustomTikTokClientKey(act, input.text.toString())
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

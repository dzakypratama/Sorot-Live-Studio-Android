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
import coil.load
import coil.transform.CircleCropTransformation
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.feature.auth.databinding.FragmentAccountSettingsBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AccountSettingsFragment : Fragment() {

    interface Host {
        fun onSignedOut()
    }

    private var _binding: FragmentAccountSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAccountSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSignOut.setOnClickListener {
            viewModel.signOut()
            (parentFragment as? Host ?: activity as? Host)?.onSignedOut()
        }
        binding.btnDeleteAccount.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Hapus Akun & Data Lokal?")
                .setMessage(
                    "Tindakan ini akan mencabut sesi TikTok di Sorot Studio, menghapus Stream Key terenkripsi, dan menghapus riwayat siaran lokal secara permanen.",
                )
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus Permanen") { _, _ ->
                    viewModel.confirmDeleteAccount()
                    (parentFragment as? Host ?: activity as? Host)?.onSignedOut()
                }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val session = state.session
                    binding.cardAccount.isVisible = session != null
                    if (session != null) {
                        val user = session.user
                        binding.tvDisplayName.text = user.displayName
                        binding.tvUsername.text = "@${user.username}"
                        binding.ivVerified.isVisible = user.isVerified
                        binding.tvFollowerCount.text = SorotFormatters.formatCompactCount(user.followerCount)
                        binding.tvEligibility.text = if (user.isEstimatedLiveEligible) "Layak LIVE" else "< 1K pengikut"
                        binding.tvEligibility.setTextColor(
                            if (user.isEstimatedLiveEligible) SorotColors.StatusGood else SorotColors.StatusWarn,
                        )
                        if (!user.avatarUrl.isNullOrBlank()) {
                            binding.ivAvatar.isVisible = true
                            binding.tvAvatarInitial.isVisible = false
                            binding.ivAvatar.load(user.avatarUrl) {
                                transformations(CircleCropTransformation())
                            }
                        } else {
                            binding.ivAvatar.isVisible = false
                            binding.tvAvatarInitial.isVisible = true
                            binding.tvAvatarInitial.text = user.displayName.take(1).uppercase()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

package com.sorot.studio.feature.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.feature.onboarding.databinding.FragmentOnboardingBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class OnboardingFragment : Fragment() {

    interface Host {
        fun onOnboardingFinished()
    }

    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!
    private val viewModel: OnboardingViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val current = viewModel.uiState.value
        val cam = results[Manifest.permission.CAMERA] ?: current.cameraGranted
        val mic = results[Manifest.permission.RECORD_AUDIO] ?: current.micGranted
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results[Manifest.permission.POST_NOTIFICATIONS] ?: current.notificationGranted
        } else {
            true
        }
        viewModel.updatePermissions(cam, mic, notif, permanentlyDenied = (!cam || !mic))
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentOnboardingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnProbeNetwork.setOnClickListener {
            viewModel.runNetworkCalibration()
        }
        binding.btnGrantPermissions.setOnClickListener {
            val perms = buildList {
                add(Manifest.permission.CAMERA)
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
        binding.btnOpenSettings.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().packageName, null),
            )
            startActivity(intent)
        }
        binding.btnEnterStudio.setOnClickListener {
            viewModel.completeOnboarding {
                (activity as? Host)?.onOnboardingFinished()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.ivCameraCheck.isVisible = state.cameraGranted
                    binding.ivCameraIcon.imageTintList = ColorStateList.valueOf(
                        if (state.cameraGranted) SorotColors.StatusGood else SorotColors.AccentPrimary,
                    )
                    binding.ivMicCheck.isVisible = state.micGranted
                    binding.ivMicIcon.imageTintList = ColorStateList.valueOf(
                        if (state.micGranted) SorotColors.StatusGood else SorotColors.AccentPrimary,
                    )
                    binding.ivNotifCheck.isVisible = state.notificationGranted
                    binding.ivNotifIcon.imageTintList = ColorStateList.valueOf(
                        if (state.notificationGranted) SorotColors.StatusGood else SorotColors.AccentPrimary,
                    )

                    binding.btnProbeNetwork.isEnabled = !state.isProbingNetwork
                    binding.btnProbeNetwork.text = if (state.isProbingNetwork) "Menguji..." else "Uji"

                    val uploadKbps = state.estimatedUploadKbps
                    if (uploadKbps != null) {
                        binding.tvNetworkStatus.text =
                            "Estimasi unggah: ${SorotFormatters.formatBitrate(uploadKbps)} • Rekomendasi: ${state.recommendedProfile.label}"
                        binding.tvNetworkStatus.setTextColor(SorotColors.StatusGood)
                    } else {
                        binding.tvNetworkStatus.text =
                            "Preset default: ${state.recommendedProfile.label} (H.264 GOP 2s, AAC 44.1 kHz)"
                        binding.tvNetworkStatus.setTextColor(SorotColors.TextSecondary)
                    }

                    binding.btnGrantPermissions.isVisible = !state.readyToProceed
                    binding.btnOpenSettings.isVisible = !state.readyToProceed && state.permanentlyDenied
                    binding.btnEnterStudio.isVisible = state.readyToProceed
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val ctx = requireContext()
        val cam = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val mic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        viewModel.updatePermissions(cam, mic, notif, permanentlyDenied = viewModel.uiState.value.permanentlyDenied && (!cam || !mic))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

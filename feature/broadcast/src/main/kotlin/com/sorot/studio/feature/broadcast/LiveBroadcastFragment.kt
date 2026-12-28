package com.sorot.studio.feature.broadcast

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.pedro.library.view.OpenGlView
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.domain.state.BroadcastState
import com.sorot.studio.feature.broadcast.databinding.FragmentLiveBroadcastBinding
import com.sorot.studio.feature.broadcast.databinding.SheetStreamQualityBinding
import com.sorot.studio.feature.moderation.AudienceModerationBottomSheet
import com.sorot.studio.feature.prelive.studio.TikTokLiveStudioShellController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LiveBroadcastFragment : Fragment() {

    interface Host {
        fun onBroadcastEnded(summaryId: String)
    }

    private var _binding: FragmentLiveBroadcastBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BroadcastViewModel by viewModels()

    private lateinit var shellController: TikTokLiveStudioShellController
    private var navigatedSummary = false
    private var showingEndDialog = false
    private var showingForceStopDialog = false
    private var qualityDialog: BottomSheetDialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentLiveBroadcastBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    viewModel.setShowEndConfirmDialog(true)
                }
            },
        )

        shellController = TikTokLiveStudioShellController(
            context = requireContext(),
            binding = binding.studioShell,
            controller = viewModel.workspaceController,
            onChatDraftChanged = viewModel::onHostCommentDraftChanged,
            onSendChat = viewModel::sendHostComment,
            onSwitchCamera = viewModel::switchCamera,
            onToggleMic = viewModel::toggleMic,
            onEditLiveInfo = null,
            onOpenStreamSettings = { viewModel.setShowQualitySheet(true) },
            onOpenModeration = { viewModel.setShowModerationSheet(true) },
            onPrimaryLiveCta = { viewModel.setShowEndConfirmDialog(true) },
        )

        val openGlView = OpenGlView(requireContext())
        viewModel.streamEngine.attachPreview(openGlView)
        shellController.attachCameraView(openGlView)
        viewModel.startSessionIfNeeded()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    viewModel.uiState,
                    viewModel.workspaceController.state,
                ) { state, workspace -> state to workspace }.collect { (state, workspace) ->
                    val endedId = state.endedSummaryId
                    if (endedId != null && state.forceStoppedReason == null && !navigatedSummary) {
                        navigatedSummary = true
                        (activity as? Host)?.onBroadcastEnded(endedId)
                        return@collect
                    }

                    val isLive = state.broadcastState is BroadcastState.Live ||
                        state.broadcastState is BroadcastState.Reconnecting

                    shellController.render(
                        workspace = workspace,
                        isLive = isLive,
                        elapsedSeconds = state.elapsedSeconds,
                        title = state.config.title,
                        subtitle = "${state.config.category}  ·  ${state.config.destination.label}",
                        thumbnailUri = state.config.thumbnailUri,
                        creatorName = state.creatorName,
                        isMicMuted = state.isMicMuted,
                        comments = state.comments,
                        chatDraft = state.hostCommentDraft,
                        statusMessage = state.statusMessage,
                    )

                    if (state.showQualitySheet && qualityDialog == null) {
                        showQualityBottomSheet(state)
                    } else if (!state.showQualitySheet && qualityDialog != null) {
                        qualityDialog?.dismiss()
                        qualityDialog = null
                    }

                    if (state.showModerationSheet) {
                        viewModel.setShowModerationSheet(false)
                        if (childFragmentManager.findFragmentByTag(AudienceModerationBottomSheet.TAG) == null) {
                            AudienceModerationBottomSheet().apply {
                                configure(
                                    broadcastId = state.broadcastId,
                                    viewers = state.viewers,
                                    onAppliedLocally = viewModel::applyLocalModeration,
                                )
                            }.show(childFragmentManager, AudienceModerationBottomSheet.TAG)
                        }
                    }

                    if (state.showEndConfirmDialog && !showingEndDialog) {
                        showingEndDialog = true
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Akhiri Siaran LIVE?")
                            .setMessage(
                                "Siaran ke ${state.config.destination.label} akan dihentikan dan ringkasan performa akan disimpan otomatis.",
                            )
                            .setNegativeButton("Lanjut Siaran") { _, _ ->
                                showingEndDialog = false
                                viewModel.setShowEndConfirmDialog(false)
                            }
                            .setPositiveButton("Akhiri LIVE") { _, _ ->
                                showingEndDialog = false
                                viewModel.finishBroadcastNow()
                            }
                            .setOnCancelListener {
                                showingEndDialog = false
                                viewModel.setShowEndConfirmDialog(false)
                            }
                            .show()
                    }

                    val forceReason = state.forceStoppedReason
                    if (forceReason != null && !showingForceStopDialog) {
                        showingForceStopDialog = true
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Siaran LIVE Dihentikan")
                            .setMessage(
                                "Alasan: $forceReason. Anda dapat meninjau Pedoman Komunitas atau mengajukan banding.",
                            )
                            .setCancelable(false)
                            .setPositiveButton("Lihat Ringkasan") { _, _ ->
                                state.endedSummaryId?.let { id ->
                                    (activity as? Host)?.onBroadcastEnded(id)
                                }
                            }
                            .show()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.startPerformanceMonitoring()
    }

    override fun onStop() {
        super.onStop()
        viewModel.stopPerformanceMonitoring()
    }

    override fun onDestroyView() {
        qualityDialog?.dismiss()
        qualityDialog = null
        super.onDestroyView()
        _binding = null
    }

    private fun showQualityBottomSheet(state: BroadcastUiState) {
        val profile = state.activeProfile
        val dialog = BottomSheetDialog(requireContext())
        val sb = SheetStreamQualityBinding.inflate(layoutInflater)
        dialog.setContentView(sb.root)

        sb.tvQualitySpecs.text =
            "${profile.height}p · ${profile.fps} FPS · keyframe tiap ${profile.keyframeIntervalSec}d · AAC ${profile.audioSampleRateHz / 1000} kHz"

        val minKbps = profile.minBitrateKbps.toFloat()
        val maxKbps = profile.maxBitrateKbps.toFloat().coerceAtLeast(minKbps + 100f)
        val currentKbps = state.telemetry.targetBitrateKbps.toFloat().coerceIn(minKbps, maxKbps)

        sb.sliderBitrate.valueFrom = minKbps
        sb.sliderBitrate.valueTo = maxKbps
        sb.sliderBitrate.value = currentKbps
        sb.tvTargetBitrate.text = "Bitrate target ${SorotFormatters.formatBitrate(currentKbps.toInt())}"

        sb.sliderBitrate.addOnChangeListener { _, value, _ ->
            sb.tvTargetBitrate.text = "Bitrate target ${SorotFormatters.formatBitrate(value.toInt())}"
        }
        sb.sliderBitrate.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) = Unit
            override fun onStopTrackingTouch(slider: Slider) {
                viewModel.updateStreamBitrate(slider.value.toInt())
            }
        })

        dialog.setOnDismissListener {
            qualityDialog = null
            viewModel.setShowQualitySheet(false)
        }
        qualityDialog = dialog
        dialog.show()
    }
}

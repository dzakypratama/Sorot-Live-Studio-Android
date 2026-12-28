package com.sorot.studio.feature.analytics

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.feature.analytics.databinding.FragmentBroadcastSummaryBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale

@AndroidEntryPoint
class BroadcastSummaryFragment : Fragment() {

    interface Host {
        fun onSummaryDone()
    }

    private var _binding: FragmentBroadcastSummaryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AnalyticsViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentBroadcastSummaryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val summaryId = requireArguments().getString(ARG_SUMMARY_ID).orEmpty()
        viewModel.loadSummary(summaryId)

        binding.btnBackToStudio.setOnClickListener {
            (activity as? Host)?.onSummaryDone()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val summary = state.selectedSummary
                    binding.tvLoading.isVisible = summary == null
                    binding.contentContainer.isVisible = summary != null
                    if (summary != null) {
                        binding.tvSummaryTitle.text = summary.title
                        binding.tvSummaryMeta.text = "${summary.destinationLabel} • ${summary.category}" +
                            if (summary.isPartialRecovery) " • Pemulihan Parsial" else ""
                        binding.tvKpiDuration.text = SorotFormatters.formatDuration(summary.durationSeconds)
                        binding.tvKpiPeakViewers.text = summary.peakViewers.toString()
                        binding.tvKpiUniqueViewers.text = summary.uniqueViewers.toString()
                        binding.tvKpiNewFollowers.text = "+${summary.newFollowers}"
                        binding.tvKpiGiftCoins.text = summary.totalGiftCoins.toString()
                        binding.tvKpiComments.text = summary.totalComments.toString()
                        binding.viewerCurveChart.points = summary.timeline
                        binding.tvEncoderHealth.text =
                            "Bitrate rata-rata: ${SorotFormatters.formatBitrate(summary.averageBitrateKbps)} • " +
                                "FPS rata-rata: ${String.format(Locale.US, "%.1f", summary.averageFps)}"
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_SUMMARY_ID = "summary_id"

        fun newInstance(summaryId: String) = BroadcastSummaryFragment().apply {
            arguments = bundleOf(ARG_SUMMARY_ID to summaryId)
        }
    }
}

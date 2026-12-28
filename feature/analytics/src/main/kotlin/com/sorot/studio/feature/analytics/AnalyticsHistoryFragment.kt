package com.sorot.studio.feature.analytics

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
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.feature.analytics.databinding.FragmentAnalyticsHistoryBinding
import com.sorot.studio.feature.analytics.databinding.ItemBroadcastHistoryBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AnalyticsHistoryFragment : Fragment() {

    interface Host {
        fun onOpenSummary(summaryId: String)
    }

    private var _binding: FragmentAnalyticsHistoryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AnalyticsViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAnalyticsHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val adapter = HistoryAdapter { id ->
            (parentFragment as? Host ?: activity as? Host)?.onOpenSummary(id)
        }
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.tvEmptyHistory.isVisible = state.history.isEmpty()
                    binding.rvHistory.isVisible = state.history.isNotEmpty()
                    adapter.submitList(state.history)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class HistoryAdapter(
        private val onClick: (String) -> Unit,
    ) : ListAdapter<BroadcastSummary, HistoryAdapter.VH>(DIFF) {

        class VH(val binding: ItemBroadcastHistoryBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemBroadcastHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = getItem(position)
            holder.binding.tvHistoryTitle.text = item.title
            holder.binding.tvHistoryMeta.text =
                "${item.destinationLabel} • ${SorotFormatters.formatDuration(item.durationSeconds)} • " +
                    "Puncak ${item.peakViewers} penonton • ${SorotFormatters.formatBitrate(item.averageBitrateKbps)}"
            holder.binding.root.setOnClickListener { onClick(item.id) }
        }

        companion object {
            val DIFF = object : DiffUtil.ItemCallback<BroadcastSummary>() {
                override fun areItemsTheSame(oldItem: BroadcastSummary, newItem: BroadcastSummary) = oldItem.id == newItem.id
                override fun areContentsTheSame(oldItem: BroadcastSummary, newItem: BroadcastSummary) = oldItem == newItem
            }
        }
    }
}

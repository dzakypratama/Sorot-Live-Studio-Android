package com.sorot.studio.feature.moderation

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ReportReason
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.feature.moderation.databinding.ItemViewerModerationBinding
import com.sorot.studio.feature.moderation.databinding.SheetAudienceModerationBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AudienceModerationBottomSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAudienceModerationBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ModerationViewModel by viewModels()

    private var broadcastId: String = ""
    private var initialViewers: List<ViewerMember> = emptyList()
    private var onAppliedLocally: (String, ModerationAction) -> Unit = { _, _ -> }
    private var selectedTab: Int = 0
    private var lastKeywords: Set<String> = emptySet()

    fun configure(
        broadcastId: String,
        viewers: List<ViewerMember>,
        onAppliedLocally: (String, ModerationAction) -> Unit,
    ) {
        this.broadcastId = broadcastId
        this.initialViewers = viewers
        this.onAppliedLocally = onAppliedLocally
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = SheetAudienceModerationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.syncViewers(initialViewers)

        val tabs = listOf("Penonton", "Mod & Blokir", "Privasi & Filter")
        tabs.forEach { title ->
            binding.tabLayoutModeration.addTab(binding.tabLayoutModeration.newTab().setText(title))
        }

        val adapter = ViewerAdapter(
            onModToggle = { viewer ->
                val act = if (viewer.isModerator) ModerationAction.DEMOTE_MODERATOR else ModerationAction.PROMOTE_MODERATOR
                viewModel.applyViewerAction(broadcastId, viewer, act, onAppliedLocally)
            },
            onMuteToggle = { viewer ->
                val act = if (viewer.isMuted) ModerationAction.UNMUTE else ModerationAction.MUTE
                viewModel.applyViewerAction(broadcastId, viewer, act, onAppliedLocally)
            },
            onBlock = { viewer ->
                viewModel.applyViewerAction(broadcastId, viewer, ModerationAction.BLOCK, onAppliedLocally)
            },
            onUnblock = { viewer ->
                viewModel.applyViewerAction(broadcastId, viewer, ModerationAction.UNBLOCK, onAppliedLocally)
            },
            onReport = { viewer -> showReportDialog(viewer) },
        )
        binding.rvViewers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvViewers.adapter = adapter

        binding.tabLayoutModeration.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                selectedTab = tab?.position ?: 0
                renderState(viewModel.uiState.value, adapter)
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        binding.switchFollowersOnly.setOnCheckedChangeListener { _, isChecked ->
            if (viewModel.uiState.value.rule.followersOnlyChat != isChecked) {
                viewModel.toggleFollowersOnlyChat(isChecked)
            }
        }
        binding.chipSlow0.setOnClickListener { viewModel.updateSlowMode(0) }
        binding.chipSlow5.setOnClickListener { viewModel.updateSlowMode(5) }
        binding.chipSlow15.setOnClickListener { viewModel.updateSlowMode(15) }
        binding.chipSlow30.setOnClickListener { viewModel.updateSlowMode(30) }

        binding.etBlockedKeyword.doAfterTextChanged { text ->
            val value = text?.toString().orEmpty()
            if (viewModel.uiState.value.newKeywordInput != value) {
                viewModel.onKeywordInputChanged(value)
            }
        }
        binding.btnAddKeyword.setOnClickListener {
            viewModel.addBlockedKeyword()
            binding.etBlockedKeyword.setText("")
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderState(state, adapter)
                }
            }
        }
    }

    private fun renderState(state: ModerationUiState, adapter: ViewerAdapter) {
        binding.tvFeedback.isVisible = state.feedbackMessage != null
        binding.tvFeedback.text = state.feedbackMessage.orEmpty()

        val isFilterTab = selectedTab == 2
        binding.scrollFilterTab.isVisible = isFilterTab
        if (!isFilterTab) {
            val list = if (selectedTab == 0) {
                state.viewers.filterNot { it.isBlocked }
            } else {
                state.viewers.filter { it.isModerator || it.isBlocked || it.isMuted }
            }
            binding.tvEmptyViewers.isVisible = list.isEmpty()
            binding.tvEmptyViewers.text = if (selectedTab == 0) {
                "Daftar penonton muncul saat terhubung ke Relay Bridge WSS atau Simulator."
            } else {
                "Belum ada moderator atau penonton yang dibatasi."
            }
            binding.rvViewers.isVisible = list.isNotEmpty()
            adapter.submit(list, managedMode = selectedTab == 1)
        } else {
            binding.tvEmptyViewers.isVisible = false
            binding.rvViewers.isVisible = false
            if (binding.switchFollowersOnly.isChecked != state.rule.followersOnlyChat) {
                binding.switchFollowersOnly.isChecked = state.rule.followersOnlyChat
            }
            val slowId = when (state.rule.slowModeSeconds) {
                5 -> R.id.chipSlow5
                15 -> R.id.chipSlow15
                30 -> R.id.chipSlow30
                else -> R.id.chipSlow0
            }
            if (binding.chipGroupSlowMode.checkedChipId != slowId) {
                binding.chipGroupSlowMode.check(slowId)
            }
            val keywords = state.rule.blockedKeywords.toSet()
            if (keywords != lastKeywords) {
                lastKeywords = keywords
                binding.chipGroupKeywords.removeAllViews()
                state.rule.blockedKeywords.forEach { word ->
                    val chip = Chip(requireContext()).apply {
                        text = word
                        isCloseIconVisible = true
                        setOnCloseIconClickListener { viewModel.removeBlockedKeyword(word) }
                    }
                    binding.chipGroupKeywords.addView(chip)
                }
            }
        }
    }

    private fun showReportDialog(viewer: ViewerMember) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val radioGroup = RadioGroup(ctx)
        ReportReason.entries.forEachIndexed { idx, reason ->
            val rb = RadioButton(ctx).apply {
                id = idx + 1
                text = reason.label
                tag = reason
                setTextColor(SorotColors.TextPrimary)
            }
            radioGroup.addView(rb)
            if (reason == ReportReason.HARASSMENT) radioGroup.check(rb.id)
        }
        val notesInput = EditText(ctx).apply {
            hint = "Catatan tambahan (opsional)"
            setTextColor(SorotColors.TextPrimary)
            setHintTextColor(SorotColors.TextSecondary)
        }
        container.addView(radioGroup)
        container.addView(notesInput)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Laporkan ${viewer.displayName}")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Kirim Laporan") { _, _ ->
                val checkedId = radioGroup.checkedRadioButtonId
                val reason = (radioGroup.findViewById<RadioButton>(checkedId)?.tag as? ReportReason)
                    ?: ReportReason.HARASSMENT
                viewModel.submitReport(
                    broadcastId = broadcastId,
                    targetUserId = viewer.userId,
                    commentId = null,
                    reason = reason,
                    notes = notesInput.text.toString().take(180),
                )
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class ViewerAdapter(
        private val onModToggle: (ViewerMember) -> Unit,
        private val onMuteToggle: (ViewerMember) -> Unit,
        private val onBlock: (ViewerMember) -> Unit,
        private val onUnblock: (ViewerMember) -> Unit,
        private val onReport: (ViewerMember) -> Unit,
    ) : RecyclerView.Adapter<ViewerAdapter.VH>() {

        private var items: List<ViewerMember> = emptyList()
        private var managedMode: Boolean = false

        fun submit(list: List<ViewerMember>, managedMode: Boolean) {
            this.items = list
            this.managedMode = managedMode
            notifyDataSetChanged()
        }

        class VH(val binding: ItemViewerModerationBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemViewerModerationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val viewer = items[position]
            val b = holder.binding
            b.tvViewerName.text = viewer.displayName
            if (managedMode) {
                val status = buildList {
                    if (viewer.isModerator) add("Moderator")
                    if (viewer.isMuted) add("Dibisukan")
                    if (viewer.isBlocked) add("Diblokir")
                }.joinToString(" • ")
                b.tvViewerMeta.text = status
                b.btnMod.isVisible = false
                b.btnMute.isVisible = false
                b.btnBlock.isVisible = false
                b.btnReport.isVisible = false
                b.btnUnblock.isVisible = viewer.isBlocked
                b.btnUnblock.setOnClickListener { onUnblock(viewer) }
            } else {
                b.tvViewerMeta.text = "@${viewer.username}" + if (viewer.isModerator) " • MOD" else ""
                b.btnMod.isVisible = true
                b.btnMute.isVisible = true
                b.btnBlock.isVisible = true
                b.btnReport.isVisible = true
                b.btnUnblock.isVisible = false
                b.btnMod.imageTintList = ColorStateList.valueOf(
                    if (viewer.isModerator) SorotColors.StatusGood else SorotColors.TextSecondary,
                )
                b.btnMute.imageTintList = ColorStateList.valueOf(
                    if (viewer.isMuted) SorotColors.StatusWarn else SorotColors.TextSecondary,
                )
                b.btnMod.setOnClickListener { onModToggle(viewer) }
                b.btnMute.setOnClickListener { onMuteToggle(viewer) }
                b.btnBlock.setOnClickListener { onBlock(viewer) }
                b.btnReport.setOnClickListener { onReport(viewer) }
            }
        }
    }

    companion object {
        const val TAG = "AudienceModerationBottomSheet"
    }
}

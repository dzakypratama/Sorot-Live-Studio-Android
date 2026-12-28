package com.sorot.studio.feature.prelive

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.pedro.library.view.OpenGlView
import com.sorot.studio.core.domain.model.BroadcastPrivacy
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.feature.prelive.databinding.FragmentPreliveStudioBinding
import com.sorot.studio.feature.prelive.databinding.SheetEditLiveInfoBinding
import com.sorot.studio.feature.prelive.databinding.SheetTiktokDestinationBinding
import com.sorot.studio.feature.prelive.studio.TikTokLiveStudioShellController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private val StudioCategories = listOf(
    "Ngobrol Santai",
    "Gaming",
    "Musik",
    "Edukasi",
    "Ulasan Produk",
    "Kuliner",
)

private fun BroadcastPrivacy.label(): String = when (this) {
    BroadcastPrivacy.PUBLIC -> "Publik"
    BroadcastPrivacy.FOLLOWERS_ONLY -> "Pengikut"
    BroadcastPrivacy.PRIVATE_TEST -> "Privat"
}

@AndroidEntryPoint
class PreLiveStudioFragment : Fragment() {

    interface Host {
        fun onGoLive()
        fun onRecoverUnfinished(summaryId: String)
    }

    private var _binding: FragmentPreliveStudioBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PreLiveViewModel by viewModels()

    private lateinit var shellController: TikTokLiveStudioShellController
    private var destinationDialog: BottomSheetDialog? = null
    private var destinationBinding: SheetTiktokDestinationBinding? = null

    private val photoPicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        viewModel.onThumbnailSelected(uri?.toString())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentPreliveStudioBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        shellController = TikTokLiveStudioShellController(
            context = requireContext(),
            binding = binding.studioShell,
            controller = viewModel.workspaceController,
            onChatDraftChanged = {},
            onSendChat = {},
            onSwitchCamera = viewModel::switchCamera,
            onToggleMic = viewModel::toggleMic,
            onEditLiveInfo = ::showEditLiveInfoSheet,
            onOpenStreamSettings = { viewModel.openDestinationSheet(true) },
            onOpenModeration = null,
            onPrimaryLiveCta = {
                viewModel.startGoLiveCountdown {
                    (parentFragment as? Host ?: activity as? Host)?.onGoLive()
                }
            },
        )

        val openGlView = OpenGlView(requireContext())
        viewModel.streamEngine.attachPreview(openGlView)
        shellController.attachCameraView(openGlView)

        binding.btnDismissRecovery.setOnClickListener { viewModel.dismissUnfinishedRecovery() }
        binding.btnCancelCountdown.setOnClickListener { viewModel.cancelCountdown() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    viewModel.uiState,
                    viewModel.workspaceController.state,
                ) { state, workspace -> state to workspace }.collect { (state, workspace) ->
                    val statusMessage = state.validationError

                    shellController.render(
                        workspace = workspace,
                        isLive = false,
                        elapsedSeconds = 0L,
                        title = state.title,
                        subtitle = "${state.category}  ·  ${state.privacy.label()}",
                        thumbnailUri = state.thumbnailUri,
                        creatorName = state.creatorName,
                        isMicMuted = state.isMicMuted,
                        comments = emptyList(),
                        chatDraft = "",
                        statusMessage = statusMessage,
                    )

                    val unfinished = state.unfinishedBroadcast
                    binding.bannerUnfinished.isVisible = unfinished != null
                    if (unfinished != null) {
                        binding.btnRecoverSummary.setOnClickListener {
                            (parentFragment as? Host ?: activity as? Host)?.onRecoverUnfinished(unfinished.id)
                        }
                    }

                    val sec = state.countdownSeconds
                    binding.overlayCountdown.isVisible = sec != null
                    if (sec != null) {
                        binding.tvCountdownNumber.text = sec.toString()
                    }

                    if (state.showDestinationSheet) {
                        ensureDestinationSheetShown(state)
                    } else {
                        dismissDestinationSheet()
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
        viewModel.cancelCountdown()
    }

    override fun onDestroyView() {
        dismissDestinationSheet()
        super.onDestroyView()
        _binding = null
    }

    private fun showEditLiveInfoSheet() {
        val state = viewModel.uiState.value
        val workspace = viewModel.workspaceController.state.value
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = SheetEditLiveInfoBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        if (!state.thumbnailUri.isNullOrBlank()) {
            sheetBinding.ivPickCover.load(state.thumbnailUri)
        }
        sheetBinding.ivPickCover.setOnClickListener {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        sheetBinding.etLiveTopic.setText(state.title)
        sheetBinding.etLiveTopic.doAfterTextChanged { viewModel.onTitleChanged(it?.toString().orEmpty()) }

        sheetBinding.etLiveDescription.setText(workspace.liveDescription)
        sheetBinding.etLiveDescription.doAfterTextChanged { viewModel.onDescriptionChanged(it?.toString().orEmpty()) }

        StudioCategories.forEach { cat ->
            val chip = Chip(requireContext()).apply {
                text = cat
                isCheckable = true
                isChecked = state.category == cat
                setOnClickListener { viewModel.onCategoryChanged(cat) }
            }
            sheetBinding.chipGroupCategory.addView(chip)
        }

        StreamQualityProfile.AllPresets.forEach { profile ->
            val chip = Chip(requireContext()).apply {
                text = "${profile.height}p ${profile.fps}fps"
                isCheckable = true
                isChecked = state.selectedProfile.id == profile.id
                setOnClickListener { viewModel.onProfileSelected(profile) }
            }
            sheetBinding.chipGroupQuality.addView(chip)
        }

        BroadcastPrivacy.entries.forEach { privacy ->
            val chip = Chip(requireContext()).apply {
                text = privacy.label()
                isCheckable = true
                isChecked = state.privacy == privacy
                setOnClickListener { viewModel.onPrivacyChanged(privacy) }
            }
            sheetBinding.chipGroupPrivacy.addView(chip)
        }

        sheetBinding.btnDoneEditInfo.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun ensureDestinationSheetShown(state: PreLiveUiState) {
        if (destinationDialog == null) {
            val dialog = BottomSheetDialog(requireContext())
            val sb = SheetTiktokDestinationBinding.inflate(layoutInflater)
            dialog.setContentView(sb.root)
            dialog.setOnDismissListener {
                destinationDialog = null
                destinationBinding = null
                if (viewModel.uiState.value.showDestinationSheet) {
                    viewModel.openDestinationSheet(false)
                }
            }

            sb.etServerUrl.setText(state.serverUrlInput)
            sb.etServerUrl.doAfterTextChanged { viewModel.onServerUrlChanged(it?.toString().orEmpty()) }
            sb.etStreamKey.setText(state.streamKeyInput)
            sb.etStreamKey.doAfterTextChanged { viewModel.onStreamKeyChanged(it?.toString().orEmpty()) }
            sb.etBridgeWssUrl.setText(state.bridgeWssUrlInput)
            sb.etBridgeWssUrl.doAfterTextChanged { viewModel.onBridgeWssChanged(it?.toString().orEmpty()) }

            sb.rowSimulator.isVisible = true
            sb.switchLocalSimulator.isChecked = state.useLocalSimulator || state.savedTikTokDestination == null
            sb.switchLocalSimulator.setOnCheckedChangeListener { _, isChecked ->
                viewModel.onUseSimulatorToggled(isChecked)
            }
            sb.btnOpenTikTokAppCast.setOnClickListener {
                val pm = requireContext().packageManager
                val launchIntent = pm.getLaunchIntentForPackage("com.ss.android.ugc.trill")
                    ?: pm.getLaunchIntentForPackage("com.zhiliaoapp.musically")
                if (launchIntent != null) {
                    startActivity(launchIntent)
                } else {
                    val webIntent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://www.tiktok.com/live"),
                    )
                    startActivity(webIntent)
                }
            }
            sb.btnTestConnection.setOnClickListener { viewModel.testTikTokRtmpConnection() }
            sb.btnSaveDestination.setOnClickListener { viewModel.saveTikTokDestination() }

            destinationDialog = dialog
            destinationBinding = sb
            dialog.show()
        }

        destinationBinding?.let { sb ->
            sb.tvDestError.isVisible = state.destinationValidationError != null
            sb.tvDestError.text = state.destinationValidationError.orEmpty()
            sb.tvDestSuccess.isVisible = state.connectionTestFeedback != null
            sb.tvDestSuccess.text = state.connectionTestFeedback.orEmpty()
            sb.btnTestConnection.isEnabled = !state.isTestingConnection
            sb.btnTestConnection.text = if (state.isTestingConnection) "Menguji..." else "Uji Koneksi"
        }
    }

    private fun dismissDestinationSheet() {
        destinationDialog?.dismiss()
        destinationDialog = null
        destinationBinding = null
    }
}

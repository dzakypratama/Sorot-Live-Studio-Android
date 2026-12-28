package com.sorot.studio.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.designsystem.theme.SorotColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SorotModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    liveModeMaxHeightFraction: Float? = 0.45f,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val maxHeightModifier = if (liveModeMaxHeightFraction != null) {
        Modifier.heightIn(max = (screenHeightDp * liveModeMaxHeightFraction).dp)
    } else {
        Modifier
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = SorotColors.GraphiteCard,
        contentColor = SorotColors.CloudWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(maxHeightModifier),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                content = content,
            )
        }
    }
}

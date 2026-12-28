package com.sorot.studio.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.designsystem.theme.SorotColors

@Composable
fun ThumbControlButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val bgColor: Color = when {
        danger -> SorotColors.SignalCrimson.copy(alpha = 0.90f)
        active -> SorotColors.AmberTerracotta.copy(alpha = 0.92f)
        else -> SorotColors.FrostedCharcoal
    }
    val tintColor: Color = when {
        !enabled -> SorotColors.SlateMuted
        else -> SorotColors.CloudWhite
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(
                width = 1.dp,
                color = if (active || danger) Color.Transparent else SorotColors.HairlineBorder,
            ),
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = label },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SorotColors.CloudWhite,
        )
    }
}
